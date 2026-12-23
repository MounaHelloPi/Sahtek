package com.sahtek.recommendation.provider;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Faux fournisseur déterministe (ADR 0014) : répond depuis une table « mot → portion », sans réseau. Il sert aux
 * tests et au simulateur ; il ne dit rien de la qualité d'un vrai modèle. Les tokens rapportés sont une estimation
 * à {@link CappedProviderClient#CHARS_PER_TOKEN} caractères par token, pas une consommation facturée.
 */
public final class FakeProviderClient implements ProviderClient {

    private final Map<String, String> answers;

    public FakeProviderClient(Map<String, String> answers) {
        this.answers = Map.copyOf(answers);
    }

    @Override
    public ProviderResponse complete(ProviderRequest request) {
        String words = request.context().lines().filter(l -> l.startsWith("Mots : ")).findFirst()
                .map(l -> l.substring("Mots : ".length())).orElse("");
        List<String> asked = Arrays.stream(words.split(",")).map(String::trim).filter(w -> !w.isEmpty()).toList();
        String text = asked.stream().map(w -> w + "=" + answers.getOrDefault(w, "aucune"))
                .collect(Collectors.joining("\n"));
        int in = (request.instructions().length() + request.context().length()) / CappedProviderClient.CHARS_PER_TOKEN + 1;
        return new ProviderResponse(text, in, text.length() / CappedProviderClient.CHARS_PER_TOKEN + 1);
    }
}
