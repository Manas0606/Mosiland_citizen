FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY --from=maven:3.9.11-eclipse-temurin-17 /usr/share/maven /usr/share/maven
ENV PATH="/usr/share/maven/bin:${PATH}"
COPY . .
RUN mvn -B -Pproduction clean package
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/mosiland-citizen-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
