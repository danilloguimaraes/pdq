# ADR-10 Ferramentas de teste, ambiente de aceitação e dublês

- **Situação:** proposta (revista no V4: Java 21, Node 24, Playwright 1.66, limites do LLM na integração)
- **Requisitos ligados:** RNF-02, RNF-04, RNF-07, RNF-08, RNF-10, RNF-16, UC-01 a UC-16, P-20, P-25, P-28

## Contexto
O gate roda na estação, com testes de integração em Postgres real e aceitação de ponta a ponta no navegador. O plano (08) pede: relógio controlável, LLM falso com modos normal, fora do ar, lento e resposta inválida e registro de chamadas, falha de gravação forçada só em teste, expiração de sessão, catálogo de rotas e exportação real fora do Git. A estação tem JDK 17 como padrão do SDKMAN e Node 24; o projeto usa Java 21 (ADR-01) e Node 24 (ADR-02).

## Alternativas
Aceitação:
| Alternativa | A favor | Contra |
|---|---|---|
| Playwright (TypeScript) | Mesma linguagem da SPA. Rápido, espera automática, rastreamento. Roda processos externos (linha de comando da migração). Aceita Node 22.x, 24.x ou 26.x. | Mais uma pasta com `package.json`. |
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
| Limites curtos no perfil `integracao` (2 s lista, 3 s extrato) e atraso do WireMock acima deles | Usa o mesmo caminho de configuração do uso (`PDQ_LLM_LIMITE_*`). Suíte rápida. | Os valores do uso (60 s e 180 s) não são exercitados de ponta a ponta; ficam com teste de unidade da configuração. |
| Limites do uso e atraso real | Prova o valor real. | Cada CT de tempo esgotado levaria 1 a 3 min. |

## Decisão
- **Unidade:** JUnit 5, AssertJ, ArchUnit (`*Test.java`, Surefire, roda no `build`).
- **Integração:** Spring Boot Test, Testcontainers (Postgres 18 com `@ServiceConnection`), WireMock 3 no lugar do provedor (`*IT.java`, Failsafe). Pasta `backend/src/test/java/br/pdq/integracao/`. Relógio por `Clock` fixo no contexto. Falha por gatilho SQL. Perfil `integracao` em `backend/src/test/resources/application-integracao.yml` com `PDQ_LLM_LIMITE_LISTA` 2 s e `PDQ_LLM_LIMITE_EXTRATO` 3 s. O tempo esgotado é provado com atraso de 2,5 s (lista) e 3,5 s (extrato) no WireMock; o limite vale para a operação inteira, com a nova tentativa incluída (CT-LLM-03).
- **Aceitação:** Playwright 1.66 com Chromium, pasta `e2e/testes/`.
  - `e2e/ambiente/subir.ts` (usado no `webServer` do Playwright): sobe `e2e/ambiente/compose.yml` (Postgres 18 em `127.0.0.1:55432`, `tmpfs`), o LLM falso (API em 18081, controle em 18082) e `$JAVA_HOME/bin/java -jar suporte-aceitacao/target/pdq-aceitacao.jar` em `127.0.0.1:18080` com `PDQ_LLM_URL_BASE=http://127.0.0.1:18081`, limites de LLM curtos (lista 5 s, extrato 10 s) para o modo lento não atrasar a suíte. `JAVA_HOME` vem de `bin/java21`, que envolve o comando de aceitação do gate; sem ele, `subir.ts` falha com mensagem clara.
  - **C-15 `pdq-aceitacao.jar`** (módulo Maven `suporte-aceitacao`, depende do jar comum do `backend`): mesma aplicação mais `@Primary Clock` ajustável e rotas `/__teste/*` (`PUT /__teste/relogio {agora}`, `POST /__teste/usuarios {login, senha, ativo}`, `POST /__teste/banco/limpar`). Só nesse artefato. O `pdq.jar` de uso não tem nada disso. As rotas `/__teste/*` ficam fora do catálogo de RNF-02.
  - **C-16 LLM falso** (`e2e/llm-falso/`): responde `POST /v1/messages` no formato do provedor. Controle: `PUT /roteiro` (resposta por SHA-256 do texto ou do arquivo, ou sequência por chamada), `PUT /modo` (`normal`, `fora_do_ar` fecha a porta da API, `lento` atrasa além do limite, `resposta_invalida` devolve JSON fora do esquema), `GET /chamadas` e `DELETE /chamadas` (registro de cada chamada, com o corpo).
  - **Apoios** (`e2e/apoio/`): limpar banco e criar a massa base antes de cada CT; contar tabelas; criar e remover gatilho de falha (ex.: `before insert on cobranca` para CT-A041; `on pagamento` para CT-A093 e CT-A119; `on pendencia` para CT-A056; segunda inserção em `cobranca` para CT-A072); ajustar relógio; rodar `bin/pdq migracao ...` contra o banco de teste. Senha dos usuários de teste vem de `PDQ_E2E_SENHA` (com valor padrão gerado na execução, nunca no repositório, com pelo menos 15 caracteres).
  - Expiração (CT-A006): o teste avança o relógio 8 h e 1 min.
  - Catálogo (CT-A004, CT-A005): lido de `contratos/catalogo-rotas.json`.
- **Versões das ferramentas de execução:** Java 21 por `bin/java21` em todo comando Maven e na aceitação; Node 24 (`engine-strict`). O navegador é instalado por `npx -w e2e playwright install chromium` no próprio gate.
- **Execuções separadas, fora do gate:** `@provedor-real` (exige `PDQ_LLM_CHAVE`) e `@historico-real` (exige `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`).

## Consequências
- O gate precisa de Docker, JDK 21 (SDKMAN, achado por `bin/java21`) e Node 24 na estação. Sem o JDK 21, o primeiro comando Maven sai com 1 e diz como instalar.
- O formato de resposta do provedor fica imitado em dois lugares (WireMock e C-16). Mudança de versão da API exige atualizar os dois; o teste com o provedor real, rodado antes de cada entrega, pega a diferença.
- O banco de aceitação é limpo antes de cada CT, então os CTs que dependem de estado anterior (08, "Dados e ambiente") montam o estado pelo apoio ou rodam em grupo serial.
- Os limites reais do LLM (60 s e 180 s) são conferidos por teste de unidade da configuração e pela medição manual (CT-A145), não pela suíte de integração.

Fontes:
- [Playwright, Installation](https://playwright.dev/docs/intro)
- [Playwright releases](https://github.com/microsoft/playwright/releases)
