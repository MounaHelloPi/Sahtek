package com.sahtek.recommendation.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sahtek.recommendation.provider.ProviderProperties.Anthropic;
import com.sahtek.recommendation.provider.ProviderProperties.Kind;
import com.sahtek.recommendation.provider.ProviderProperties.Ollama;
import org.junit.jupiter.api.Test;

class ProviderPropertiesTest {

    @Test
    void sansFournisseurAucunBudgetNEstRequis() {
        var p = new ProviderProperties(Kind.NONE, 0, 0, 0, null, null);
        assertThat(p.kind()).isEqualTo(Kind.NONE);
    }

    @Test
    void unFournisseurActifSansBudgetNeDemarrePas() {
        assertThatThrownBy(() -> new ProviderProperties(Kind.OLLAMA, 0, 200, 100, null, new Ollama("u", "m")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("budgets");
    }

    @Test
    void anthropicSansCleNeDemarrePas() {
        assertThatThrownBy(() -> new ProviderProperties(Kind.ANTHROPIC, 800, 200, 100,
                new Anthropic("https://api.anthropic.com", "claude-haiku-5-5", ""), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY");
    }

    @Test
    void laCleNApparaitJamaisDansLeTexte() {
        var anthropic = new Anthropic("https://api.anthropic.com", "claude-haiku-5-5", "sk-secret");
        assertThat(anthropic.toString()).doesNotContain("sk-secret").contains("***");
    }
}
