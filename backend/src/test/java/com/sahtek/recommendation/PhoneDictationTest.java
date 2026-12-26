package com.sahtek.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Ce que dit le client au téléphone : numéro, mode et adresse sortent du texte, le reste va aux plats. */
class PhoneDictationTest {

    @Test
    void unNumeroAHuitChiffresSortDuTexteSousToutesSesFormes() {
        for (String said : List.of("20 123 456", "20123456", "20.123.456", "+216 20 123 456", "00216 20123456", "2 0 1 2 3 4 5 6")) {
            PhoneDictation d = PhoneDictation.split("2 boites avec escalope, mon numero " + said);
            assertThat(d.phone()).as(said).isEqualTo("20123456");
            assertThat(d.foodText()).as(said).doesNotContain("123").doesNotContain("216");
        }
    }

    @Test
    void uneQuantiteCollee_AuNumeroNeLeFaussePas() {
        PhoneDictation d = PhoneDictation.split("une boite 20 123 456");
        assertThat(d.phone()).isEqualTo("20123456");
        assertThat(d.foodText()).isEqualTo("une boite");
    }

    @Test
    void unNumeroTropCourtN_EstPasUnNumero() {
        PhoneDictation d = PhoneDictation.split("2 boites, numero 20 123");
        assertThat(d.phone()).isNull();
    }

    @Test
    void livraisonEtAdresseSontLuesAvecLeurCasseEtLeursAccents() {
        PhoneDictation d = PhoneDictation.split("Une boîte avec escalope. Livraison à Rue des Jasmins, Sidi Bou Saïd. Mon numéro 20 123 456");
        assertThat(d.mode()).isEqualTo("DELIVERY");
        assertThat(d.address()).isEqualTo("Rue des Jasmins, Sidi Bou Saïd");
        assertThat(d.phone()).isEqualTo("20123456");
        assertThat(d.foodText()).isEqualTo("Une boîte avec escalope.");
    }

    @Test
    void uneAdresseSansAutrePrecisionFaitUneLivraisonARelire() {
        PhoneDictation d = PhoneDictation.split("poulet citron, rue de Marseille");
        assertThat(d.address()).isEqualTo("rue de Marseille");
        assertThat(d.mode()).isEqualTo("DELIVERY");
    }

    @Test
    void aEmporterEtJePasseSontDesRetraits() {
        assertThat(PhoneDictation.split("2 boites a emporter").mode()).isEqualTo("PICKUP");
        assertThat(PhoneDictation.split("je passe prendre une boite avec riz").mode()).isEqualTo("PICKUP");
        assertThat(PhoneDictation.split("je passe prendre une boite avec riz").foodText()).doesNotContain("passe");
    }

    @Test
    void sansRienDeDitLeModeEtLAdresseRestentVides() {
        PhoneDictation d = PhoneDictation.split("une boite avec riz et omek houria");
        assertThat(d.mode()).isNull();
        assertThat(d.address()).isEmpty();
        assertThat(d.phone()).isNull();
        assertThat(d.foodText()).isEqualTo("une boite avec riz et omek houria");
    }

    @Test
    void lAdresseSArreteAuMotNumero() {
        PhoneDictation d = PhoneDictation.split("livraison adresse avenue Bourguiba Bizerte numero 98 765 432 et une boite riz");
        assertThat(d.address()).isEqualTo("avenue Bourguiba Bizerte");
        assertThat(d.phone()).isEqualTo("98765432");
    }

    @Test
    void unTexteVideNeCasseRien() {
        PhoneDictation d = PhoneDictation.split("");
        assertThat(d.foodText()).isEmpty();
        assertThat(PhoneDictation.split(null).foodText()).isEmpty();
    }
}
