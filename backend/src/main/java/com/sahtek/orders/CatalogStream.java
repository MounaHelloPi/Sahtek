package com.sahtek.orders;

import com.sahtek.catalogstock.PublicAvailability;
import com.sahtek.catalogstock.PublicAvailability.AvailabilityChanged;
import com.sahtek.catalogstock.PublicAvailability.PortionAvailability;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Vitrine en direct (FR-3, ADR 0007) : pousse l'état de disponibilité aux navigateurs abonnés.
 * Chaque connexion reçoit d'abord l'état complet, puis chaque changement : une reconnexion après
 * coupure remet donc la vitrine à jour sans rien rejouer. Aucune quantité ne sort (ADR 0010).
 */
@Component
public class CatalogStream {

    static final String EVENT = "availability";

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final PublicAvailability availability;
    private final StreamProperties properties;

    public CatalogStream(PublicAvailability availability, StreamProperties properties) {
        this.availability = availability;
        this.properties = properties;
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(properties.timeout().toMillis());
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> emitters.remove(emitter));
        send(emitter, availability.current());
        return emitter;
    }

    @EventListener
    public void onAvailabilityChanged(AvailabilityChanged changed) {
        emitters.forEach(emitter -> send(emitter, changed.portions()));
    }

    @Scheduled(fixedRateString = "${sahtek.stream.heartbeat}")
    public void heartbeat() {
        emitters.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException closed) {
                emitters.remove(emitter);
            }
        });
    }

    private void send(SseEmitter emitter, List<PortionAvailability> portions) {
        try {
            emitter.send(SseEmitter.event().name(EVENT).data(Map.of("portions", portions), MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException closed) {
            emitters.remove(emitter); // navigateur parti : il se réabonnera s'il revient
        }
    }
}
