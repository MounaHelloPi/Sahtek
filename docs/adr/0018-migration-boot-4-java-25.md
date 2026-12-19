# ADR 0018 — Migration vers Spring Boot 4.2 et Java 25

**Statut :** Acceptée (Mouna, 19 déc. 2026)

## Contexte
Le backend tournait sur Spring Boot 3.5.16 et Java 21. La branche 3.5 est hors support open source (30 juin 2026, selon la demande de Mouna ; la page spring.io n’a pas pu être relue depuis l’environnement de travail) : plus de correctifs de sécurité. Spring Boot 4.0 sort de support le 31 déc. 2026 (même source), donc le viser serait migrer deux fois. Java 25 est la version LTS courante.

## Décision
- Spring Boot **4.2.1** (dernière version stable au 19 déc. 2026, publiée sur Maven Central), Java **25** (Temurin pour l'image Docker et la CI).
- Aucun changement fonctionnel : mêmes tests (64), même rapport de simulateur à l'octet près (graine 42, 30 simulations).

## Changements nécessaires
- Jackson 3 : paquets `tools.jackson.*`, `JacksonException` (non vérifiée) à la place de `JsonProcessingException`, `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS`.
- Starters renommés : `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`, et `spring-boot-starter-webmvc-test` pour `@AutoConfigureMockMvc` (nouveau paquet `org.springframework.boot.webmvc.test.autoconfigure`).
- Jakarta EE 11 / Tomcat 11 (11.0.30) / Spring Framework 7.1 / Hibernate Validator 9 : repris par le BOM de Boot, sans modification du code. `@Valid` déplacé sur l'argument de type de la liste (`List<@Valid Item>`), la forme sur le conteneur étant dépréciée.
- `embedded-postgres` (zonky) 2.2.3, dernière version, fonctionne sous Java 25 ; ArchUnit 1.4.1 aussi.

## Conséquences
- Correctifs de sécurité de nouveau reçus ; Boot 4.2 devra lui-même être suivi (fin de support à surveiller).
- Mise en garde : le JDK installé en local doit être en 25 (`mvn -B verify`).
