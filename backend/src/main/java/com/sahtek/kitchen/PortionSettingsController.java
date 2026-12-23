package com.sahtek.kitchen;

import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.catalogstock.EffectiveCatalog;
import com.sahtek.catalogstock.PortionSettingsService;
import com.sahtek.catalogstock.PortionSettingsService.InvalidPortionSettingException;
import com.sahtek.catalogstock.PortionSettingsService.Values;
import com.sahtek.catalogstock.StockService;
import com.sahtek.settings.SettingKeys;
import com.sahtek.settings.SettingsService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Réglages par portion du Paramétrage (ADR 0025). Les chiffres de stock restent réservés au backoffice : le client
 * n'y a jamais accès (règle 8).
 */
@RestController
@RequestMapping("/api/portion-settings")
public class PortionSettingsController {

    public record Item(String id, String name, String category, int stock, int low, int lot, int prep, Integer life,
                       boolean validated, int gridCapacity) {}

    public record Bound(String key, int min, int max, boolean optional) {}

    public record Listing(List<Item> portions, int generalLifeMinutes, List<Bound> bounds) {}

    public record ChangeRequest(Map<String, Map<String, String>> changes, List<String> validate, String reason) {}

    private final EffectiveCatalog catalog;
    private final PortionSettingsService service;
    private final StockService stock;
    private final KitchenProperties propsFile;
    private final SettingsService settings;

    public PortionSettingsController(EffectiveCatalog catalog, PortionSettingsService service, StockService stock,
                                     KitchenProperties propsFile, SettingsService settings) {
        this.catalog = catalog;
        this.service = service;
        this.stock = stock;
        this.propsFile = propsFile;
        this.settings = settings;
    }

    @GetMapping
    @RequiresRole(Role.CUISINE)
    public Listing list() {
        Map<String, Integer> ready = stock.currentStock();
        var validated = catalog.validated();
        List<Item> items = catalog.catalog().stream().map(p -> {
            Values v = service.current(p, ready, fileLife(p.id()));
            return new Item(p.id(), p.name(), p.category(), v.stock(), v.low(), v.lot(), v.prep(), v.life(),
                    validated.contains(p.id()), p.batchCapacity());
        }).toList();
        return new Listing(items, settings.intValue(SettingKeys.KITCHEN_MAX_QUALITY),
                PortionSettingsService.FIELDS.stream().map(f -> new Bound(f.key(), f.min(), f.max(), f.optional())).toList());
    }

    /** Enregistre d'un coup les valeurs saisies et les portions relues telles quelles ; raison facultative. */
    @PutMapping
    @RequiresRole(Role.OPERATEUR)
    public Map<String, Object> change(@RequestBody ChangeRequest body,
                                      @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser user) {
        int written = service.change(user, body.changes(), body.validate(), body.reason(), this::fileLife);
        return Map.of("written", written);
    }

    private Integer fileLife(String portionId) {
        Map<String, Integer> overrides = propsFile.qualityOverrides();
        return overrides == null ? null : overrides.get(portionId);
    }

    @ExceptionHandler(InvalidPortionSettingException.class)
    ResponseEntity<Map<String, Object>> invalid(InvalidPortionSettingException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "errors", e.errors()));
    }
}
