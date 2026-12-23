package com.sahtek.settings;

import static com.sahtek.settings.SettingKeys.*;

import com.sahtek.access.Role;
import com.sahtek.settings.SettingDescriptor.Choice;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Liste fermée des réglages à chaud, avec bornes et rôle minimal (ADR 0021). Tout ce qui n'est pas ici reste dans
 * {@code application.yml} : base de données, flux SSE, fournisseur de langage, structure du catalogue, fuseau,
 * scénario du simulateur. Les bornes sont des garde-fous de saisie, pas des valeurs métier.
 */
public final class SettingsRegistry {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    private static SettingDescriptor num(String key, String group, String label, String unit, String hint,
                                         SettingType type, String min, String max, String step, Role role) {
        return new SettingDescriptor(key, group, label, unit, hint, type, d(min), d(max), d(step), List.of(), role,
                null);
    }

    public static final List<String> GROUPS = List.of("Moteur de lancement", "Cuisine et fraîcheur",
            "Caisse et restaurant", "Sami : compréhension et apprentissage");

    public static final List<SettingDescriptor> ALL = List.of(
            num(ENGINE_SAFETY_MARGIN, GROUPS.get(0), "Marge de sécurité", "min",
                    "Avance demandée sur la rupture prévue.", SettingType.INT, "0", "30", "1", Role.OPERATEUR),
            num(ENGINE_RATE_WINDOW, GROUPS.get(0), "Fenêtre de rythme", "min",
                    "Période de ventes récentes prise en compte.", SettingType.INT, "10", "120", "5", Role.OPERATEUR),
            num(ENGINE_BATCH_HORIZON, GROUPS.get(0), "Horizon de lot", "min",
                    "Durée de demande que doit couvrir un lot.", SettingType.INT, "10", "120", "5", Role.OPERATEUR),
            new SettingDescriptor(ENGINE_POLICY, GROUPS.get(0), "Politique de lancement", "",
                    "Change les alertes pour tout le monde : réservé à l’administrateur.", SettingType.CHOICE, null,
                    null, null, List.of(new Choice("rate", "Rythme (simple, par défaut)"),
                    new Choice("trend", "Profil horaire + tendance")), Role.ADMIN, null),

            num(KITCHEN_ESCALATION, GROUPS.get(1), "Délai avant escalade d’une alerte", "min",
                    "Alerte non confirmée depuis ce délai : escalade.", SettingType.INT, "1", "30", "1",
                    Role.OPERATEUR),
            num(KITCHEN_MAX_QUALITY, GROUPS.get(1), "Durée max en vitrine (par défaut)", "min",
                    "Au-delà, le bac est à retirer.", SettingType.INT, "30", "240", "5", Role.OPERATEUR),
            num(KITCHEN_QUALITY_WARNING, GROUPS.get(1), "Seuil « fraîcheur avancée »", "%",
                    "Part de la durée max à partir de laquelle on prévient.", SettingType.INT, "50", "95", "5",
                    Role.OPERATEUR),

            new SettingDescriptor(CHECKOUT_CUTOFF, GROUPS.get(2), "Heure limite de commande", "",
                    "Fuseau Africa/Tunis. Les commandes déjà payées ne changent pas.", SettingType.TIME, null, null,
                    null, List.of(), Role.OPERATEUR,
                    "Appliquée tout de suite : une commande tentée après cette heure sera refusée."),
            num(CHECKOUT_DELIVERY_FEE, GROUPS.get(2), "Frais de livraison", "DT", "Une fois par commande.",
                    SettingType.DECIMAL, "0", "15", "0.5", Role.OPERATEUR),
            num(CHECKOUT_PACKAGING, GROUPS.get(2), "Emballage par boîte remplie", "DT",
                    "Facturation par boîte (FR-32).", SettingType.DECIMAL, "0", "3", "0.1", Role.OPERATEUR),
            num(CHECKOUT_DELIVERY_ESTIMATE, GROUPS.get(2), "Délai annoncé en livraison", "min", "",
                    SettingType.INT, "10", "90", "5", Role.OPERATEUR),
            num(CHECKOUT_PICKUP_ESTIMATE, GROUPS.get(2), "Délai annoncé à emporter", "min", "",
                    SettingType.INT, "5", "60", "1", Role.OPERATEUR),
            num(CHECKOUT_MAX_BOXES, GROUPS.get(2), "Boîtes max par commande", "boîtes",
                    "Plafond appliqué à la caisse ; au-delà, la commande est refusée.", SettingType.INT, "1", "50",
                    "1", Role.OPERATEUR),
            num(CHECKOUT_MAX_ITEMS, GROUPS.get(2), "Éléments max par boîte", "éléments",
                    "Total des portions d’une même boîte.", SettingType.INT, "1", "30", "1", Role.OPERATEUR),
            num(SAMI_ACCEPT, GROUPS.get(3), "Confiance sans question", "",
                    "Au-dessus, Sami ajoute sans demander. Doit rester au-dessus du seuil « question ».",
                    SettingType.DECIMAL, "0.5", "1", "0.05", Role.ADMIN),
            num(SAMI_CONFIRM, GROUPS.get(3), "Confiance minimale pour poser une question", "",
                    "En dessous, le mot n’est pas résolu. Doit rester sous le seuil « sans question ».",
                    SettingType.DECIMAL, "0.1", "0.95", "0.05", Role.ADMIN),
            num(SAMI_MAX_QUESTIONS, GROUPS.get(3), "Questions par phrase", "questions",
                    "Au-delà, Sami garde les plus incertaines et demande de reformuler.", SettingType.INT, "0", "5",
                    "1", Role.ADMIN),
            num(SAMI_MAX_CANDIDATES, GROUPS.get(3), "Portions proposées par question", "portions",
                    "Choix montrés au client quand un mot est incertain.", SettingType.INT, "1", "8", "1",
                    Role.ADMIN),
            num(SAMI_MIN_CLIENTS, GROUPS.get(3), "Clients distincts avant relecture", "clients",
                    "Un mot arrive en relecture après ce nombre de clients qui confirment le même sens.",
                    SettingType.INT, "1", "50", "1", Role.ADMIN),
            num(SAMI_MIN_AGREEMENT, GROUPS.get(3), "Taux d’accord avant relecture", "",
                    "Part des votes qui confirment (0,8 = 80 %).", SettingType.DECIMAL, "0.5", "1", "0.05",
                    Role.ADMIN),
            new SettingDescriptor(RESTAURANT_PHONE, GROUPS.get(2), "Téléphone du restaurant (fictif)", "",
                    "Servi au front par la caisse ; l’affichage du front le lit ; repli sur sa variable de construction si vide.", SettingType.PHONE, null, null, null, List.of(), Role.OPERATEUR, null));

    public static final Map<String, SettingDescriptor> BY_KEY = ALL.stream()
            .collect(Collectors.toUnmodifiableMap(SettingDescriptor::key, Function.identity()));

    private SettingsRegistry() {}
}
