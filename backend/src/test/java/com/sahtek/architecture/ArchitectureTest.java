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
                    "..orders..", "..catalogstock..", "..kitchen..", "..journal..", "..config..");

    @ArchTest
    static final ArchRule ordersNeDependPasDeKitchen = noClasses().that().resideInAPackage("..orders..")
            .should().dependOnClassesThat().resideInAPackage("..kitchen..");

    @ArchTest
    static final ArchRule catalogStockNeDependNiDesCommandesNiDeLaCuisine = noClasses().that()
            .resideInAPackage("..catalogstock..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..kitchen..");

    @ArchTest
    static final ArchRule simulateurNeToucheNiAuxApisNiAuJournal = noClasses().that().resideInAPackage("..simulator..")
            .should().dependOnClassesThat().resideInAnyPackage("..orders..", "..kitchen..", "..journal..");

    @ArchTest
    static final ArchRule recommendationNeDependQueDeLEngine = noClasses().that()
            .resideInAPackage("..recommendation..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..orders..", "..catalogstock..", "..kitchen..", "..journal..", "..config..", "..simulator..");

    @ArchTest
    static final ArchRule personneNeDependDuSimulateur = noClasses().that().resideOutsideOfPackage("..simulator..")
            .should().dependOnClassesThat().resideInAPackage("..simulator..");

    @ArchTest
    static final ArchRule horlogeInjectableSeulement = noClasses()
            .should().callMethod(Instant.class, "now")
            .orShould().callMethod(LocalDateTime.class, "now");
}
