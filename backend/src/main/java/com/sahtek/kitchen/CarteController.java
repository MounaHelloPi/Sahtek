package com.sahtek.kitchen;

import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.CarteService;
import com.sahtek.catalogstock.CarteService.Carte;
import com.sahtek.catalogstock.CarteService.InvalidCarteException;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Carte du backoffice : catégories, éléments, ordre, masquer, retirer (opérateur et administrateur). */
@RestController
@RequestMapping("/api/carte")
public class CarteController {

    public record SaveRequest(Carte carte, String reason) {}

    private final CarteService service;

    public CarteController(CarteService service) {
        this.service = service;
    }

    @GetMapping("/{shop}")
    @RequiresRole(Role.OPERATEUR)
    public Carte get(@PathVariable String shop) {
        return service.carte(shop);
    }

    @PutMapping("/{shop}")
    @RequiresRole(Role.OPERATEUR)
    public Carte save(@PathVariable String shop, @RequestBody SaveRequest body,
                      @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        if (body.carte() == null || !shop.equals(body.carte().shop())) {
            throw new InvalidCarteException("Carte à enregistrer manquante ou d'une autre boutique.");
        }
        return service.save(user, body.carte(), body.reason());
    }

    @ExceptionHandler(InvalidCarteException.class)
    ResponseEntity<Map<String, Object>> invalid(InvalidCarteException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
}
