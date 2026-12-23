package com.sahtek.catalogstock;

import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Portions fermées en vitrine par la cuisine (FR-20), rejouées depuis le journal (ADR 0002). Une portion fermée est
 * indisponible pour le client (« Bientôt de retour ») même s'il en reste : le stock n'est ni touché ni jeté.
 */
@Service
public class PortionClosures {

    /** Portion fermée ; {@code substituteId} vaut {@code null} si aucune portion de remplacement n'a été choisie. */
    public record Closure(String portionId, String substituteId) {}

    private final EventJournal journal;

    public PortionClosures(EventJournal journal) {
        this.journal = journal;
    }

    /** Portions fermées en ce moment, dans l'ordre de fermeture. */
    public Map<String, Closure> current() {
        return replay(journal.readByTypes(List.of(EventTypes.PORTION_CLOSED, EventTypes.PORTION_REOPENED)));
    }

    static Map<String, Closure> replay(List<JournalEvent> events) {
        Map<String, Closure> closed = new LinkedHashMap<>();
        for (JournalEvent e : events) {
            String id = e.payload().get("portionId").asText();
            if (EventTypes.PORTION_CLOSED.equals(e.type())) {
                closed.put(id, new Closure(id, e.payload().hasNonNull("substituteId")
                        ? e.payload().get("substituteId").asText() : null));
            } else if (EventTypes.PORTION_REOPENED.equals(e.type())) {
                closed.remove(id);
            }
        }
        return closed;
    }
}
