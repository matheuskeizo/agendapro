# A API. As telas são arquivos estáticos e vão para o ar separadas (render.yaml).
FROM maven:3.9-eclipse-temurin-25 AS construcao
WORKDIR /app
COPY pom.xml .
RUN mvn --batch-mode --quiet dependency:go-offline
COPY src src
# os testes rodam no CI, que tem o Docker de que eles precisam
RUN mvn --batch-mode --quiet package -DskipTests \
 && java -Djarmode=tools -jar target/*.jar extract --destination pronto && mv pronto/*.jar pronto/agendapro.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=construcao /app/pronto .
# Sobe a aplicação uma vez, sem banco, só para gravar as classes já carregadas: a API acorda bem mais rápido.
# As opções da JVM valem para a gravação e para a execução. Com menos memória inicial (Xms), o cache não cabe e a JVM não sobe
ENV JAVA_TOOL_OPTIONS="-Xms150m -Xmx300m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
RUN JWT_SECRET=so-para-gravar-o-cache-nunca-usado-de-verdade POSTGRES_DB=x POSTGRES_USER=x POSTGRES_PASSWORD=x DEMONSTRACAO=true \
    java -XX:AOTCacheOutput=agendapro.aot -Dspring.context.exit=onRefresh -Dspring.flyway.enabled=false \
      -Dspring.jpa.hibernate.ddl-auto=none -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect -jar agendapro.jar
USER 1000
ENTRYPOINT ["java", "-XX:AOTCache=agendapro.aot", "-jar", "agendapro.jar"]
