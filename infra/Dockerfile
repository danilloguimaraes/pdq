# Imagem da aplicação pdq (servidor e linha de comando) para rodar no docker compose de infra/compose.yml.
# Construída a partir da raiz do repositório: interface (Vite) + jar do backend (Spring Boot) + JRE 21.

FROM node:24-bookworm-slim AS interface
WORKDIR /fonte
COPY package.json package-lock.json ./
COPY frontend/package.json frontend/
COPY e2e/package.json e2e/
RUN npm ci --no-audit --no-fund --ignore-scripts
COPY frontend frontend
RUN npm run build -w frontend

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /fonte
COPY pom.xml ./
COPY backend/pom.xml backend/
COPY suporte-aceitacao/pom.xml suporte-aceitacao/
RUN mvn -B -q -pl backend -am dependency:go-offline -DskipTests || true
COPY backend backend
COPY --from=interface /fonte/frontend/dist frontend/dist
RUN mvn -B -q -pl backend -am package -DskipTests

FROM eclipse-temurin:21-jre
# Roda com o uid/gid 1000 (o usuário da estação), para ler a exportação do Histórico (permissão 0600) e gravar
# os relatórios da migração com o mesmo dono. Outro uid: "user:" no compose.
RUN mkdir -p /dados /migracao && chown 1000:1000 /dados /migracao
COPY --from=backend /fonte/backend/target/pdq.jar /app/pdq.jar
USER 1000:1000
ENV SPRING_PROFILES_ACTIVE=uso \
    SERVER_ADDRESS=0.0.0.0 \
    PDQ_DADOS=/dados
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/pdq.jar"]
CMD ["servidor"]
