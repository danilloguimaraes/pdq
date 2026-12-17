# ADR-10 Ferramentas de teste, ambiente de aceitação e dublês

- **Situação:** proposta (revista no V4: Java 21, Node 24, Playwright 1.66, limites do LLM na integração; revista na volta 3: imagens sintéticas, RNF-17 a RNF-20, relógio para N)
- **Requisitos ligados:** RNF-02, RNF-04, RNF-06, RNF-07, RNF-08, RNF-10, RNF-16, RNF-17, RNF-18, RNF-19, RNF-20, UC-01 a UC-17, P-20, P-25, P-28

## Contexto
O gate roda na estação, com testes de integração em Postgres real e aceitação de ponta a ponta no navegador. O plano (08) pede: relógio controlável, LLM falso com modos normal, fora do ar, lento e resposta inválida e registro de chamadas, falha de gravação forçada só em teste, expiração de sessão, catálogo de rotas e exportação real fora do Git. A volta 3 pede ainda: arquivos de imagem para foto do jogador e do local (válidos, inválidos, com GPS no EXIF), prova de que a exclusão não deixa resto, prova de que foto e contato não vão ao LLM, e N de partidas que depende de "hoje". A estação tem JDK 17 como padrão do SDKMAN e Node 24; o projeto usa Java 21 (ADR-01) e Node 24 (ADR-02).

## Alternativas
Aceitação:
| Alternativa | A favor | Contra |
|---|---|---|
| Playwright (TypeScript) | Mesma linguagem da SPA. Rápido, espera automática, rastreamento. Envia arquivos (`setInputFiles`). Roda processos externos (linha de comando da migração e da cópia). Aceita Node 22.x, 24.x ou 26.x. | Mais uma pasta com `package.json`. |
| Selenium (Java) | Mesma linguagem do servidor. | Mais lento e mais frágil; sem rastreamento equivalente. |

Dublê do LLM na aceitação:
| Alternativa | A favor | Contra |
|---|---|---|
| Servidor falso HTTP do provedor (C-16), apontado por `PDQ_LLM_URL_BASE` | Exercita o adaptador real. "Fora do ar" é conexão recusada de verdade. Nenhum código de teste no jar de uso. | Precisa imitar o formato de resposta do provedor. |
| Implementação falsa da porta dentro da aplicação, por perfil | Simples. | Código de teste no jar de uso. Não prova o adaptador. |

Falha de gravação:
| Alternativa | A favor | Contra |
|---|---|---|
| Gatilho SQL criado pelo teste no banco de teste | Zero código no jar de uso. Falha no meio da transação, depois de parte gravada. | Teste conhece o nome das tabelas. |
| Ponto de injeção no código | Controle fino. | Código de teste no produto (o plano proíbe no ambiente de uso). |

Limites do LLM na integração:
| Alternativa | A favor | Contra |
|---|---|---|
| Limites curtos no perfil `integracao` (2 s lista, 3 s extrato) e atraso do WireMock acima deles | Usa o mesmo caminho de configuração do uso. Suíte rápida. | Os valores do uso (60 s e 180 s) não são exercitados de ponta a ponta; ficam com teste de unidade da configuração. |
| Limites do uso e atraso real | Prova o valor real. | Cada CT de tempo esgotado levaria 1 a 3 min. |

Imagens de teste:
| Alternativa | A favor | Contra |
|---|---|---|
| Arquivos sintéticos versionados (cor sólida ou padrão, sem pessoa), em pastas liberadas no `.gitignore` | Repetíveis; um arquivo com GPS no EXIF prova a limpeza; o mesmo arquivo serve à integração e à aceitação. | Arquivos binários no repositório (pequenos). |
| Imagens geradas pelo teste em tempo de execução | Nada binário no repositório. | O JDK não grava EXIF com GPS de forma simples; o caso mais importante ficaria sem prova. |

## Decisão
- **Unidade:** JUnit 5, AssertJ, ArchUnit (`*Test.java`, Surefire, roda no `build`). Regras ArchUnit: `dominio` sem Spring, JDBC, Jackson nem `javax.imageio`; só `br.pdq.llm.adaptador` usa cliente HTTP; `br.pdq.llm` não depende de `cadastro` nem de `imagens` (RNF-19).
- **Integração:** Spring Boot Test, Testcontainers (Postgres 18 com `@ServiceConnection`), WireMock 3 no lugar do provedor (`*IT.java`, Failsafe). Pasta `backend/src/test/java/br/pdq/integracao/`. Relógio por `Clock` fixo no contexto. Falha por gatilho SQL. Perfil `integracao` com `PDQ_LLM_LIMITE_LISTA` 2 s e `PDQ_LLM_LIMITE_EXTRATO` 3 s; tempo esgotado provado com atraso de 2,5 s e 3,5 s no WireMock. Testes de RNF da volta 3: lista fixa de colunas de `jogador`, `local`, `jogador_foto` e `local_foto` (RNF-17); depois de remover foto ou excluir jogador ou local, nenhuma linha de foto do dono e GET 404 (RNF-18); corpo capturado pelo WireMock sem os contatos e sem bytes das fotos gravados antes (RNF-19); GET de foto sem sessão 401 (RNF-20); cópia e restauração com fotos e retenção por idade (RNF-06, RNF-18).
- **Imagens sintéticas:** `backend/src/test/resources/imagens/` e `e2e/dados/imagens/`: JPEG de 1 MB com EXIF e GPS, JPEG com orientação 6 (girada), JPEG de 6 MB, PNG com transparência, PNG opaco, WebP, WebP animado, arquivo corrompido com cabeçalho JPEG, PDF e MP4 pequenos (tipo não aceito), PNG com cabeçalho declarando dimensões acima de 50 milhões de pixels. Nenhuma tem pessoa.
- **Aceitação:** Playwright 1.66 com Chromium, pasta `e2e/testes/`.
  - `e2e/ambiente/subir.ts` (usado no `webServer` do Playwright): sobe `e2e/ambiente/compose.yml` (Postgres 18 em `127.0.0.1:55432`, `tmpfs`), o LLM falso (API em 18081, controle em 18082) e `$JAVA_HOME/bin/java -jar suporte-aceitacao/target/pdq-aceitacao.jar` em `127.0.0.1:18080` com `PDQ_LLM_URL_BASE=http://127.0.0.1:18081`, limites de LLM curtos (lista 5 s, extrato 10 s). `JAVA_HOME` vem de `bin/java21`.
  - **C-15 `pdq-aceitacao.jar`** (módulo Maven `suporte-aceitacao`): mesma aplicação mais `@Primary Clock` ajustável e rotas `/__teste/*` (`PUT /__teste/relogio {agora}`, `POST /__teste/usuarios {login, senha, ativo}`, `POST /__teste/banco/limpar`). Só nesse artefato. As rotas `/__teste/*` ficam fora do catálogo de RNF-02. O relógio ajustável cobre os CTs de N de partidas (CA-146 a CA-151: "hoje" 17/12/2026 e 01/01/2027).
  - **C-16 LLM falso** (`e2e/llm-falso/`): responde `POST /v1/messages` no formato do provedor. Controle: `PUT /roteiro`, `PUT /modo` (`normal`, `fora_do_ar`, `lento`, `resposta_invalida`), `GET /chamadas` e `DELETE /chamadas`.
  - **Apoios** (`e2e/apoio/`): limpar banco e criar a massa base antes de cada CT; contar tabelas; criar e remover gatilho de falha (ex.: `before insert on cobranca` para CT-A041; `on pagamento` para CT-A093 e CT-A119; `on pendencia` para CT-A056; segunda inserção em `cobranca` para CT-A072; segunda inserção em `local_foto` para o envio tudo ou nada); ajustar relógio; rodar `bin/pdq migracao ...` e `bin/pdq-backup` contra o banco de teste. Senha dos usuários de teste vem de `PDQ_E2E_SENHA` (gerada na execução, com pelo menos 15 caracteres).
  - Expiração (CT-A006): o teste avança o relógio 8 h e 1 min.
  - Catálogo (CT-A004, CT-A005): lido de `contratos/catalogo-rotas.json`, rotas de foto incluídas.
- **Versões das ferramentas de execução:** Java 21 por `bin/java21` em todo comando Maven e na aceitação; Node 24 (`engine-strict`). O navegador é instalado por `npx -w e2e playwright install chromium` no próprio gate.
- **Execuções separadas, fora do gate:** `@provedor-real` (exige `PDQ_LLM_CHAVE`) e `@historico-real` (exige `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`).

## Consequências
- O gate precisa de Docker, JDK 21 (SDKMAN, achado por `bin/java21`) e Node 24 na estação. Nada novo na volta 3.
- O formato de resposta do provedor fica imitado em dois lugares (WireMock e C-16). O teste com o provedor real, rodado antes de cada entrega, pega a diferença.
- O banco de aceitação é limpo antes de cada CT; os CTs que dependem de estado anterior montam o estado pelo apoio ou rodam em grupo serial.
- Os limites reais do LLM (60 s e 180 s) são conferidos por teste de unidade da configuração e pela medição manual (CT-A145).
- Os arquivos de imagem de teste ficam no repositório, pequenos e sem pessoa; o `.gitignore` só libera as duas pastas.

Fontes:
- [Playwright, Installation](https://playwright.dev/docs/intro)
- [Playwright releases](https://github.com/microsoft/playwright/releases)
- [metadata-extractor no Maven Central](https://central.sonatype.com/artifact/com.drewnoakes/metadata-extractor)
