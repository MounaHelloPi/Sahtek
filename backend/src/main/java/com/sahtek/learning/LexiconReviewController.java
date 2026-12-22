package com.sahtek.learning;

import com.sahtek.access.AccessInterceptor;
import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Relecture du lexique appris de Sami (ADR 0019) : réservée à l'administrateur, côté serveur. Aucune action ici
 * n'est demandée en plein rush : l'écran est hors du chemin de la cuisine.
 */
@RestController
@RequestMapping("/api/admin/sami/lexicon")
@RequiresRole(Role.ADMIN)
public class LexiconReviewController {

    public record Target(@NotBlank @Size(max = 60) String word, @NotBlank @Size(max = 60) String portionId) {}

    private final LexiconService lexicon;

    public LexiconReviewController(LexiconService lexicon) {
        this.lexicon = lexicon;
    }

    public record View(List<LexiconService.Candidate> candidates, List<LexiconService.Entry> entries) {}

    @GetMapping
    public View view() {
        return new View(lexicon.review(), lexicon.activeEntryDetails());
    }

    /** Actions : {@code accept} (une seule portion), {@code ambiguous} (Sami demande « lequel »), {@code reject}, {@code revoke}. */
    @PostMapping("/{action}")
    public Map<String, String> act(@PathVariable String action, @Valid @RequestBody Target target,
                                   @RequestAttribute(AccessInterceptor.REQUEST_KEY) SessionUser actor) {
        String who = actor.accountId();
        switch (action) {
            case "accept" -> lexicon.accept(who, target.word(), target.portionId());
            case "ambiguous" -> lexicon.acceptAmbiguous(who, target.word(), target.portionId());
            case "reject" -> lexicon.reject(who, target.word(), target.portionId());
            case "revoke" -> lexicon.revoke(who, target.word(), target.portionId());
            default -> throw new LexiconStateException("Action inconnue.");
        }
        return Map.of("done", action);
    }
}
