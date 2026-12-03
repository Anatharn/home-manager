package sds.home.homebutler.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                // localhost:1420 : serveur Vite de "tauri dev". En version packagée, l'origine de la
                // webview dépend de l'OS : tauri://localhost (macOS/Linux), http(s)://tauri.localhost
                // (Windows, WebView2) — sans cette dernière, le .exe ne passait jamais l'écran
                // "Démarrage du backend…" (toutes les requêtes refusées en CORS).
                .allowedOrigins("http://localhost:1420", "tauri://localhost",
                        "http://tauri.localhost", "https://tauri.localhost")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }

}
