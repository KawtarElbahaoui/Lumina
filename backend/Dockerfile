# ---------- 1. Compilation du WAR ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests
# Pilote PostgreSQL pour WildFly
RUN mvn -q -B dependency:get -Dartifact=org.postgresql:postgresql:42.7.4 -Dtransitive=false \
 && cp /root/.m2/repository/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar /app/postgresql.jar

# ---------- 2. WildFly ----------
FROM quay.io/wildfly/wildfly:latest-jdk21
COPY --from=build /app/postgresql.jar /tmp/postgresql.jar
COPY wildfly/docker-datasource.cli /tmp/docker-datasource.cli
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/docker-datasource.cli
COPY --from=build /app/target/lumina.war /opt/jboss/wildfly/standalone/deployments/lumina.war

# Memoire limitee (offre gratuite de Render : 512 Mo)
ENV JAVA_OPTS="-Xms64m -Xmx320m -XX:MaxMetaspaceSize=160m -Djava.net.preferIPv4Stack=true"
# Render fournit PORT ; sinon 8080
CMD ["sh", "-c", "/opt/jboss/wildfly/bin/standalone.sh -b 0.0.0.0 -Djboss.http.port=${PORT:-8080}"]
