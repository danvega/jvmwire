FROM eclipse-temurin:26-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN chmod +x mvnw && ./mvnw -B -ntp package

FROM eclipse-temurin:26-jre
WORKDIR /app
COPY --from=build /build/target/jvmwire-*.jar /app/jvmwire.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-Xms64m", "-Xmx512m", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/jvmwire.jar"]
