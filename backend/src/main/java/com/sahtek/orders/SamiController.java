package com.sahtek.orders;

import com.sahtek.catalogstock.CatalogProperties;
import com.sahtek.catalogstock.PublicAvailability;
import com.sahtek.recommendation.SamiContext;
import com.sahtek.recommendation.SamiParser;
import com.sahtek.recommendation.SamiPortion;
import com.sahtek.recommendation.SamiReply;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chat de Sami (FR-35, FR-37) : lit une phrase et renvoie une proposition. Aucune écriture : le navigateur
 * n'applique la proposition qu'après confirmation du client. Ne révèle jamais le stock (règle 8).
 */
@RestController
@RequestMapping("/api/assistant")
public class SamiController {

    /**
     * @param text     phrase du client
     * @param boxCount nombre de boîtes sur le plateau
     * @param activeBox boîte active (1-based), 0 si aucune
     * @param boxNames noms des boîtes, dans l'ordre
     * @param boxItems ids des portions de chaque boîte, dans l'ordre
     */
    public record SamiRequest(@NotBlank @Size(max = 300) String text,
                              @Min(0) @Max(100) int boxCount,
                              @Min(0) @Max(100) int activeBox,
                              @Size(max = 100) List<@Size(max = 18) String> boxNames,
                              @Size(max = 100) List<@Size(max = 50) List<@Size(max = 40) String>> boxItems) {}

    private final CatalogProperties catalog;
    private final PublicAvailability availability;
    private final SamiParser parser;

    public SamiController(CatalogProperties catalog, PublicAvailability availability,
                          com.sahtek.recommendation.SamiProperties limits) {
        this.catalog = catalog;
        this.availability = availability;
        this.parser = new SamiParser(limits);
    }

    @PostMapping("/parse")
    public SamiReply parse(@Valid @RequestBody SamiRequest request) {
        List<SamiPortion> portions = catalog.catalog().stream()
                .map(p -> new SamiPortion(p.id(), p.name()))
                .toList();
        Set<String> unavailable = availability.current().stream()
                .filter(a -> !a.available())
                .map(PublicAvailability.PortionAvailability::id)
                .collect(Collectors.toSet());
        SamiContext context = new SamiContext(request.boxCount(), request.activeBox(),
                request.boxNames(), request.boxItems());
        return parser.parse(request.text(), portions, unavailable, context);
    }
}
