package sds.home.homebutler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

@SpringBootApplication
public class HomeButlerApplication {

    // Chemin écrit par DatabaseConfigService depuis la vue Configuration > Base de données.
    private static final Path FICHIER_CONFIG_DATASOURCE = Path.of("config", "datasource.properties");

    // Auto-configurations écartées en mode configuration (aucune base renseignée).
    private static final String AUTOCONFIG_BASE_EXCLUES = String.join(",",
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration");

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(HomeButlerApplication.class);

        // Vérifié avant même de démarrer le contexte Spring : en profil "prod" sans
        // config/datasource.properties, H2 restant sur le classpath (profil "dev"), Spring Boot
        // basculerait sinon silencieusement sur une base H2 en mémoire (voir application-prod.yml).
        // On ne peut pas non plus refuser de démarrer : ce fichier n'est écrit que par la vue
        // Configuration > Base de données, servie par ce même backend (premier lancement de
        // l'app installée bloqué sur "Démarrage du backend…"). On démarre donc en "mode
        // configuration" : sans datasource ni JPA, beans initialisés à la demande, de sorte que
        // /api/version et /api/configuration/database répondent ; les endpoints métier échouent
        // jusqu'au redémarrage de l'application une fois la base enregistrée.
        if (isProfileProdActif(args) && Files.notExists(FICHIER_CONFIG_DATASOURCE)) {
            System.err.println(
                    "Aucune base de données configurée (" + FICHIER_CONFIG_DATASOURCE.toAbsolutePath()
                            + " absent) : démarrage en mode configuration. Renseigner la connexion "
                            + "dans Configuration > Base de données puis redémarrer l'application.");
            application.setLazyInitialization(true);
            application.setDefaultProperties(Map.of(
                    "spring.autoconfigure.exclude", AUTOCONFIG_BASE_EXCLUES,
                    // Exposé par /api/version : le front redirige alors vers la vue Configuration.
                    "app.mode-configuration", "true"));
        }

        application.run(args);
    }

    private static boolean isProfileProdActif(String[] args) {
        return contientProd(System.getenv("SPRING_PROFILES_ACTIVE"))
                || contientProd(System.getProperty("spring.profiles.active"))
                || Arrays.stream(args)
                        .filter(arg -> arg.startsWith("--spring.profiles.active="))
                        .anyMatch(arg -> contientProd(arg.substring(arg.indexOf('=') + 1)));
    }

    private static boolean contientProd(String profils) {
        return profils != null && Arrays.asList(profils.split(",")).contains("prod");
    }

}
