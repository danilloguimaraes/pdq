# pdq

Controle de jogos, presenças e cobranças da pelada. Roda só na estação, em `http://localhost:8080`.
Desenho em `docs/quadro/` (arquitetura em `docs/quadro/07-arquitetura.md`).

## Requisitos da estação
- JDK 21 Temurin pelo SDKMAN, sem virar o padrão: `sdk env install` (versão em `.sdkmanrc`).
  Os comandos Java passam por `bin/java21`, que acha o JDK 21 (`PDQ_JAVA_HOME` ou SDKMAN).
- Node 24 (`.nvmrc`). Outra linha do Node faz o `npm ci` falhar.
- Docker Engine com Compose v2.

## Comandos (da raiz)
| Etapa | Comando |
|---|---|
| lint | `npm ci --no-audit --no-fund && npm run lint && bin/java21 ./mvnw -B -q spotless:check` |
| tipos | `npm run tipos && bin/java21 ./mvnw -B -q -DskipTests test-compile` |
| build | `npm run build -w frontend && bin/java21 ./mvnw -B package -DskipITs` |
| integração | `bin/java21 ./mvnw -B verify -DskipUTs` |
| aceitação | `bin/java21 ./mvnw -B -q package -DskipTests && npx -w e2e playwright install chromium && bin/java21 npm run aceitacao -w e2e` |

Formatar: `npm run formatar` e `bin/java21 ./mvnw -B -q spotless:apply`.

## Uso na estação com Docker Compose (banco e aplicação)
1. Copie `infra/pdq.env.exemplo` para `~/.config/pdq/pdq.env` (permissão 0600) e preencha a senha do banco e a chave do LLM.
2. Suba tudo: `docker compose --env-file ~/.config/pdq/pdq.env -f infra/compose.yml up -d --build`. Abra `http://localhost:8080`.
3. Usuário: `docker compose --env-file ~/.config/pdq/pdq.env -f infra/compose.yml run --rm app usuario criar --login <login>`.
4. Histórico: ponha a exportação e o arquivo de revisão em `../pdq-migracao` (pasta irmã do repositório; outra com `PDQ_MIGRACAO_PASTA`)
   e rode `... run --rm app migracao carregar --exportacao /migracao/<exportação>.csv --revisao /migracao/<revisão>.csv --saida /migracao`.
   `preparar` e `conferir` seguem o mesmo formato. Depois de mudar o código: `... up -d --build app`.

## Uso na estação sem contêiner para a aplicação
1. Copie `infra/pdq.env.exemplo` para `~/.config/pdq/pdq.env` (permissão 0600) e preencha.
2. Banco: `docker compose --env-file ~/.config/pdq/pdq.env -f infra/compose.yml up -d banco`.
3. Build: `npm ci && npm run build -w frontend && bin/java21 ./mvnw -B package -DskipTests`.
4. Servidor: `bin/pdq servidor` (ou a unidade `infra/systemd/pdq.service`).
5. Usuário: `bin/pdq usuario criar --login <login>` (senha de 15 a 128 caracteres, pedida duas vezes, sem eco).
   Também `bin/pdq usuario senha|desativar|ativar --login <login>`. Saída 0 ok, 2 dado inválido, 3 login inexistente.

## Desenvolvimento
- Servidor: `bin/java21 ./mvnw -pl backend spring-boot:run -Dspring-boot.run.profiles=desenvolvimento`.
- Interface: `npm run dev -w frontend` (Vite com proxy de `/api` para 8080).
- LLM falso para testes manuais: `npm run llm-falso -w e2e` (API em 18081, controle em 18082).
