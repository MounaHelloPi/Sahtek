package com.sahtek.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Réponse 200 légère pour les pings de disponibilité : ne touche pas la base (Neon peut dormir). */
@RestController
public class PingController {

    @GetMapping("/api/ping")
    public String ping() {
        return "ok";
    }
}
