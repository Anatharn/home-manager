package sds.home.homebutler.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/version")
public class VersionController {

    /**
     * @param modeConfiguration vrai quand le backend tourne sans base configurée (premier
     *                          lancement en profil "prod", voir HomeButlerApplication) : seule la
     *                          vue Configuration est alors utilisable.
     */
    public record VersionResponse(String version, boolean modeConfiguration) {
    }

    @Value("${app.version}")
    private String version;

    @Value("${app.mode-configuration:false}")
    private boolean modeConfiguration;

    @GetMapping
    public VersionResponse getVersion() {
        return new VersionResponse(version, modeConfiguration);
    }

}
