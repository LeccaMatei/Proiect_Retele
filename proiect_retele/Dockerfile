FROM eclipse-temurin:17-jre-jammy

WORKDIR /app
COPY target/proiect-retele-1.0.0.jar /app/proiect-retele.jar

EXPOSE 8500

CMD ["java", "-cp", "/app/proiect-retele.jar", "ro.ase.csie.server.Server"]
