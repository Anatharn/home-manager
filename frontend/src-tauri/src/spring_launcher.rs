use std::fs::{self, File, OpenOptions};
use std::io::Write;
use std::path::PathBuf;
use std::process::{Child, Command, Stdio};
use std::sync::Mutex;

use tauri::{AppHandle, Manager};

/// Empêche Windows d'ouvrir une fenêtre console pour le process java (l'app est une
/// application fenêtrée, voir windows_subsystem dans main.rs).
#[cfg(windows)]
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

/// Garde une référence au process Spring pour pouvoir le stopper proprement
/// à la fermeture de l'application.
pub struct SpringProcess(pub Mutex<Option<Child>>);

impl SpringProcess {
    pub fn new() -> Self {
        SpringProcess(Mutex::new(None))
    }
}

/// Démarre le backend Spring (jar embarqué dans les ressources de l'app)
/// en process enfant, et enregistre son handle dans l'état de l'app.
pub fn start_spring(app: &AppHandle) {
    let jar_path = resolve_jar_path(app);

    if !jar_path.exists() {
        log(app, &format!("jar introuvable à l'emplacement : {:?}", jar_path));
        return;
    }

    log(app, &format!("démarrage du backend Spring depuis {:?}", jar_path));

    let mut command = Command::new("java");
    command.arg("-jar").arg(&jar_path);

    // En debug (tauri dev), on laisse le backend sur son profil par défaut ("dev", H2 —
    // voir application.yml). En build release, on force "prod" : la connexion doit venir de
    // la configuration utilisateur (vue Configuration > Base de données), pas d'une base H2
    // embarquée — voir application-prod.yml.
    if !cfg!(debug_assertions) {
        command.env("SPRING_PROFILES_ACTIVE", "prod");

        // Le backend lit/écrit config/datasource.properties relativement à son répertoire
        // courant (voir DatabaseConfigService) : on le fait tourner dans le dossier de données
        // de l'utilisateur plutôt que dans le dossier d'installation (non inscriptible sous
        // Program Files). Sa sortie va dans backend.log, faute de console en version installée.
        match app.path().app_data_dir() {
            Ok(dir) => {
                let _ = fs::create_dir_all(&dir);
                log(app, &format!("répertoire de travail du backend : {:?}", dir));
                command.current_dir(dir);
            }
            Err(err) => log(app, &format!("app_data_dir introuvable : {err}")),
        }
        if let Some(fichier) = ouvrir_log(app, "backend.log", false) {
            if let Ok(copie) = fichier.try_clone() {
                command.stdout(Stdio::from(copie));
            }
            command.stderr(Stdio::from(fichier));
        }

        #[cfg(windows)]
        {
            use std::os::windows::process::CommandExt;
            command.creation_flags(CREATE_NO_WINDOW);
        }
    }

    match command.spawn() {
        Ok(child) => {
            let state = app.state::<SpringProcess>();
            *state.0.lock().unwrap() = Some(child);
        }
        Err(err) => {
            log(
                app,
                &format!("échec du démarrage du backend Spring (java est-il installé et dans le PATH ?) : {err}"),
            );
        }
    }
}

/// Arrête le process Spring s'il est encore actif. À appeler à la fermeture
/// de la fenêtre principale pour éviter de laisser un jar orphelin tourner.
pub fn stop_spring(app: &AppHandle) {
    let state = app.state::<SpringProcess>();
    let child = state.0.lock().unwrap().take();
    if let Some(mut child) = child {
        log(app, "arrêt du backend Spring");
        let _ = child.kill();
    }
}

/// En dev, le jar est cherché dans src-tauri/resources/backend.jar (copié
/// manuellement ou via un script avant `tauri dev`).
/// En prod, Tauri place les ressources déclarées dans tauri.conf.json
/// dans le resource_dir() de l'app installée.
fn resolve_jar_path(app: &AppHandle) -> PathBuf {
    if cfg!(debug_assertions) {
        PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("resources")
            .join("backend.jar")
    } else {
        app.path()
            .resource_dir()
            .expect("resource_dir introuvable")
            .join("resources")
            .join("backend.jar")
    }
}

/// Trace un message du lanceur sur la console (dev) et dans launcher.log (version installée,
/// où la console n'existe pas).
fn log(app: &AppHandle, message: &str) {
    eprintln!("[spring_launcher] {message}");
    if !cfg!(debug_assertions) {
        if let Some(mut fichier) = ouvrir_log(app, "launcher.log", true) {
            let horodatage = std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .map(|d| d.as_secs())
                .unwrap_or_default();
            let _ = writeln!(fichier, "[{horodatage}] {message}");
        }
    }
}

/// Ouvre un fichier du dossier de logs de l'app (%LOCALAPPDATA%\<identifier>\logs sous Windows) :
/// en ajout pour le lanceur, réécrit à chaque démarrage pour le backend.
fn ouvrir_log(app: &AppHandle, nom: &str, ajout: bool) -> Option<File> {
    let dir = app.path().app_log_dir().ok()?;
    fs::create_dir_all(&dir).ok()?;
    OpenOptions::new()
        .create(true)
        .write(true)
        .append(ajout)
        .truncate(!ajout)
        .open(dir.join(nom))
        .ok()
}
