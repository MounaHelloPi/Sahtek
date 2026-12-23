package com.sahtek.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.time.Instant;
import java.time.LocalDateTime;

@AnalyzeClasses(packages = "com.sahtek", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule engineNeDependDAucunAutreModule = noClasses().that().resideInAPackage("..engine..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..orders..", "..catalogstock..", "..kitchen..", "..journal..", "..config..", "..access..",
                    "..settings..");

    @ArchTest
    static final ArchRule ordersNeDependPasDeKitchen = noClasses().that().resideInAPackage("..orders..")
            .should().dependOnClassesThat().resideInAPackage("..kitchen..");

    @ArchTest
    static final ArchRule catalogStockNeDependNiDesCommandesNiDeLaCuisine = noClasses().that()
            .resideInAPackage("..catalogstock..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..kitchen..");

    @ArchTest
    static final ArchRule simulateurNeToucheNiAuxApisNiAuJournal = noClasses().that().resideInAPackage("..simulator..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..kitchen..", "..journal..", "..access..", "..settings..");

    @ArchTest
    static final ArchRule recommendationNeDependQueDeLEngine = noClasses().that()
            .resideInAPackage("..recommendation..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..orders..", "..catalogstock..", "..kitchen..", "..journal..", "..config..", "..simulator..", "..access..",
                    "..settings..");

    /** ADR 0021 : les réglages et les comptes ne connaissent aucun module métier ; seul le journal leur sert de socle. */
    @ArchTest
    static final ArchRule accesEtReglagesNeDependentPasDesModulesMetier = noClasses().that()
            .resideInAnyPackage("..access..", "..settings..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..catalogstock..", "..kitchen..",
                    "..engine..", "..recommendation..", "..simulator..", "com.sahtek.config..");

    /** Apprentissage de Sami (ADR 0019) : le calcul pur reste dans recommendation, qui ne connaît pas la persistance. */
    @ArchTest
    static final ArchRule recommendationNeConnaitPasLApprentissage = noClasses().that()
            .resideInAPackage("..recommendation..")
            .should().dependOnClassesThat().resideInAPackage("..learning..");

    @ArchTest
    static final ArchRule apprentissageNeDependQueDuJournalDesAccesEtDuCalculPur = noClasses().that()
            .resideInAPackage("..learning..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..catalogstock..", "..kitchen..",
                    "..engine..", "..simulator..", "..settings..", "com.sahtek.config..");

    /** Règle 1 de CLAUDE.md : le client LLM reste dans recommendation. Les autres modules passent par SamiLlmFallback. */
    @ArchTest
    static final ArchRule seulRecommendationImporteLeClientLlm = noClasses().that()
            .resideOutsideOfPackage("..recommendation..")
            .should().dependOnClassesThat().resideInAPackage("..recommendation.provider..");

    @ArchTest
    static final ArchRule personneNeDependDuSimulateur = noClasses().that().resideOutsideOfPackage("..simulator..")
            .should().dependOnClassesThat().resideInAPackage("..simulator..");

    @ArchTest
    static final ArchRule horlogeInjectableSeulement = noClasses()
            .should().callMethod(Instant.class, "now")
            .orShould().callMethod(LocalDateTime.class, "now");
}
