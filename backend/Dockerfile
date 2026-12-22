FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/sahtek-backend-*.jar app.jar
EXPOSE 8080
# Réglage mémoire pour l'offre gratuite (512 Mo au total, ADR 0022). Surchargeable par la variable JAVA_OPTS.
# Tas plafonné à ~60 % de la mémoire du conteneur, ramasse-miettes série (un seul fil), compilation légère, piles de fils réduites.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxMetaspaceSize=128m -Xss512k -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
