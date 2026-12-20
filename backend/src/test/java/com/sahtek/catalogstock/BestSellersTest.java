package com.sahtek.catalogstock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BestSellersTest {

    private static final List<String> CATALOG = List.of("escalope", "boulgour", "mechouia", "poulet");

    @Test
    void classe_par_quantité_vendue_décroissante() {
        var ranks = BestSellers.rank(Map.of("mechouia", 5, "escalope", 9, "poulet", 2), CATALOG, 12);
        assertEquals(Map.of("escalope", 1, "mechouia", 2, "poulet", 3), ranks);
    }

    @Test
    void à_égalité_l_ordre_du_catalogue_départage() {
        var ranks = BestSellers.rank(Map.of("poulet", 4, "boulgour", 4), CATALOG, 12);
        assertEquals(Map.of("boulgour", 1, "poulet", 2), ranks);
    }

    @Test
    void une_portion_sans_vente_n_a_pas_de_rang() {
        var ranks = BestSellers.rank(Map.of("escalope", 1), CATALOG, 12);
        assertEquals(Map.of("escalope", 1), ranks);
    }

    @Test
    void le_classement_est_limité_à_la_taille_demandée() {
        var ranks = BestSellers.rank(Map.of("escalope", 4, "boulgour", 3, "mechouia", 2, "poulet", 1), CATALOG, 2);
        assertEquals(Map.of("escalope", 1, "boulgour", 2), ranks);
    }

    @Test
    void journal_vide_donne_un_classement_vide() {
        assertEquals(Map.of(), BestSellers.rank(Map.of(), CATALOG, 12));
    }

    @Test
    void ignore_une_portion_inconnue_du_catalogue() {
        var ranks = BestSellers.rank(Map.of("inconnue", 50, "poulet", 1), CATALOG, 12);
        assertEquals(Map.of("poulet", 1), ranks);
    }
}
