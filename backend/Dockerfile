# Image du serveur English Coach AI. Construire depuis la racine du dépôt :
#   ./gradlew :backend:installDist && docker build -f backend/Dockerfile -t english-coach-backend .
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY backend/build/install/backend /app
USER app
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["/app/bin/backend"]
