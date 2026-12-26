# Étape 1 : compilation. Les tests sont exécutés par la CI avant la construction de l'image.
FROM eclipse-temurin:21-jdk AS construction
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sh mvnw -B -ntp dependency:go-offline
COPY src/ src/
RUN sh mvnw -B -ntp -DskipTests package \
 && java -Djarmode=tools -jar target/fraudexa-*.jar extract --layers --launcher --destination /extrait

# Étape 2 : Java sans compilateur, dépendances et code dans des couches séparées.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -D -H -u 10001 fraudexa
COPY --from=construction /extrait/dependencies/ ./
COPY --from=construction /extrait/spring-boot-loader/ ./
COPY --from=construction /extrait/snapshot-dependencies/ ./
COPY --from=construction /extrait/application/ ./
ENV SERVER_ADDRESS=0.0.0.0 SERVER_PORT=8080 JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75
USER 10001
EXPOSE 8080
CMD ["java", "org.springframework.boot.loader.launch.JarLauncher"]
