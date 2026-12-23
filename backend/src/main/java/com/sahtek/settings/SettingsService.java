package com.sahtek.settings;

import com.sahtek.access.AccessDeniedException;
import com.sahtek.access.Role;
import com.sahtek.access.SessionUser;
import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Réglages à chaud (ADR 0021). La valeur du fichier est la valeur par défaut ; chaque changement est un événement
 * {@code SETTING_CHANGED} (clé, avant, après, compte, rôle, raison) du journal en ajout seul, et la valeur en vigueur
 * se rejoue depuis ce journal. Le simulateur ne passe jamais par ici : il lit le fichier seul (règle 5).
 */
@Service
public class SettingsService {

    private static final Pattern PHONE = Pattern.compile("^\\+216 \\d{2} \\d{3} \\d{3}$");
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    /** La raison est facultative (Mouna, 23 déc. 2026) ; une phrase courte au plus. */
    public static final int MAX_REASON_LENGTH = 200;

    private final EventJournal journal;
    private final Environment env;

    private volatile String cachedStamp;
    private volatile Map<String, String> cachedOverrides = Map.of();

    public SettingsService(EventJournal journal, Environment env) {
        this.journal = journal;
        this.env = env;
    }

    /** Valeur du fichier (ou de l'environnement), normalisée. */
    public String fileValue(String key) {
        SettingDescriptor d = descriptor(key);
        String raw = env.getProperty(key);
        if (raw == null) {
            throw new IllegalStateException("Réglage absent d'application.yml : " + key);
        }
        return normalize(d, raw.trim());
    }

    /** Valeur en vigueur : la dernière surcharge du journal, sinon la valeur du fichier. */
    public String value(String key) {
        String over = overrides().get(key);
        return over != null ? over : fileValue(key);
    }

    public int intValue(String key) {
        return Integer.parseInt(value(key));
    }

    public BigDecimal decimalValue(String key) {
        return new BigDecimal(value(key));
    }

    public LocalTime timeValue(String key) {
        return LocalTime.parse(value(key));
    }

    /** Change quand un réglage change : sert aux consommateurs qui reconstruisent un objet (politique de lancement). */
    public String version() {
        overrides();
        return cachedStamp;
    }

    private Map<String, String> overrides() {
        String stamp = journal.stamp(EventTypes.SETTING_CHANGED);
        if (!stamp.equals(cachedStamp)) {
            synchronized (this) {
                if (!stamp.equals(cachedStamp)) {
                    Map<String, String> map = new LinkedHashMap<>();
                    for (JournalEvent e : journal.readByTypes(List.of(EventTypes.SETTING_CHANGED))) {
                        String key = e.payload().path("key").asText();
                        if (SettingsRegistry.BY_KEY.containsKey(key)) {
                            map.put(key, e.payload().path("to").asText());
                        }
                    }
                    cachedOverrides = Map.copyOf(map);
                    cachedStamp = stamp;
                }
            }
        }
        return cachedOverrides;
    }

    /** Applique d'un coup une liste de changements : tout ou rien. */
    @Transactional
    public List<String> change(SessionUser actor, Map<String, String> changes, String reason) {
        String why = reason == null ? "" : reason.trim();
        Map<String, String> errors = new LinkedHashMap<>();
        if (why.length() > MAX_REASON_LENGTH) {
            throw new InvalidSettingException("Raison trop longue.", Map.of("reason", "200 caractères au plus."));
        }
        if (changes == null || changes.isEmpty()) {
            throw new InvalidSettingException("Aucun changement.", Map.of());
        }
        Map<String, String> clean = new LinkedHashMap<>();
        for (var entry : changes.entrySet()) {
            SettingDescriptor d = SettingsRegistry.BY_KEY.get(entry.getKey());
            if (d == null) {
                errors.put(entry.getKey(), "Réglage inconnu ou réservé au fichier de configuration.");
                continue;
            }
            if (!actor.role().atLeast(d.minRole())) {
                throw new AccessDeniedException("« " + d.label() + " » est réservé au rôle " + d.minRole().label() + ".");
            }
            String problem = validate(d, entry.getValue());
            if (problem != null) {
                errors.put(d.key(), problem);
            } else {
                clean.put(d.key(), normalize(d, entry.getValue().trim()));
            }
        }
        if (errors.isEmpty()) {
            checkSamiThresholds(clean, errors);
        }
        if (!errors.isEmpty()) {
            throw new InvalidSettingException("Valeurs refusées.", errors);
        }
        journal.lockForWrite();
        List<String> applied = new java.util.ArrayList<>();
        for (var entry : clean.entrySet()) {
            String before = value(entry.getKey());
            if (before.equals(entry.getValue())) {
                continue;
            }
            journal.append(EventTypes.SETTING_CHANGED, 1, Map.of("key", entry.getKey(), "from", before,
                    "to", entry.getValue(), "account", actor.accountId(), "role", actor.role().id(), "reason", why));
            applied.add(entry.getKey());
        }
        return applied;
    }

    /** Le seuil « question » reste strictement sous le seuil « sans question » (sinon Sami ne démarrerait plus). */
    private void checkSamiThresholds(Map<String, String> clean, Map<String, String> errors) {
        if (!clean.containsKey(SettingKeys.SAMI_ACCEPT) && !clean.containsKey(SettingKeys.SAMI_CONFIRM)) {
            return;
        }
        BigDecimal accept = new BigDecimal(clean.getOrDefault(SettingKeys.SAMI_ACCEPT, value(SettingKeys.SAMI_ACCEPT)));
        BigDecimal confirm = new BigDecimal(clean.getOrDefault(SettingKeys.SAMI_CONFIRM, value(SettingKeys.SAMI_CONFIRM)));
        if (confirm.compareTo(accept) >= 0) {
            errors.put(clean.containsKey(SettingKeys.SAMI_CONFIRM) ? SettingKeys.SAMI_CONFIRM : SettingKeys.SAMI_ACCEPT,
                    "Le seuil « question » doit rester sous le seuil « sans question ».");
        }
    }

    /** Rôle du compte pour lire : tout compte connecté peut consulter. */
    public List<SettingView> view(Role viewer) {
        return SettingsRegistry.ALL.stream().map(d -> {
            String current = value(d.key());
            String file = fileValue(d.key());
            return new SettingView(d, current, file, !current.equals(file), viewer.atLeast(d.minRole()));
        }).toList();
    }

    public record SettingView(SettingDescriptor descriptor, String value, String fileValue, boolean differsFromFile,
                              boolean editable) {}

    private static SettingDescriptor descriptor(String key) {
        SettingDescriptor d = SettingsRegistry.BY_KEY.get(key);
        if (d == null) {
            throw new IllegalArgumentException("Réglage inconnu : " + key);
        }
        return d;
    }

    /** Forme canonique : entiers sans zéros, décimaux sans zéros inutiles, heure HH:mm. */
    static String normalize(SettingDescriptor d, String v) {
        return switch (d.type()) {
            case INT -> String.valueOf(Integer.parseInt(v));
            case DECIMAL -> new BigDecimal(v).stripTrailingZeros().toPlainString();
            case TIME -> LocalTime.parse(v).toString();
            default -> v;
        };
    }

    /** @return le message d'erreur, ou {@code null} si la valeur est acceptable. */
    static String validate(SettingDescriptor d, String raw) {
        if (raw == null || raw.isBlank()) {
            return "Valeur manquante.";
        }
        String v = raw.trim();
        try {
            switch (d.type()) {
                case CHOICE -> {
                    if (d.choices().stream().noneMatch(c -> c.value().equals(v))) {
                        return "Choix inconnu.";
                    }
                }
                case TIME -> {
                    if (!TIME.matcher(v).matches()) {
                        return "Format HH:MM.";
                    }
                    LocalTime.parse(v);
                }
                case PHONE -> {
                    if (!PHONE.matcher(v).matches()) {
                        return "Format +216 71 000 000.";
                    }
                }
                case INT -> {
                    if (!v.matches("-?\\d{1,9}")) {
                        return "Nombre entier attendu.";
                    }
                    return range(d, new BigDecimal(v));
                }
                case DECIMAL -> {
                    BigDecimal n = new BigDecimal(v);
                    if (n.scale() > 3) {
                        return "Trois décimales au plus.";
                    }
                    return range(d, n);
                }
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            return "Valeur illisible.";
        }
        return null;
    }

    private static String range(SettingDescriptor d, BigDecimal n) {
        if (n.compareTo(d.min()) < 0 || n.compareTo(d.max()) > 0) {
            return "Entre " + d.min().stripTrailingZeros().toPlainString() + " et "
                    + d.max().stripTrailingZeros().toPlainString() + ".";
        }
        return null;
    }
}
