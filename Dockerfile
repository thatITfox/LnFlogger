# build stage: compile the app with maven
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
# copy the pom first so the dependencies download in their own docker layer
COPY pom.xml .
RUN mvn -q -e dependency:go-offline
# now copy the sources and build
COPY src ./src
RUN mvn -q -e package -DskipTests dependency:copy-dependencies

# runtime stage: slim image with only a jre and the app
FROM eclipse-temurin:25-jre
WORKDIR /app/data
COPY --from=build /build/target/classes /app/classes
COPY --from=build /build/target/dependency /app/libs
EXPOSE 8000
CMD ["java", "-cp", "/app/classes:/app/libs/*", "org.group5.Main"]
