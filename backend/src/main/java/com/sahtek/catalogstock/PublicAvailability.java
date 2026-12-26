package com.sahtek.catalogstock;

import com.sahtek.journal.JournalAppended;
import java.util.List;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Projection publique de la carte : pour chaque portion cuite, disponible ou non, jamais de quantité
 * (ADR 0010). Quand un ajout au journal la fait changer, elle publie {@link AvailabilityChanged}
 * pour la vitrine en direct (ADR 0007).
 */
@Service
public class PublicAvailability {

    public record PortionAvailability(String id, boolean available) {}

    /** Nouvel état complet de la vitrine (toutes les portions), publié seulement s'il a changé. */
    public record AvailabilityChanged(List<PortionAvailability> portions) {}

    private final CarteService carte;
    private final PortionClosures closures;
    private final EffectiveCatalog catalog;
    private final ApplicationEventPublisher events;
    private List<PortionAvailability> last;

    public PublicAvailability(CarteService carte, PortionClosures closures, EffectiveCatalog catalog,
                              ApplicationEventPublisher events) {
        this.carte = carte;
        this.closures = closures;
        this.catalog = catalog;
        this.events = events;
    }

    public List<PortionAvailability> current() {
        // Disponibilité réglée à la main dans le catalogue (en vente / sur commande / masquée), jamais lue dans le stock.
        var closed = closures.current();
        return catalog.catalog().stream()
                .map(p -> new PortionAvailability(p.id(), carte.cuitesOrderable(p.id()) && !closed.containsKey(p.id())))
                .toList();
    }

    /**
     * Après validation de la transaction qui a écrit dans le journal (ou tout de suite hors
     * transaction). Synchronisé : deux validations simultanées ne publient pas dans le désordre.
     */
    @TransactionalEventListener(fallbackExecution = true)
    public synchronized void onJournalAppended(JournalAppended appended) {
        if (appended.type().startsWith("SAMI_") || appended.type().startsWith("LEXICON_")) {
            return; // le chat de Sami n'écrit jamais dans le stock : inutile de le rejouer à chaque message
        }
        List<PortionAvailability> now = current();
        if (!Objects.equals(now, last)) {
            last = now;
            events.publishEvent(new AvailabilityChanged(now));
        }
    }
}
