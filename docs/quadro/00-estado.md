# Estado do produto pdq

- **Pedido:** Rodar o processo no PDQ (github.com/danilloguimaraes/pdq) a partir da especificação do MVP em `docs/especificacao.md` (branch feature/recomeco-mvp), que já cobre problema, necessidades e boa parte dos casos de uso; usar como entrada em vez de refazer do zero. Tudo da primeira versão (branch develop e branches feature/issue-N) é ignorado. Quadro versionado no repositório, na branch feature/recomeco-mvp. Stack a decidir na arquitetura; preferência por Java e TypeScript, sem ser condição; Postgres já definido. Commits Conventional Commits pt-BR, uma linha, --no-verify, issue #0. Não mexer na main nem na develop. Cada validação é aprovada pelo Danillo.
- **Issue/workitem:** #0 (sem issue no momento)
- **Repositório:** `/home/danillo/workspace/danillo/pdq`
- **Quadro:** `/home/danillo/workspace/danillo/pdq/docs/quadro` (dentro do repositório)
- **Branch do produto:** `feature/recomeco-mvp` (definida pelo Danillo)
- **Aguardando:** nada
- **Voltas:** desenho 3/3, testes 0/3, gate 0/3

## Artefatos

Situação: `falta`, `em andamento`, `pronto` ou `validado`. Uma linha muda a cada gravação.

| Passo | Artefato | Situação | Atualizado |
|---|---|---|---|
| 1 | 01-problema.md | validado | 2026-12-16 |
| 2 | 02-necessidades.md | validado | 2026-12-16 |
| 3 | 03-casos-de-uso/ | validado | 2026-12-16 |
| 4 | 04-dominio.md | validado | 2026-12-17 |
| 5 | 05-ux.md | validado | 2026-12-17 |
| 6 | 06-ui.md + prototipo/ | validado | 2026-12-17 |
| 7 | 07-arquitetura.md + adr/ + gate.json | validado | 2026-12-17 |
| 8 | 08-plano-testes.md (parte n2n) | pronto | 2026-12-17 |
| 8 | 08-plano-testes.md (parte integração) | pronto | 2026-12-17 |
| base | fatia base (estrutura do repositório) | falta | |
| 12 | 12-versionamento.md | falta | |
| 13 | 13-release.md | falta | |

## Fatias

Uma linha por caso de uso, criada depois do V2. Situação de cada coluna: `falta`, `em andamento`, `pronto`, `falhou`.

| UC | Cópia de trabalho | Integração (9) | Aceitação (10) | Implementação (11) | Integrada |
|---|---|---|---|---|---|
| base | /home/danillo/workspace/danillo/pdq | n/a | n/a | pronto | sim |
| UC-01 | /home/danillo/workspace/danillo/pdq.fatias/uc-01 | em andamento | em andamento | falta | não |
| UC-02 | /home/danillo/workspace/danillo/pdq.fatias/uc-02 | em andamento | em andamento | falta | não |
| UC-03 | /home/danillo/workspace/danillo/pdq.fatias/uc-03 | em andamento | em andamento | falta | não |
| UC-04 | /home/danillo/workspace/danillo/pdq.fatias/uc-04 | em andamento | em andamento | falta | não |
| UC-05 | /home/danillo/workspace/danillo/pdq.fatias/uc-05 | em andamento | em andamento | falta | não |
| UC-06 | /home/danillo/workspace/danillo/pdq.fatias/uc-06 | em andamento | em andamento | falta | não |
| UC-07 | /home/danillo/workspace/danillo/pdq.fatias/uc-07 | em andamento | em andamento | falta | não |
| UC-08 | /home/danillo/workspace/danillo/pdq.fatias/uc-08 | em andamento | em andamento | falta | não |
| UC-09 | /home/danillo/workspace/danillo/pdq.fatias/uc-09 | em andamento | em andamento | falta | não |
| UC-10 | /home/danillo/workspace/danillo/pdq.fatias/uc-10 | em andamento | em andamento | falta | não |
| UC-11 | /home/danillo/workspace/danillo/pdq.fatias/uc-11 | em andamento | em andamento | falta | não |
| UC-12 | /home/danillo/workspace/danillo/pdq.fatias/uc-12 | em andamento | em andamento | falta | não |
| UC-13 | /home/danillo/workspace/danillo/pdq.fatias/uc-13 | em andamento | em andamento | falta | não |
| UC-14 | /home/danillo/workspace/danillo/pdq.fatias/uc-14 | em andamento | em andamento | falta | não |
| UC-15 | /home/danillo/workspace/danillo/pdq.fatias/uc-15 | em andamento | em andamento | falta | não |
| UC-16 | /home/danillo/workspace/danillo/pdq.fatias/uc-16 | em andamento | em andamento | falta | não |
| UC-17 | /home/danillo/workspace/danillo/pdq.fatias/uc-17 | em andamento | em andamento | falta | não |

## Validações

| Ponto | Quando | Resultado | Observação |
|---|---|---|---|
| V1 | 2026-12-16 | ok | confirmado pelo Danillo na thread em 2026-12-17; da planilha só o Histórico, Página5 fora (S-02, N-25 ajustados) |
| V2 | 2026-12-17 | ok | Danillo na thread; premissas RN-51, RN-58, RN-67 mantidas |
| V3 | 2026-12-17 | ok | Danillo: "vou com suas recomendações. ok aprovadas"; sem "aceitar todas", mover parcial, nome escrito vira apelido |
| V4 | 2026-12-17 | ok | idem; provedor Anthropic mantido; versão de JDK/Node a confirmar |

## Histórico

| Quando | Passo | Resultado | Observação |
|---|---|---|---|
| 2026-12-16 | preparação | quadro criado | quadro em docs/quadro, branch feature/recomeco-mvp, issue #0 |
| 2026-12-16 | 1 | pronto | sem pergunta que bloqueia; 9 perguntas não bloqueantes com premissa |
| 2026-12-16 | 2 | pronto | 32 necessidades, 16 RNF; V1 aguardando |
| 2026-12-16 | 1 | ajuste | S-06 reescrito conforme P-02 (só redação) |
| 2026-12-16 | V1 | validado | ajustes da decisão sobre a Página5 em 01 e 02 |
| 2026-12-16 | 3 | pronto | 16 UCs; V2 aguardando |
| 2026-12-17 | V2 | validado | disparados 4, 5 e 8 n2n |
| 2026-12-17 | 4 | pronto | 13 entidades, 41 invariantes; P-07 tratada |
| 2026-12-17 | 5 | pronto | jornadas dos 16 UCs; disparados 6 e 7 |
| 2026-12-17 | 8 n2n | pronto | 147 CTs, 112 CAs cobertos |
| 2026-12-17 | 7 | pronto | Java 25 + Spring Boot 4.2, React/TS, Postgres 18; 10 ADRs; gate.json montado |
| 2026-12-17 | 6 | pronto | 29 páginas de protótipo; V3 e V4 aguardando |
| 2026-12-17 | 8 integração | pronto | 189 CTs n2n, 109 de integração |
| 2026-12-17 | V3, V4 | validado | volta de alinhamento em 04, 05, 06 e 07 a seguir |
| 2026-12-17 | volta desenho 1 | em andamento | 03 (P-18, P-27, P-09, P-10, P-11, RN-09), 04 (P-22), 05 (P-23, P-26) |
| 2026-12-17 | volta desenho 1 | pronto | 03, 04, 05, 06 e 08 alinhados; volta 2 para P-31 a P-34 |
| 2026-12-17 | volta desenho 3 | em andamento | 07 (P-28, P-31, contrato com cobrança já dispensada, Java 21 e Node 24) e texto de UC-13 E4 em 05 |
| 2026-12-17 | volta desenho 3 | pronto | 07 com Java 21 e Node 24, códigos e contrato de mover; gate.json atualizado; limite de 3 voltas de desenho atingido |
| 2026-12-17 | ajuste do protótipo | pronto | foto e contatos do jogador, perfil do local, valor por N partidas (P-37) |
| 2026-12-17 | volta 4 do desenho | pronto | pedidos do Danillo (P-37, P-38, P-39) levados a 01 a 08; aguarda revalidação |
| 2026-12-17 | ambiente | pronto | Java 21.0.13 Temurin instalado pelo SDKMAN com ok do Danillo |
| 2026-12-17 | revalidação V1 a V4 (volta 4) | ok | Danillo: "ok" às regras decididas na volta 4 |
| 2026-12-17 | fatia base | pronto | gate completo passou; commit 67898d5 |
