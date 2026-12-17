# 07 Arquitetura e design

Entradas: `02-necessidades.md` (16 RNF, restrições), `03-casos-de-uso/` (UC-01 a UC-16), `04-dominio.md`, `05-ux.md` (inventário de telas), `08-plano-testes.md` (parte n2n), `pendencias.md` e `docs/especificacao.md`. Trata P-08, P-13, P-14, P-15, P-19 e P-20. Volta do V4: versões da estação (P-25), códigos que faltavam (P-28), contrato de "mover" (P-31), cobrança já dispensada na pendência (P-35, RN-74) e alinhamento ao domínio novo (INV-14, INV-37, INV-38, INV-42). Versões conferidas na web em 16/12/2026 (fontes no fim).

Visão geral: um monólito modular em Java, que serve uma SPA em TypeScript e grava no Postgres, rodando só na estação, preso a 127.0.0.1. A migração e a rotina de usuário rodam pelo mesmo código, como linha de comando. O serviço de LLM fica atrás de uma porta (`ServicoLlm`). Em teste ele é trocado por WireMock (integração) ou por um servidor falso (aceitação).

## Stack
| Camada | Escolha | ADR |
|---|---|---|
| Linguagem do servidor | Java 21 (LTS), Eclipse Temurin, instalado pelo SDKMAN no usuário. `maven.compiler.release=21` | ADR-01 |
| Framework do servidor | Spring Boot 4.2 (Spring Framework 7, Spring Security 7), monólito modular. Boot 4.2 exige Java 17 ou mais e é compatível até Java 27 | ADR-01 |
| Interface | SPA em TypeScript com React 19, React Router, TanStack Query, Vite 8. Servida pelo próprio servidor | ADR-02 |
| Banco | PostgreSQL 18 (18.7 na data da pesquisa), em contêiner Docker, porta só em 127.0.0.1 | ADR-03, ADR-08 |
| Acesso a dados | SQL explícito com `JdbcClient` do Spring. Migrações de esquema com Flyway | ADR-03 |
| Dinheiro | Inteiro em centavos (`bigint`) no banco, no domínio (`Dinheiro`) e no JSON (`...Centavos`) | ADR-03 |
| Arquivos de extrato | `bytea` no próprio Postgres, um registro por conteúdo (SHA-256) | ADR-03 |
| Serviço de LLM | Anthropic API, modelo `claude-sonnet-5-5`, saída em JSON Schema (`output_config.format`), SDK `com.anthropic:anthropic-java` 2.x | ADR-04 |
| Leitura do extrato | Assíncrona, com guarda da leitura por conteúdo do arquivo | ADR-05 |
| Casamento de nomes e identidade da entrada | Chave de nome (RN-09 + P-19), critério de semelhança e chave de identidade normalizada | ADR-06 |
| Autenticação | Spring Security, senha em Argon2id, sessão por cookie, CSRF, expiração por inatividade de 8 h medida pelo relógio da aplicação | ADR-07 |
| Implantação e cópia | Docker Compose (Postgres), serviço `systemd --user` (aplicação), `pg_dump` diário por `systemd` timer | ADR-08 |
| Migração do Histórico | Linha de comando no mesmo jar. Entrada CSV da aba. Revisão em CSV. Relatório em texto | ADR-09 |
| Build | Maven (wrapper `./mvnw`) para Java, chamado por `bin/java21` (garante o JDK 21). npm workspaces para `frontend` e `e2e`. Node 24 LTS (`.nvmrc`, `engines` `^24`, `engine-strict`) | ADR-01, ADR-02 |
| Testes | JUnit 5 + AssertJ + ArchUnit (unidade). Testcontainers + WireMock (integração). Playwright 1.66 (aceitação n2n) com LLM falso e artefato de suporte só de teste | ADR-10 |

## Componentes
| Componente | Responsabilidade | UCs atendidos |
|---|---|---|
| C-01 SPA (`frontend/`) | Telas T-01 a T-20 e diálogos D-01 a D-04. Estado da conferência na memória e em `sessionStorage` (rascunho). Formata dinheiro e datas. Não guarda regra de negócio além de validação de formulário. Em D-03, esconde "Dispensar" e o campo de motivo quando `cobranca.situacao` é `dispensada` (RN-74). | UC-01 a UC-14 |
| C-02 Acesso (`br.pdq.acesso`) | Login, logout, sessão, expiração por inatividade, CSRF, filtro de cabeçalho `Host`, `Cache-Control: no-store` nas rotas `/api`. | UC-01 (e guarda todos) |
| C-03 Cadastro (`br.pdq.cadastro`) | Agregados Jogador (com apelidos) e Local. Regras RN-04 a RN-12. | UC-02, UC-03 |
| C-04 Casamento de nomes (`br.pdq.casamento`) | `ChaveDeNome`, classificação reconhecido/dúvida/novo (RN-20), sugestão de convidante pela anotação (RN-24), sugestão de jogador pagador (RN-49). Só leitura, sem LLM. | UC-05, UC-06, UC-10 |
| C-05 Jogos e listas (`br.pdq.jogos`) | Agregado Jogo (presenças com nome como escrito, versões da lista). Abrir, editar, excluir jogo. Estruturar (via C-09), prévia, confirmar e substituir lista (RN-18 a RN-30). Na confirmação, cria o apelido de lista do jogador escolhido em cada item, também na troca de jogador (INV-42). | UC-04, UC-05, UC-06 |
| C-06 Financeiro (`br.pdq.financeiro`) | Configuração de valor, Cobrança (com pagamentos), geração de mensalidades, pagamento em dinheiro, dispensa (RN-25, RN-29, RN-31 a RN-44, RN-58). Não consulta pendência: pendência aberta não bloqueia pagamento nem dispensa (RN-73, INV-37). | UC-05, UC-06, UC-07, UC-08, UC-09, UC-12 |
| C-07 Pendências (`br.pdq.pendencias`) | Agregado Pendência. Criação na recolagem, no máximo uma aberta por cobrança (INV-37). Resolução manter, dispensar ou mover sobre o estado atual da cobrança (RN-59 a RN-61, RN-73, RN-74, INV-38). | UC-06, UC-13 |
| C-08 Extratos (`br.pdq.extratos`) | Envio e guarda do arquivo, leitura assíncrona (via C-09), guarda da leitura, identidade e contagem de ocorrências (RN-48), sugestão de cobrança (RN-50), prévia e confirmação da conciliação (RN-45 a RN-55), situação do arquivo (P-15). | UC-10 |
| C-09 Porta de LLM (`br.pdq.llm`) | Interface `ServicoLlm` e adaptador Anthropic. Monta o pedido só com o texto ou o arquivo, valida a resposta contra o esquema, mapeia falhas. Prompts e esquemas versionados em `backend/src/main/resources/llm/`. | UC-05, UC-06, UC-10 |
| C-10 Consultas (`br.pdq.consultas`) | Leituras sem efeito: início, cobranças em aberto, cobranças do jogador, presenças por jogador, jogos, pendências. Totais calculados na consulta (RN-62). | UC-11, UC-13, UC-14 (e T-02) |
| C-11 Persistência | Postgres 18, Flyway (`backend/src/main/resources/db/migration`), repositórios por agregado com `JdbcClient`, restrições de unicidade e checagem no banco. | todos |
| C-12 Linha de comando administrativa (`br.pdq.cli.usuario`) | `pdq usuario criar`, `pdq usuario senha`, `pdq usuario desativar`, `pdq usuario ativar` (RN-03). Senha lida do terminal sem eco, de 15 a 128 caracteres. | UC-01 |
| C-13 Linha de comando de migração (`br.pdq.migracao`) | `pdq migracao preparar`, `pdq migracao carregar`, `pdq migracao conferir`. Lê só a exportação (RN-64). | UC-15, UC-16 |
| C-14 Cópia de segurança (`infra/`, `bin/pdq-backup`) | `pg_dump` diário, retenção, verificação de restauração em banco limpo. | RNF-06 |
| C-15 Suporte de aceitação (`suporte-aceitacao/`, só teste) | Artefato separado que embute a aplicação e acrescenta: relógio ajustável, criação de usuário de teste, limpeza do banco. Não entra no jar de uso. | testes |
| C-16 LLM falso (`e2e/llm-falso/`, só teste) | Servidor HTTP que imita o endpoint de mensagens do provedor. Modos normal, fora do ar, lento, resposta inválida. Registra cada chamada. | testes |

Camadas dentro de cada módulo Java: `dominio` (Java puro, sem Spring), `aplicacao` (serviços de caso de uso, transação), `adaptador.web` (controladores REST), `adaptador.persistencia` (repositórios SQL). Os eventos de domínio de 04 ficam como registro conceitual. Não há barramento de eventos: cada operação devolve o resultado que a tela mostra.

## Contratos

Convenções de todos os contratos HTTP:
- Base `/api`, JSON UTF-8. Datas `aaaa-mm-dd`. Mês de referência `aaaa-mm`. Data e hora ISO 8601 com fuso. Dinheiro sempre inteiro em centavos, campo com sufixo `Centavos`.
- Toda rota `/api/**` exige sessão, salvo `POST /api/sessao` e `GET /api/sessao` (este responde 401 sem sessão). Sem sessão: 401 `sessao_ausente`; sessão vencida: 401 `sessao_expirada`. Toda rota que muda estado exige o cabeçalho `X-XSRF-TOKEN` igual ao cookie `XSRF-TOKEN`; sem ele: 403 `csrf_invalido`.
- Erros em `application/problem+json` (RFC 9457): `{"status": 422, "codigo": "...", "detalhe": "...", "campos": [{"campo": "nome", "codigo": "nome_vazio"}], "itens": [{"ref": "...", "codigo": "...", "dados": {}}]}`. `campos` aponta campo de formulário ou parâmetro. `itens` aponta item de conferência (índice do item da lista, chave da entrada do extrato ou posição em `destinos`). Quando há mais de um erro de item, `codigo` traz o primeiro e `itens` traz todos.
- Status: 200 ok, 201 criado, 202 aceito (processamento em andamento), 204 sem corpo, 400 `requisicao_invalida`, 401, 403, 404 `nao_encontrado`, 409 conflito de estado ou unicidade, 413 `arquivo_grande`, 415 `tipo_nao_aceito`, 421 `host_invalido`, 422 regra de negócio, 500 `gravacao_falhou` (nada gravado), 502 `llm_indisponivel` ou `llm_resposta_invalida`, 504 `llm_tempo_esgotado`.
- **400 `requisicao_invalida` (P-28):** JSON malformado; parâmetro de consulta com valor fora do aceito (enumeração fora da lista, booleano diferente de `true` ou `false`, id não numérico, data fora de `aaaa-mm-dd`); campo do corpo com tipo errado (texto onde se espera número, número com casas decimais ou fora de 64 bits em campo `...Centavos`, data fora do formato). Traz `campos:[{campo, codigo:"formato_invalido"}]`. Nada é gravado e nenhuma regra é avaliada. Valor no formato certo mas proibido pela regra (ex.: `valorCentavos` 0 ou negativo) é 422 com o código do contrato. Mantêm o código próprio já publicado: CT-API-04 (`situacao_invalida`), CT-API-13 e CT-API-40 (`filtro_invalido`), CT-API-23 (`mes_invalido`).
- Resposta 409 `confirmacao_necessaria` traz `"codigo"` do aviso (ex.: `nome_repetido`, `data_nao_e_quinta`). O cliente repete o pedido com `"confirmar": true`.
- Pendência aberta não bloqueia nenhuma operação sobre a cobrança (RN-73, INV-37). Nenhum contrato devolve erro por causa dela.

| Contrato | Entre | Formato (rota, método, payload, status, erros) |
|---|---|---|
| CT-API-01 Entrar | C-01 → C-02 | `POST /api/sessao` `{login, senha}` → 200 `{login, hoje}` e cookie de sessão. 401 `credenciais_invalidas` (mesmo código para usuário inexistente, senha errada e inativo, RN-02). 400. 403 `csrf_invalido`. |
| CT-API-02 Sessão atual | C-01 → C-02 | `GET /api/sessao` → 200 `{login, hoje, expiraPorInatividadeEm}`. 401 `sessao_ausente` ou `sessao_expirada`. `hoje` vem do relógio da aplicação; a SPA usa esse valor para datas sugeridas. |
| CT-API-03 Sair | C-01 → C-02 | `DELETE /api/sessao` → 204. Invalida a sessão. Sem sessão: 204. |
| CT-API-04 Listar jogadores | C-01 → C-03 | `GET /api/jogadores?busca=&situacao=ativos|inativos|todos` → 200 `[{id, nome, tipo, posicaoPadrao, convidante:{id,nome}|null, ativo, apelidos:[{id, texto, origem}]}]`. Busca pela chave de nome em nome e apelidos. 400 `situacao_invalida`. |
| CT-API-05 Ver jogador | C-01 → C-03 | `GET /api/jogadores/{id}` → 200 jogador completo com apelidos e origem. 404. |
| CT-API-06 Cadastrar jogador | C-01 → C-03 | `POST /api/jogadores` `{nome, tipo, posicaoPadrao|null, convidanteId|null, apelidos:[texto], confirmar:false}` → 201 `{jogador, avisos:[{codigo:"apelido_de_outro_jogador", texto, outroJogador}]}`. 409 `confirmacao_necessaria` + `nome_repetido` (RN-04). 422 `campos`: `nome_vazio`, `tipo_vazio`, `convidante_proprio`, `convidante_inexistente`, `apelido_vazio`, `apelido_repetido`. |
| CT-API-07 Alterar jogador | C-01 → C-03 | `PUT /api/jogadores/{id}` mesmo corpo de CT-API-06 sem `apelidos` → 200 jogador. 404. 409 `confirmacao_necessaria`. 422 como CT-API-06. |
| CT-API-08 Adicionar apelido | C-01 → C-03 | `POST /api/jogadores/{id}/apelidos` `{texto}` → 201 `{apelido:{id, texto, origem:"cadastro"}, avisos}`. 404. 422 `apelido_vazio`, `apelido_repetido` (RN-08, chave de nome). |
| CT-API-09 Remover apelido | C-01 → C-03 | `DELETE /api/jogadores/{id}/apelidos/{apelidoId}` → 204. 404. |
| CT-API-10 Inativar ou reativar | C-01 → C-03 | `PUT /api/jogadores/{id}/situacao` `{ativo: bool}` → 200 jogador. 404. |
| CT-API-11 Excluir jogador | C-01 → C-03 | `DELETE /api/jogadores/{id}` → 204. 404. 409 `jogador_com_registros` `{motivos:["presenca","cobranca","pagamento","convidante"]}` (RN-10). |
| CT-API-12 Locais | C-01 → C-03 | `GET /api/locais` → 200 `[{id, nome, jogos}]`. `POST /api/locais` `{nome}` → 201. `PUT /api/locais/{id}` `{nome}` → 200. `DELETE /api/locais/{id}` → 204. Erros: 404; 409 `local_repetido` `{localExistente}` (RN-11); 409 `local_com_jogos` (RN-12); 422 `nome_vazio`. |
| CT-API-13 Listar jogos | C-01 → C-10 | `GET /api/jogos?de=&ate=&origem=sistema|migracao&situacao=aberto|conferido` → 200 `[{id, data, local:{id,nome}, origem, situacao, presentes, faltas, reservas}]` (totais calculados, RN-62). 400 `filtro_invalido`. |
| CT-API-14 Abrir jogo | C-01 → C-05 | `POST /api/jogos` `{data, localId, confirmar:false}` → 201 jogo `{id, data, local, origem:"sistema", situacao:"aberto"}`. 409 `jogo_na_data` `{jogoExistente:{id, data, local, situacao}}` (RN-13). 409 `confirmacao_necessaria` + `data_nao_e_quinta` (RN-14). 422 `data_vazia`, `local_vazio`, `local_inexistente`. |
| CT-API-15 Ver jogo | C-01 → C-10 | `GET /api/jogos/{id}` → 200 `{id, data, local, origem, situacao, presencas:[{jogador:{id,nome}, secao|null, numero|null, nomeComoEscrito|null, situacao, anotacao|null}], totais:{presentes, faltas, reservas}, versaoAtual:{id, texto, confirmadaEm}|null, versoesAnteriores:[{id, texto, confirmadaEm, substituidaEm}]}`. `nomeComoEscrito` é o texto do item na versão confirmada, sem alteração (com emoji e marcas); nulo na presença migrada (INV-14). 404. |
| CT-API-16 Editar jogo | C-01 → C-05 | `PUT /api/jogos/{id}` `{data, localId, confirmar}` → 200. 404. 409 `jogo_nao_aberto` (RN-15, RN-17), `jogo_na_data`, `confirmacao_necessaria`. 422 como CT-API-14. |
| CT-API-17 Excluir jogo | C-01 → C-05 | `DELETE /api/jogos/{id}` → 204. 404. 409 `jogo_nao_aberto`. |
| CT-API-18 Estruturar lista | C-01 → C-05 → C-09, C-04 | `POST /api/jogos/{id}/estruturacao` `{texto}` → 200 `{itens:[{indice, secao:"goleiro_fixo"|"linha"|"reserva", numero|null, nomeComoEscrito, anotacao|null, classificacao:"reconhecido"|"duvida"|"novo", jogador:{id,nome,tipo,ativo,posicaoPadrao}|null, candidatos:[{id,nome,tipo,ativo,posicaoPadrao}], situacao:"presente"|"reserva", cadastroSugerido:{nome, tipo:"avulso", posicaoPadrao, convidante:{id,nome}|null}}]}`. Não grava nada. 404. 409 `jogo_nao_aceita_lista` (jogo migrado). 422 `texto_vazio` (o LLM não é chamado). 422 `nenhum_nome`. 502 `llm_indisponivel`, `llm_resposta_invalida`. 504 `llm_tempo_esgotado`. |
| CT-API-19 Classificar nomes | C-01 → C-04 | `POST /api/casamentos` `{nomes:[texto]}` → 200 `[{nome, classificacao, jogador|null, candidatos}]`. Usado quando o organizador edita ou acrescenta item (UC-05 A4). Só leitura. 422 `lista_vazia`. |
| CT-API-20 Prévia da lista | C-01 → C-05, C-06, C-07 | `POST /api/jogos/{id}/lista/previa` `{texto, versaoAtualId|null, itens:[{indice, secao, numero|null, nomeComoEscrito, anotacao|null, situacao:"presente"|"falta"|"reserva", jogador:{id}|{novo:{nome, tipo, posicaoPadrao|null, convidanteId|null}}|null}]}` → 200 `{modo:"registro"|"substituicao", totais:{presentes, faltas, reservas}, jogadoresNovos:[...], apelidosNovos:[{texto, jogador, avisoOutroJogador|null}], cobrancasACriar:[{jogador, valorCentavos, vencimento}], entram:[jogador], saem:[jogador], mudamDeSituacao:[{jogador, de, para}], cobrancasADispensar:[{cobrancaId, jogador, valorCentavos, motivo}], pendenciasACriar:[{jogador, cobrancaId, pagoCentavos}]}`. `apelidosNovos` segue INV-42: um por item cujo `nomeComoEscrito`, pela chave de nome, difere do nome e de todos os apelidos do jogador escolhido, seja o jogador existente, novo com outro nome ou trocado em item reconhecido; igual ao nome ou a um apelido não gera apelido; igual a apelido de outro jogador gera, com aviso (INV-04). `pendenciasACriar` não traz cobrança que já tem pendência aberta (INV-37). Não grava. 422 `conferencia_invalida` com `itens`: `item_sem_jogador`, `jogador_repetido`, `secao_situacao_incoerente`. 422 `sem_valor_avulso` `{data}` (RN-25, E6). 409 `jogo_nao_aceita_lista`, `lista_alterada` (versão atual mudou). |
| CT-API-21 Confirmar ou substituir lista | C-01 → C-05, C-03, C-06, C-07 | `POST /api/jogos/{id}/lista` mesmo corpo de CT-API-20 → 201 `{jogo:{id, situacao:"conferido"}, cobrancasCriadas, cobrancasDispensadas, pendenciasCriadas, jogadoresCriados, apelidosCriados}`. Grava em cada presença o `nomeComoEscrito` do item sem alteração. Cria os apelidos de origem `lista` de INV-42, recalculados no servidor. Recolagem que afeta cobrança com pendência aberta não cria outra (INV-37, reforçado pelo índice único parcial em `pendencia`). Uma transação (RN-26, RNF-08). Mesmos 409 e 422 de CT-API-20. 500 `gravacao_falhou`. |
| CT-API-22 Configurações de valor | C-01 → C-06 | `GET /api/configuracoes-valor` → 200 `{mensalidade:[{id, vigenteDesde, valorCentavos, diaVencimento, vigente, emUso}], avulso:[{id, vigenteDesde, valorCentavos, vigente, emUso}]}`. `POST /api/configuracoes-valor` `{tipo, vigenteDesde, valorCentavos, diaVencimento|null}` → 201. `PUT /api/configuracoes-valor/{id}` mesmo corpo → 200. `DELETE /api/configuracoes-valor/{id}` → 204. Erros: 400 `requisicao_invalida` (`valorCentavos` não inteiro, como 2500.5; `diaVencimento` não inteiro; `vigenteDesde` fora do formato); 404; 409 `vigencia_repetida` (RN-33); 409 `configuracao_em_uso` (RN-34); 422 `valor_invalido` (zero ou negativo), `dia_invalido`, `dia_nao_se_aplica`, `data_vazia`, `tipo_invalido`. |
| CT-API-23 Prévia de mensalidades | C-01 → C-06 | `GET /api/mensalidades/previa?mes=aaaa-mm` → 200 `{mes, configuracao:{id, valorCentavos, diaVencimento}, vaoReceber:[{jogador, valorCentavos, vencimento}], totalCentavos, jaTem:[{jogador, cobrancaId, situacao}], alertas:[{codigo:"mensalista_goleiro", jogador}]}`. 400 `mes_invalido`. 422 `sem_mensalidade_vigente` `{data}`. 422 `sem_mensalistas`. |
| CT-API-24 Gerar mensalidades | C-01 → C-06 | `POST /api/mensalidades` `{mes}` → 201 `{mes, geradas}`. Recalcula na hora e cria só as que faltam (RN-37). Uma transação. 200 `{geradas:0}` se nada a gerar. 422 como CT-API-23. 500 `gravacao_falhou`. |
| CT-API-25 Cobranças em aberto | C-01 → C-10 | `GET /api/cobrancas/em-aberto?tipo=mensalidade|avulso&jogadorId=` → 200 `{grupos:[{jogador, cobrancas:[{id, tipo, referencia:{mes}|{jogo:{id, data, local}}, valorCentavos, pagoCentavos, saldoCentavos, vencimento, vencida}], totalSaldoCentavos}], totalGeralCentavos, vencidas}`. `vencida` usa o relógio da aplicação (RN-57). 400 `requisicao_invalida` (`tipo` fora de `mensalidade` e `avulso`; `jogadorId` não numérico). |
| CT-API-26 Resumo de cobranças (início) | C-01 → C-10 | `GET /api/cobrancas/em-aberto/resumo` → 200 `{totalCentavos, quantidade, vencidas}`. |
| CT-API-27 Cobranças do jogador | C-01 → C-10 | `GET /api/jogadores/{id}/cobrancas?situacao=aberta|paga|dispensada` → 200 `[{id, tipo, referencia, valorCentavos, pagoCentavos, saldoCentavos, vencimento, situacao, pagamentos:[{id, data, valorCentavos, forma, entrada:{id, data, pagador}|null, observacao}], dispensa:{motivo, data, origem}|null}]`. 400 `requisicao_invalida` (`situacao` fora da lista). 404. |
| CT-API-28 Pagar em dinheiro | C-01 → C-06 | `POST /api/cobrancas/{id}/pagamentos` `{data, valorCentavos, observacao|null}` → 201 `{pagamento, cobranca:{id, situacao, saldoCentavos}}`. Aceito com pendência aberta, que continua aberta (RN-73). 400 `requisicao_invalida`. 404. 409 `cobranca_nao_aberta` (RN-43). 422 `valor_invalido`, `valor_acima_do_saldo` `{saldoCentavos}`, `data_vazia`, `data_futura`. |
| CT-API-29 Excluir pagamento em dinheiro | C-01 → C-06 | `DELETE /api/cobrancas/{id}/pagamentos/{pagamentoId}` → 200 `{cobranca:{id, situacao, saldoCentavos}}`. Em cobrança dispensada é aceito e ela continua dispensada (INV-29). 404. 409 `pagamento_nao_e_dinheiro` (RN-44). |
| CT-API-30 Dispensar cobrança | C-01 → C-06 | `POST /api/cobrancas/{id}/dispensa` `{motivo}` → 200 `{cobranca:{id, situacao:"dispensada", dispensa:{motivo, data, origem:"tela"}}}`. Aceito com pendência aberta, que continua aberta (RN-73). 404. 409 `cobranca_nao_aberta` (paga ou já dispensada). 422 `motivo_vazio`. |
| CT-API-31 Pendências | C-01 → C-10 | `GET /api/pendencias?incluirResolvidas=false` → 200 `[{id, jogo:{id,data,local}, jogador, cobranca:{id, valorCentavos, pagoCentavos, situacao, dispensa:{motivo, data, origem}|null}, pagamentos:[{id, data, valorCentavos, forma}], motivo, criadaEm, situacao, resolucao|null, resolvidaEm|null}]`. `cobranca` e `pagamentos` mostram o estado atual (RN-73). `cobranca.dispensa` traz data e motivo para o aviso de D-03 quando a cobrança já foi dispensada (RN-74, P-35). `pagamentos[].id` é o `pagamentoId` usado em "mover". `GET /api/pendencias/contagem` → 200 `{abertas}`. 400 `requisicao_invalida` (`incluirResolvidas` diferente de `true` ou `false`). |
| CT-API-32 Resolver pendência | C-01 → C-07, C-06 | `POST /api/pendencias/{id}/resolucao` `{resolucao:"manter"|"dispensar"|"mover", motivo:string|null, destinos:[{pagamentoId|null, cobrancaId, valorCentavos}]}` → 200 `{pendencia:{id, situacao:"resolvida", resolucao, resolvidaEm}, origem:{id, situacao, saldoCentavos, dispensa:{motivo, data, origem}}, destinos:[{cobrancaId, situacao, saldoCentavos, pagamentoCriadoId}]}`. Uma transação (RN-61). Trava a pendência, a cobrança de origem e os destinos com `for update`, em ordem de id. Vale o estado atual da cobrança (RN-73). Regras por resolução, a seguir. Erros: 400 `requisicao_invalida` (resolução fora da lista, valor não inteiro). 404 (pendência). 409 `pendencia_resolvida`. 409 `cobranca_ja_dispensada` `{dispensa:{motivo, data, origem}}` (só em `dispensar`, UC-13 E4, RN-74): nada muda e a pendência continua aberta. 422 (lista a seguir), com `itens:[{ref:"destinos[i]", codigo, dados}]` quando o erro é de um destino. 500 `gravacao_falhou`. |
| CT-API-32, `manter` | | `motivo` e `destinos` são ignorados. Cobrança e pagamentos não mudam, em qualquer situação (CA-94, CA-121). |
| CT-API-32, `dispensar` | | `destinos` é ignorado. `motivo` obrigatório (422 `motivo_vazio`). Origem aberta ou paga passa a dispensada, com `motivo`, data de hoje e origem `pendencia`; os pagamentos continuam nela (CA-91). Origem já dispensada: 409 `cobranca_ja_dispensada`. |
| CT-API-32, `mover` (P-31) | | Cada destino diz de qual pagamento da origem sai a parte (`pagamentoId`). A SPA sempre envia; o servidor aceita `pagamentoId` nulo só quando a origem tem exatamente um pagamento. Cada parte vira um pagamento novo no destino, com a data, a forma, a entrada do extrato e a observação do pagamento de origem, e `movido_de_pagamento_id` apontando para ele. O pagamento de origem fica com o valor menos a soma das suas partes; se chegar a zero, é removido. A soma por entrada do extrato não muda (INV-35, INV-38). Uma linha em `pendencia_movimento` por parte. Origem aberta ou paga: passa a dispensada com `motivo` (obrigatório), origem `pendencia`. Origem já dispensada (RN-74, P-35): `motivo` é ignorado, nulo ou preenchido, e a dispensa original (motivo, data, origem) não muda. 422: `sem_destino` (lista vazia); `parte_invalida` (valor zero ou negativo); `pagamento_origem_obrigatorio` (`pagamentoId` nulo com mais de um pagamento na origem); `pagamento_de_outra_cobranca` (`pagamentoId` que não é pagamento atual da origem); `origem_sem_pagamento`; `destino_repetido` (mesmo par pagamento e destino duas vezes); `destino_inexistente`; `destino_igual_origem`; `destino_nao_aberto` (pago ou dispensado); `parte_acima_do_saldo` `{cobrancaId, saldoCentavos}` (soma das partes no mesmo destino passa do saldo dele); `soma_acima_do_pago` `{pagamentoId, valorCentavos}` (soma das partes de um pagamento passa do valor dele); `motivo_vazio` (origem não dispensada). Em qualquer erro nada muda. |
| CT-API-33 Listar extratos | C-01 → C-08 | `GET /api/extratos?comPendentes=` → 200 `[{id, nomeArquivo, enviadoEm, periodo:{de, ate}|null, situacao:"lendo"|"leitura_falhou"|"nao_conferido"|"com_pendentes"|"conciliado", contagens:{novas, conciliadas, ignoradas, pendentes}}]`. Situação calculada (ADR-05). 400 `requisicao_invalida` (`comPendentes` diferente de `true` ou `false`). |
| CT-API-34 Enviar extrato | C-01 → C-08 | `POST /api/extratos` `multipart/form-data` campo `arquivo` → 202 `{id, situacao:"lendo"}`. Guarda o arquivo antes da leitura (RN-45) e dispara a leitura. 415 `tipo_nao_aceito` (nada guardado). 413 `arquivo_grande` (acima de 10 MB). 422 `arquivo_vazio`. |
| CT-API-35 Abrir arquivo do extrato | C-01 → C-08 | `GET /api/extratos/{id}/arquivo` → 200 binário, `Content-Type` original, `Content-Disposition: inline`. 404. |
| CT-API-36 Ler de novo | C-01 → C-08 | `POST /api/extratos/{id}/leitura` → 202 `{situacao:"lendo"}`. 404. 409 `leitura_em_andamento`. 409 `leitura_concluida` (já há leitura guardada; abrir a conferência). |
| CT-API-37 Conferência do extrato | C-01 → C-08, C-04 | `GET /api/extratos/{id}/conferencia?somentePendentes=false` → 202 `{situacao:"lendo", iniciadaEm}` enquanto lê. 200 `{situacao:"leitura_falhou", erro:"llm_indisponivel"|"llm_tempo_esgotado"|"llm_resposta_invalida"}`. 200 `{situacao:"pronta", periodo, novas:[{chave, lida:{data, pagador|null, valorCentavos, descricao}, possivelRepeticao:bool, sugestao:{jogador|null, candidatos:[...], partes:[{cobranca:{id, jogador, tipo, referencia, saldoCentavos}, valorCentavos}]}}], jaImportadas:[{lida, situacaoGravada}], pendentes:[{entradaId, lida, corrigida|null, sugestao}], finalizadas:[{entradaId, lida, situacao}], semCredito:bool}`. 404. |
| CT-API-38 Prévia da conciliação | C-01 → C-08, C-06 | `POST /api/extratos/{id}/conciliacao/previa` `{entradas:[{chave|null, entradaId|null, decisao:"conciliar"|"ignorar"|"pendente", corrigida:{data, pagador, valorCentavos}|null, jogadorPagadorId|null, partes:[{cobrancaId, valorCentavos}], motivoIgnorada|null}]}` → 200 `{conciliadas, ignoradas, pendentes, pagamentos:[{cobranca, valorCentavos, data}], cobrancasQueFicamPagas, cobrancasComSaldo, apelidosNovos:[{texto, jogador}], naoDistribuidos:[{chave, valorCentavos}]}`. Não grava. 422 `conciliacao_invalida` com `itens`: `soma_acima_da_entrada`, `parte_acima_do_saldo`, `parte_invalida`, `cobranca_nao_aberta`, `sem_jogador_pagador`, `sem_partes`, `chave_desconhecida` (chave que nunca existiu na leitura guardada). 409 `leitura_ausente`. 409 `conciliacao_alterada` com `itens:[{ref, codigo:"entrada_ja_gravada"}]` (chave que deixou de ser nova ou `entradaId` que deixou de ser pendente). |
| CT-API-39 Confirmar conciliação | C-01 → C-08, C-06, C-03 | `POST /api/extratos/{id}/conciliacao` mesmo corpo de CT-API-38 → 201 `{pagamentosRegistrados, entradasConciliadas, entradasIgnoradas, entradasPendentes, apelidosCriados}`. O dado lido vem da leitura guardada, nunca do cliente (INV-34). Começa com `select ... for update` do extrato, revalida a contagem de ocorrências (RN-48) e trava as cobranças (`for update`). Uma transação (RN-55). Aceita cobrança com pendência aberta (RN-73). Confirmação repetida ou concorrente do mesmo extrato (P-28): a segunda espera a trava, vê as entradas já gravadas e responde 409 `conciliacao_alterada`, sem gravar nada. Violação de `unique(identidade_chave, ocorrencia)` por outro extrato com as mesmas entradas também vira 409 `conciliacao_alterada`, nunca 500. Mesmos 409 e 422 de CT-API-38. 500 `gravacao_falhou`. |
| CT-API-40 Presenças do jogador | C-01 → C-10 | `GET /api/jogadores/{id}/presencas?de=&ate=` → 200 `{jogador, jogos:[{jogoId, data, local, origem, situacao}], totais:{presencas, faltas, reservas}}`. 404. 400 `filtro_invalido`. |
| CT-LLM-01 Estruturar lista (porta) | C-05 → C-09 | `ServicoLlm.estruturarLista(String texto): ListaEstruturada`. Saída: `itens:[{secao:"goleiro_fixo"|"linha"|"reserva", numeroComoEscrito:string|null, nomeComoEscrito:string, anotacao:string|null}]`. Exceções: `LlmIndisponivel`, `LlmTempoEsgotado`, `LlmRespostaInvalida`. Conversão de `numeroComoEscrito` (RN-19, P-28): tira espaços; se sobram só dígitos e o valor fica entre 1 e 999, vira inteiro sem zero à esquerda ("01" → 1, "007" → 7); "0", "00", vazio, não numérico, acima de 999 ou nulo → nulo. A conversão nunca torna a resposta inválida. `nomeComoEscrito` passa sem mudança. Limite: 60 s (meta de 30 s, RNF-11). |
| CT-LLM-02 Ler extrato (porta) | C-08 → C-09 | `ServicoLlm.lerExtrato(byte[] conteudo, String tipoMime): ExtratoLido`. Saída: `periodo:{de, ate}|null, lancamentos:[{data:"aaaa-mm-dd", natureza:"credito"|"debito"|"indefinida", pagador:string|null, valor:"1234.56", descricao:string}]`. O sistema descarta débito e indefinida (RN-46), converte `valor` em centavos e recusa mais de duas casas, valor zero ou negativo (então a leitura toda vira `LlmRespostaInvalida`). Limite: 180 s (meta de 2 min, RNF-12). |
| CT-LLM-03 Chamada ao provedor | C-09 → Anthropic | `POST {pdq.llm.url-base}/v1/messages`, cabeçalhos `x-api-key` e `anthropic-version` (definidos pelo SDK). Corpo: `model`, `max_tokens`, `system` (prompt versionado), `messages:[{role:"user", content:[texto da lista] ou [document base64 PDF] ou [image base64]]}`, `output_config:{format:{type:"json_schema", schema}}`. Nada mais vai no corpo (RNF-04). 200 com JSON no bloco de texto → validado contra o esquema. `stop_reason` `max_tokens` ou `refusal`, JSON inválido ou fora do esquema → `LlmRespostaInvalida`. 429, 500, 529 e falha de conexão → uma nova tentativa, depois `LlmIndisponivel`. 400, 401, 403, 404 → `LlmIndisponivel` com registro de erro de configuração no log. O limite (CT-LLM-01, CT-LLM-02) vale para a operação inteira, com a nova tentativa incluída; tempo acima do limite → `LlmTempoEsgotado`, sem nova tentativa. |
| CT-CLI-01 Usuário | terminal → C-12 | `bin/pdq usuario criar --login <login>` (senha pedida duas vezes, sem eco); `bin/pdq usuario senha --login <login>`; `bin/pdq usuario desativar --login <login>`; `bin/pdq usuario ativar --login <login>`. Senha de 15 a 128 caracteres, contados em pontos de código Unicode (P-28; mínimo de NIST SP 800-63B para senha como fator único). Saída 0 sucesso; 2 dado inválido (login existente, senha com menos de 15 ou mais de 128 caracteres, senhas diferentes); 3 usuário inexistente; 1 erro inesperado. |
| CT-CLI-02 Preparar migração | terminal → C-13 | `bin/pdq migracao preparar --exportacao <arquivo.csv> [--saida <pasta>]`. Saída 0: grava `revisao-historico-<aaaammdd-hhmmss>.csv` e imprime S-01. 2: problemas na exportação (E2 a E4), lista cada um. 3: banco não vazio (E1). 4: arquivo não encontrado ou ilegível. Nada é gravado no banco. |
| CT-CLI-03 Carregar migração | terminal → C-13 | `bin/pdq migracao carregar --exportacao <arquivo.csv> --revisao <revisao.csv> [--saida <pasta>]`. Saída 0: carga feita, imprime S-03 e roda CT-CLI-04. 2: revisão inválida (E5), lista linha e motivo. 3: banco não vazio. 4: arquivo ilegível. 5: erro na gravação, nada gravado. Uma transação (RN-69). |
| CT-CLI-04 Conferir migração | terminal → C-13 | `bin/pdq migracao conferir --exportacao <arquivo.csv> [--saida <pasta>]`. Saída 0: CONFERE. 1: DIVERGE. 4: arquivo não encontrado ou ilegível, sem relatório. Grava `conferencia-historico-<aaaammdd-hhmmss>.txt` e imprime o caminho. Só leitura (RN-72). |
| CT-CLI-05 Cópia de segurança | terminal ou timer → C-14 | `bin/pdq-backup` → 0 e caminho do arquivo `.dump`; 1 falha. `bin/pdq-backup verificar [arquivo.dump]` → restaura num Postgres descartável e compara contagens de jogador, jogo, presenca, cobranca, pagamento (e as demais tabelas). 0 CONFERE; 1 DIVERGE ou falha. |

Catálogo de telas e rotas (P-20, RNF-02): o arquivo `contratos/catalogo-rotas.json` lista cada rota da SPA e cada operação da API acima, com método e um exemplo de corpo. É a fonte única para CT-A004, CT-A005 e para o teste de integração que compara o catálogo com as rotas registradas no servidor: rota registrada fora do catálogo faz o teste falhar.

| Tela | Rota da SPA |
|---|---|
| T-01 Entrada | `/entrar?retorno=` |
| T-02 Início | `/` |
| T-03 Jogadores | `/jogadores` |
| T-04 Jogador | `/jogadores/novo`, `/jogadores/:id` |
| T-05 Locais | `/configuracoes/locais` |
| T-06 Jogos (D-04 é diálogo, sem rota) | `/jogos` |
| T-08 Jogo | `/jogos/:id` |
| T-09 Lista do jogo | `/jogos/:id/lista` |
| T-10 Resumo da lista | `/jogos/:id/lista/resumo` |
| T-11 Valores | `/configuracoes/valores` |
| T-12 Gerar mensalidades | `/mensalidades` |
| T-13 Cobranças em aberto (D-01, D-02 diálogos) | `/cobrancas` |
| T-15 Cobranças do jogador | `/jogadores/:id/cobrancas` |
| T-16 Extratos | `/extratos` |
| T-17 Conciliação | `/extratos/:id/conciliacao`, `/extratos/:id/conciliacao?pendentes=1` |
| T-18 Resumo da conciliação | `/extratos/:id/conciliacao/resumo` |
| T-19 Pendências (D-03 diálogo) | `/pendencias` |
| T-20 Presenças | `/presencas`, `/jogadores/:id/presencas` |

As rotas da SPA entregam só o arquivo base da interface, sem dado nenhum. Todo dado vem da API, que exige sessão. Sem sessão, a SPA leva a T-01.

## Modelo de dados
PostgreSQL 18, esquema `public`, criado só por Flyway. Chaves `bigint generated always as identity`. Textos `text`. Datas `date`. Momentos `timestamptz`. Dinheiro `bigint` em centavos. Toda coluna `*_chave` guarda a chave de nome (ADR-06), calculada no domínio Java e gravada junto. Enumerações como `text` com `check`.

| Tabela | Entidade de 04 (agregado) | Colunas | Chaves, restrições e índices |
|---|---|---|---|
| `usuario` | Usuário | id, login, hash_senha, ativo, criado_em | `unique(login)`. Hash Argon2id no formato PHC (RNF-01). Tamanho da senha conferido pela linha de comando (CT-CLI-01). |
| `jogador` | Jogador | id, nome, nome_chave, tipo (`mensalista`,`avulso`), posicao_padrao (`goleiro`,`linha`, nulo), convidante_id, ativo, criado_em | `check (length(trim(nome)) > 0)`, `check (convidante_id <> id)`, FK `convidante_id → jogador`. Índice `nome_chave`. |
| `jogador_apelido` | Apelido (em Jogador) | id, jogador_id, texto, texto_chave, origem (`lista`,`extrato`,`migracao`,`cadastro`), criado_em | FK com `on delete cascade`. `unique(jogador_id, texto_chave)` (INV-04). Índice `texto_chave`. Apelido de lista criado na confirmação conforme INV-42. |
| `local` | Local | id, nome, nome_chave | `unique(nome_chave)` (INV-07). |
| `jogo` | Jogo | id, data, local_id, origem (`sistema`,`migracao`), situacao (`aberto`,`conferido`), criado_em | `unique(data)` (INV-09). FK `local_id → local` sem cascata (INV-08). `check (origem = 'sistema' or situacao = 'conferido')` (INV-11). |
| `versao_lista` | Versão da lista (em Jogo) | id, jogo_id, texto, confirmada_em, substituida_em | FK. Índice único parcial `(jogo_id) where substituida_em is null` (INV-16). Nunca apagada. |
| `presenca` | Presença (em Jogo) | id, jogo_id, jogador_id, secao (`goleiro_fixo`,`linha`,`reserva`, nulo), numero, nome_como_escrito, situacao (`presente`,`falta`,`reserva`), anotacao | `unique(jogo_id, jogador_id)` (INV-12). `check ((secao = 'reserva') = (situacao = 'reserva'))` quando `secao` não é nula (INV-13). `check (numero is null or numero > 0)`. `check (secao is not null or (numero is null and nome_como_escrito is null and anotacao is null and situacao in ('presente','falta')))` (INV-14, presença migrada). `nome_como_escrito` guarda o texto do item sem alteração, com emoji e marcas (04, Premissas). Seção nula só em jogo migrado: garantida pelo agregado e por teste (INV-14). Índice `jogador_id`. |
| `configuracao_valor` | Configuração de valor | id, tipo (`mensalidade`,`avulso`), valor_centavos, dia_vencimento, vigente_desde, criado_em | `unique(tipo, vigente_desde)` (INV-23). `check (valor_centavos > 0)`. `check ((tipo = 'mensalidade') = (dia_vencimento is not null))`. `check (dia_vencimento between 1 and 31)` (INV-22). |
| `cobranca` | Cobrança | id, jogador_id, tipo (`mensalidade`,`avulso`), mes_referencia (primeiro dia do mês), jogo_id, valor_centavos, vencimento, configuracao_id, situacao (`aberta`,`paga`,`dispensada`), gerada_em, dispensa_motivo, dispensada_em, dispensa_origem (`tela`,`recolagem`,`pendencia`) | `check` de coerência tipo × mes_referencia × jogo_id. `check (valor_centavos > 0)`. `check ((situacao = 'dispensada') = (dispensa_motivo is not null and dispensada_em is not null and dispensa_origem is not null))`. Único parcial `(jogador_id, mes_referencia) where tipo = 'mensalidade'` (INV-20). Único parcial `(jogador_id, jogo_id) where tipo = 'avulso' and situacao <> 'dispensada'` (INV-19). Índice parcial `(jogador_id, vencimento) where situacao = 'aberta'` (RNF-13). FK `configuracao_id` sem cascata (INV-24). Dispensa nunca é reescrita (INV-30, RN-74). |
| `pagamento` | Pagamento (em Cobrança) | id, cobranca_id, data, valor_centavos, forma (`dinheiro`,`extrato`), extrato_entrada_id, observacao, movido_de_pagamento_id, criado_em | `check (valor_centavos > 0)`. `check ((forma = 'extrato') = (extrato_entrada_id is not null))` (INV-28). `movido_de_pagamento_id` sem FK: guarda o id histórico, porque o pagamento de origem pode ter sido removido ao mover tudo. Índices `cobranca_id`, `extrato_entrada_id`. Soma até o valor da cobrança: garantida na operação com `select ... for update` da cobrança (INV-26). |
| `pendencia` | Pendência | id, jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao (`aberta`,`resolvida`), resolucao (`manter`,`dispensar`,`mover`), resolucao_motivo, resolvida_em | Único parcial `(cobranca_id) where situacao = 'aberta'` (INV-37: uma pendência aberta por cobrança). `check ((situacao = 'resolvida') = (resolucao is not null and resolvida_em is not null))`. `check (resolucao is distinct from 'dispensar' or resolucao_motivo is not null)`. `resolucao_motivo` fica nulo em "mover" com origem já dispensada (RN-74). Nenhuma FK ou gatilho liga a pendência ao estado da cobrança: ela não bloqueia (RN-73). |
| `pendencia_movimento` | detalhes da resolução "mover" | id, pendencia_id, pagamento_origem_id, valor_origem_antes_centavos, pagamento_destino_id, cobranca_destino_id, valor_centavos | FKs `pendencia_id`, `pagamento_destino_id`, `cobranca_destino_id`. `pagamento_origem_id` sem FK (id histórico; a origem pode ser removida). `check (valor_centavos > 0)`. Uma linha por parte. Mover cria pagamento novo no destino com mesma data, forma, entrada e observação e reduz (ou remove) o pagamento de origem. A soma por entrada não muda (INV-35, INV-38). |
| `extrato_arquivo` | arquivo do Extrato | sha256 (PK), conteudo `bytea`, tipo_mime, tamanho_bytes, recebido_em | Um registro por conteúdo. Nunca apagado (RNF-15). |
| `extrato` | Extrato | id, arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate | FK `arquivo_sha256`. Situação não é coluna: é calculada (ADR-05). Linha travada (`for update`) no início da confirmação da conciliação. |
| `leitura_extrato` | técnica, fora do domínio (ADR-05) | id, arquivo_sha256, versao_leitura, situacao (`lendo`,`concluida`,`falhou`), resultado `jsonb`, erro_codigo, iniciada_em, concluida_em | Único parcial `(arquivo_sha256, versao_leitura) where situacao = 'concluida'`. Não cria entrada nem pagamento. |
| `extrato_entrada` | Entrada do extrato (em Extrato) | id, extrato_id, indice_leitura, lida_data, lida_pagador, lida_valor_centavos, lida_descricao, corrigida_data, corrigida_pagador, corrigida_valor_centavos, identidade_chave, ocorrencia, situacao (`pendente`,`conciliada`,`ignorada`), jogador_pagador_id, motivo_ignorada, gravada_em | `unique(identidade_chave, ocorrencia)` (INV-33, RNF-10); violação vira 409 `conciliacao_alterada`. Colunas `lida_*` nunca mudam (INV-34). `check (lida_valor_centavos > 0)`. Índice `(extrato_id, situacao)`. |
| `flyway_schema_history` | técnica | — | Gerida pelo Flyway. |

Notas:
- Sessão HTTP fica na memória do servidor (ADR-07). Não há tabela de sessão.
- Valores derivados (saldo, pago, não distribuído, vencida, totais) não têm coluna (INV-40).

## Integrações
- **Anthropic API (serviço de LLM).** Estrutura a lista (CT-LLM-01) e lê o extrato (CT-LLM-02). Modelo `claude-sonnet-5-5`, configurável por `PDQ_LLM_MODELO`. Falhas: sem rede, 429, 5xx ou 529 → uma nova tentativa e depois "indisponível". Tempo esgotado → "tempo esgotado". Resposta fora do esquema → "resposta inválida". Em todos os casos nada é gravado. O texto continua na tela e o arquivo continua guardado (RNF-07). Leitura de extrato que estava "lendo" quando o servidor parou vira "falhou" na subida seguinte. Ver ADR-04 e ADR-05.
- **Docker Engine e Compose (estação).** Rodam o Postgres de uso e o de teste. Se o Docker estiver parado, o servidor não sobe e mostra erro de conexão ao banco no log.
- **SDKMAN (estação).** Fornece o JDK 21 no usuário, sem trocar o JDK padrão. `bin/java21` acha o JDK pela versão de `.sdkmanrc`.
- **GitHub.** Só guarda o código. Nenhum dado de jogador, extrato, exportação ou cópia vai para o repositório (`.gitignore` e verificação de segredos no lint).

## Segurança
- **Autenticação:** login e senha (UC-01). Senha só como hash Argon2id (`Argon2PasswordEncoder` do Spring Security, parâmetros padrão da versão 5.8 em diante) (RNF-01). Mesma resposta para usuário inexistente, senha errada e inativo (RN-02). Usuário criado e senha trocada só pela linha de comando (RN-03), com senha de 15 a 128 caracteres.
- **Sessão:** cookie `PDQSESSAO` `HttpOnly`, `SameSite=Strict`, caminho `/`. Expira após 8 h sem requisição, medida pelo relógio da aplicação (P-14, ADR-07). Logout invalida a sessão e a SPA limpa cache e rascunhos.
- **Autorização:** usuário único. Toda rota `/api/**` exige sessão, salvo as de entrada (RNF-02). Teste de integração percorre todas as rotas registradas.
- **CSRF:** token em cookie `XSRF-TOKEN` e cabeçalho `X-XSRF-TOKEN` em toda operação que muda estado.
- **Acesso só local (RNF-03):** servidor escuta em `127.0.0.1:8080`. Postgres publica só em `127.0.0.1:5433`. Filtro recusa cabeçalho `Host` diferente de `localhost:8080` e `127.0.0.1:8080` (421), contra DNS rebinding.
- **Cache:** respostas `/api` com `Cache-Control: no-store` (CA-05).
- **Dados sensíveis:** nomes, valores e extratos ficam só no Postgres da estação e nas cópias em `~/.local/share/pdq/` (permissão 0700). Log sem nome de jogador, texto de lista, conteúdo de extrato nem corpo de chamada ao LLM; só ids, tempos, contagens e códigos de erro.
- **Segredos (RNF-05):** chave do LLM (`PDQ_LLM_CHAVE`) e senha do banco (`PDQ_BANCO_SENHA`) em `~/.config/pdq/pdq.env` (permissão 0600), fora do repositório. `.gitignore` cobre `*.env`, `dados/`, `*.dump`, `*.csv` fora de `src/test/resources` e `e2e/dados`. `secretlint` roda no lint.
- **Arquivo enviado:** tipo conferido pelos bytes iniciais, não pela extensão (PDF, PNG, JPEG, WEBP). Tamanho máximo 10 MB.
- **Envio ao LLM (RNF-04):** só o texto colado ou o conteúdo do arquivo, com prompt fixo. Nunca cadastro, senha, ids ou dados de outras telas. Teste de integração confere o corpo capturado.

## Requisitos não funcionais
| RNF | Decisão | ADR |
|---|---|---|
| RNF-01 | Argon2id via Spring Security. Teste de integração lê a tabela `usuario` e confere formato `$argon2id$`, login certo e errado. | ADR-07 |
| RNF-02 | Spring Security nega toda rota `/api/**` sem sessão (401). Catálogo `contratos/catalogo-rotas.json` + teste que compara com as rotas registradas e chama cada uma sem sessão. | ADR-07, ADR-10 |
| RNF-03 | `server.address=127.0.0.1`, Postgres em `127.0.0.1:5433`, filtro de `Host`. CT-A142 tenta a partir de um contêiner na rede Docker. | ADR-07, ADR-08 |
| RNF-04 | Porta `ServicoLlm` recebe só texto ou bytes do arquivo. Casamento de nomes local, sem LLM. Anthropic API sem uso para treino por padrão e retenção de até 30 dias. Teste com WireMock confere o corpo. | ADR-04, ADR-06 |
| RNF-05 | Segredos em `~/.config/pdq/pdq.env` lido por variável de ambiente. `secretlint` no lint. | ADR-08 |
| RNF-06 | `pg_dump -Fc` diário por `systemd --user` timer (`Persistent=true`, roda ao ligar se perdeu o horário), retenção de 30 arquivos, `bin/pdq-backup verificar` restaura em banco descartável e compara contagens. Teste de integração faz cópia e restauração. | ADR-08 |
| RNF-07 | Estruturação não grava nada; texto fica no cliente (e no rascunho). Arquivo do extrato guardado antes da leitura. Falha da leitura registrada em `leitura_extrato` com "Ler de novo". | ADR-04, ADR-05 |
| RNF-08 | Cada operação que cruza agregados é um método de serviço `@Transactional`, uma transação do Postgres. Falha → rollback e 500 `gravacao_falhou`. Conflito previsto (confirmação concorrente, unicidade) → 409 com código próprio, nunca 500. Teste força falha por gatilho no banco de teste. | ADR-03, ADR-10 |
| RNF-09 | Centavos inteiros (`long` no domínio, `bigint` no banco, inteiro no JSON). Número com casas decimais em campo `...Centavos` → 400 `requisicao_invalida`. Conversão de texto "25,00" para centavos só na SPA e no adaptador do LLM, com recusa de mais de duas casas. | ADR-03 |
| RNF-10 | `identidade_chave` normalizada + `ocorrencia`, `unique(identidade_chave, ocorrencia)`. Mesmo arquivo reaproveita a leitura guardada. Confirmação repetida → 409 `conciliacao_alterada`. | ADR-05, ADR-06 |
| RNF-11 | Sonnet 5.5 com `effort` baixo, limite de 60 s, tela mostra tempo decorrido. Medição manual (CT-A145). Se ficar fora da meta, trocar o modelo por configuração (`claude-haiku-5-5`). | ADR-04 |
| RNF-12 | Leitura assíncrona com limite de 180 s e guarda do resultado. Medição manual (CT-A145). | ADR-05 |
| RNF-13 | Consulta única com agregação em SQL e índice parcial de cobranças abertas. Volume estimado: menos de 5 mil cobranças em um ano. CT-A144 mede. | ADR-03 |
| RNF-14 | Prompt e esquema sem layout de banco. A natureza crédito/débito vem do modelo e o filtro é do sistema. Lacuna: falta amostra de outro banco (CT-A146). | ADR-04 |
| RNF-15 | `versao_lista` nunca apagada. `extrato_arquivo` em `bytea` ligado a `extrato` e às entradas. | ADR-03 |
| RNF-16 | Migração abre a exportação só para leitura, calcula SHA-256 antes e depois e imprime os dois. Carga em transação única, só em banco vazio. | ADR-09 |

## Implantação
- **Onde roda:** estação Linux do organizador. Informado pelo orquestrador: JDK 17 (via SDKMAN) e Node 24 instalados. A fatia base instala o Java 21 Temurin pelo SDKMAN, no usuário, sem trocá-lo como padrão (`sdk install java <identificador 21-tem>`, identificador conferido com `sdk list java` e gravado em `.sdkmanrc`). Premissa não verificada: Docker Engine com Compose v2.
- **Java 21 nos comandos:** `bin/java21 <comando>` define `JAVA_HOME` e `PATH` e executa o comando. Ordem de busca: `PDQ_JAVA_HOME`; depois `${SDKMAN_DIR:-~/.sdkman}/candidates/java/<versão de .sdkmanrc>`. Confere que `java -version` é 21; senão sai com 1 e a mensagem "Java 21 não encontrado. Rode: sdk env install". `bin/pdq`, `bin/pdq-backup` e as unidades `systemd` usam a mesma busca.
- **Node 24:** `.nvmrc` com `24`, `engines.node` `^24` e `engine-strict=true` em `.npmrc`. Node de outra linha faz o `npm ci` falhar no começo do gate.
- **Banco de uso:** `infra/compose.yml`, serviço `banco`, imagem `postgres:18`, volume nomeado `pdq-dados`, porta `127.0.0.1:5433:5432`, `restart: unless-stopped`, senha vinda de `~/.config/pdq/pdq.env`.
- **Aplicação:** `bin/pdq servidor` roda `java -jar backend/target/pdq.jar` com perfil `uso`, pelo JDK 21. `infra/systemd/pdq.service` (unidade `--user`) sobe a aplicação no login. Endereço: `http://localhost:8080`.
- **Primeira subida:** Flyway cria o esquema. `bin/pdq usuario criar --login <login>` cria o usuário. Depois, a migração (UC-15).
- **Cópia:** `infra/systemd/pdq-backup.service` + `pdq-backup.timer` (diário, 21h, `Persistent=true`). Arquivos em `~/.local/share/pdq/backups/`.
- **Saídas da migração:** `~/.local/share/pdq/migracao/` por padrão (contêm nomes; fora do Git).
- **Ambientes:**
  - `uso`: estação, banco `pdq` na porta 5433, LLM real.
  - `desenvolvimento`: `bin/java21 ./mvnw spring-boot:run` + `npm run dev -w frontend` (Vite com proxy para 8080), banco de desenvolvimento no mesmo Compose com outro nome (`pdq_dev`), LLM falso ou real por configuração.
  - `integracao`: Testcontainers (Postgres 18 descartável) + WireMock, dentro do Maven. Perfil `integracao` com limites do LLM de 2 s (lista) e 3 s (extrato).
  - `aceitacao`: `e2e/ambiente/compose.yml` (Postgres 18 em `127.0.0.1:55432`, `tmpfs`), LLM falso em `127.0.0.1:18081` (controle em 18082), aplicação de aceitação (`suporte-aceitacao/target/pdq-aceitacao.jar`) em `127.0.0.1:18080`, com limites do LLM de 5 s (lista) e 10 s (extrato).
- **Configuração** (propriedades Spring, por variável de ambiente): `PDQ_BANCO_URL`, `PDQ_BANCO_USUARIO`, `PDQ_BANCO_SENHA`, `PDQ_LLM_CHAVE`, `PDQ_LLM_MODELO`, `PDQ_LLM_URL_BASE`, `PDQ_LLM_LIMITE_LISTA` (padrão 60 s), `PDQ_LLM_LIMITE_EXTRATO` (padrão 180 s), `PDQ_SESSAO_INATIVIDADE` (padrão 8 h), `PDQ_FUSO` (padrão `America/Sao_Paulo`), `PDQ_DADOS` (padrão `~/.local/share/pdq`). Fora do Spring: `PDQ_JAVA_HOME` (opcional, usado por `bin/java21`).

## Estrutura do repositório
```
pdq/
├── README.md
├── pom.xml                         # agregador Maven: backend, suporte-aceitacao; release 21; enforcer Java [21,22)
├── mvnw, .mvn/                     # wrapper Maven
├── .sdkmanrc                       # java=<identificador 21-tem>
├── .nvmrc                          # 24
├── .npmrc                          # engine-strict=true
├── package.json                    # npm workspaces: frontend, e2e; engines.node ^24; scripts lint, tipos
├── package-lock.json
├── eslint.config.js, .prettierrc, .secretlintrc.json
├── .gitignore
├── bin/
│   ├── java21                      # acha o JDK 21 (PDQ_JAVA_HOME ou SDKMAN) e executa o comando
│   ├── pdq                         # servidor | usuario ... | migracao ...
│   └── pdq-backup                  # cópia e verificação (RNF-06)
├── contratos/
│   └── catalogo-rotas.json         # telas e operações (RNF-02)
├── infra/
│   ├── compose.yml                 # Postgres de uso e de desenvolvimento
│   └── systemd/                    # pdq.service, pdq-backup.service, pdq-backup.timer
├── backend/
│   ├── pom.xml                     # jar comum + jar executável pdq.jar (classificador exec)
│   └── src/
│       ├── main/java/br/pdq/
│       │   ├── PdqAplicacao.java
│       │   ├── comum/              # Dinheiro, MesReferencia, ChaveDeNome, Relogio, erros (ProblemDetail)
│       │   ├── acesso/             # dominio, aplicacao, adaptador/web, adaptador/persistencia, config
│       │   ├── cadastro/           # jogador, local
│       │   ├── casamento/
│       │   ├── jogos/
│       │   ├── financeiro/
│       │   ├── pendencias/
│       │   ├── extratos/
│       │   ├── llm/                # ServicoLlm, adaptador anthropic
│       │   ├── consultas/
│       │   ├── migracao/           # CLI UC-15, UC-16
│       │   └── cli/                # despacho de subcomandos, usuario
│       ├── main/resources/
│       │   ├── application.yml, application-uso.yml, application-desenvolvimento.yml
│       │   ├── db/migration/       # V001__esquema_inicial.sql ...
│       │   ├── llm/                # lista-v1.md, lista-v1.schema.json, extrato-v1.md, extrato-v1.schema.json
│       │   └── static/             # copiado de frontend/dist no build
│       └── test/
│           ├── java/br/pdq/        # *Test.java (unidade), integracao/**/*IT.java (integração)
│           └── resources/          # application-integracao.yml, respostas do provedor (WireMock), exportações e extratos sintéticos
├── suporte-aceitacao/
│   ├── pom.xml                     # depende de backend; gera pdq-aceitacao.jar (só teste)
│   └── src/main/java/br/pdq/suporteaceitacao/   # relógio ajustável, /__teste/*
├── frontend/
│   ├── package.json, tsconfig.json, vite.config.ts, index.html
│   └── src/
│       ├── app/                    # rotas, layout, menu, guarda de sessão, rascunhos
│       ├── api/                    # cliente HTTP, tipos dos contratos, erros
│       ├── telas/                  # uma pasta por tela: t01-entrada/, t02-inicio/, ... t20-presencas/
│       ├── componentes/            # componentes compartilhados (06-ui)
│       └── util/                   # dinheiro, datas, textos
└── e2e/
    ├── package.json, tsconfig.json, playwright.config.ts
    ├── ambiente/                   # compose.yml (Postgres de teste), subir.ts (banco, LLM falso, aplicação com $JAVA_HOME/bin/java)
    ├── llm-falso/                  # servidor falso do provedor (C-16)
    ├── apoio/                      # banco (limpar, contar, gatilhos de falha), relógio, sessão, massa base, cli
    ├── dados/                      # listas sintéticas, extratos sintéticos (PDF, PNG, ZIP), exportações sintéticas
    └── testes/                     # *.spec.ts por UC: uc01-entrar.spec.ts ... uc16-conferir-migracao.spec.ts, rnf.spec.ts
```

## Padrões de código
- **Idioma:** nomes de domínio, classes, métodos, rotas, colunas e mensagens em português, sem acento em identificadores (`Cobranca`, `jogador_apelido`). Termos técnicos do framework ficam como são.
- **Versão da linguagem:** Java 21. Nada de recurso de versão posterior (o `release=21` do compilador barra). TypeScript compilado para o alvo do Vite 8; Node 24 só no build e nos testes.
- **Camadas:** `dominio` não importa Spring, JDBC nem Jackson. Regra conferida por teste ArchUnit. Controlador não tem regra: chama um serviço de `aplicacao`. Serviço de `aplicacao` abre a transação (`@Transactional`) e chama repositórios e agregados.
- **Uma operação de caso de uso = um método de serviço = uma transação.** As operações que cruzam agregados (lista de 04) ficam num serviço só, sem chamadas HTTP no meio.
- **Agregados:** carregados e gravados inteiros pelo seu repositório. Invariantes (INV-xx) no construtor ou no método do agregado, com exceção de domínio nomeada pelo código de erro (`JogadorRepetidoNoJogo` → `jogador_repetido`). Unicidades reforçadas no banco; violação de restrição vira o mesmo código (409 ou 422), nunca 500.
- **Travas:** operação que lê e depois grava cobranças ou extrato trava as linhas com `for update`, em ordem crescente de id, para evitar impasse.
- **Dinheiro:** só `Dinheiro` (centavos `long`). Proibido `double`, `float` e `BigDecimal` para valores no domínio. No TypeScript, `number` inteiro de centavos, com funções de `util/dinheiro.ts` para formatar e converter. Desserialização de `...Centavos` recusa número com casas decimais (400).
- **Tempo:** nunca `LocalDate.now()` nem `new Date()` para regra. Servidor usa o bean `Clock` (fuso `PDQ_FUSO`). A SPA usa `hoje` vindo de `GET /api/sessao`.
- **Nomes:** toda comparação de nome, apelido, local ou pagador usa `ChaveDeNome` (ADR-06). Proibido comparar `String` de nome direto. O nome como escrito é gravado sem alteração; a chave só serve para comparar.
- **SQL:** em arquivos de texto ao lado do repositório ou em blocos de texto Java, com parâmetros nomeados. Sem SQL montado por concatenação.
- **Erros HTTP:** `ProblemDetail` com `codigo` da tabela de contratos. Novo código entra na tabela antes de ser usado.
- **LLM:** só pela porta `ServicoLlm`. Prompt e esquema versionados (`lista-v1`, `extrato-v1`); mudança de prompt muda a versão e invalida a guarda de leitura.
- **Log:** SLF4J. Nunca nome de jogador, texto de lista, conteúdo de extrato, corpo de chamada ao LLM, senha ou chave.
- **Formatação:** Java com Spotless (palantir-java-format). TypeScript com Prettier e ESLint (regras recomendadas + `typescript-eslint` estrito). Sem `any`.
- **SPA:** uma pasta por tela com o id da UX (`t09-lista-do-jogo/`). Dados do servidor só por TanStack Query. Textos da tela copiados de `05-ux.md`, seção Textos. Rascunho de conferência em `sessionStorage` pela função de `app/rascunhos.ts`, limpo ao confirmar, descartar e sair. Em D-03, a SPA sempre envia `pagamentoId` em cada destino.
- **Testes:** unidade `*Test.java` ao lado do pacote testado. Integração `*IT.java` em `br.pdq.integracao.<modulo>`. Aceitação `e2e/testes/ucNN-*.spec.ts`, um `test` por CT, com o id no título (`CT-A028 ...`). Etiquetas `@provedor-real` e `@historico-real` só para as execuções separadas.
- **Commits:** conforme `regras.md` (Conventional Commits, pt-BR, `#0`, `--no-verify`).

## Testes
- **Unidade:** JUnit 5 + AssertJ + ArchUnit, em `backend/src/test/java/br/pdq/**/*Test.java`. Rodam no `build`. Cobrem `ChaveDeNome`, semelhança, chave de identidade, `Dinheiro`, vigência, vencimento (RN-35), conversão de `numeroComoEscrito`, apelido de lista (INV-42), regras de agregado.
- **Integração:** JUnit 5 + Spring Boot Test + Testcontainers (Postgres 18, `@ServiceConnection`) + WireMock 3 (provedor de LLM), em `backend/src/test/java/br/pdq/integracao/` (`*IT.java`, Maven Failsafe). Um CT-I por contrato (passo 8). Perfil `integracao` (`backend/src/test/resources/application-integracao.yml`): `PDQ_LLM_LIMITE_LISTA` 2 s e `PDQ_LLM_LIMITE_EXTRATO` 3 s (P-28). WireMock com atraso de 2,5 s (lista) e 3,5 s (extrato) prova o tempo esgotado; as respostas normais não têm atraso. Falha de gravação forçada por gatilho SQL criado pelo próprio teste no banco descartável. Concorrência com duas threads e `CountDownLatch`. Relógio por bean `Clock` fixo no contexto de teste. Inclui: rotas sem sessão (RNF-02), hash (RNF-01), corpo enviado ao LLM (RNF-04), cópia e restauração (RNF-06). Teste com o provedor real: `LlmAnthropicContratoRealIT`, só com `-Dpdq.llm.real=true` e `PDQ_LLM_CHAVE`, fora do gate.
- **Aceitação n2n:** Playwright 1.66 (Chromium), em `e2e/testes/`. Ambiente subido por `e2e/ambiente/subir.ts`: Postgres de teste, LLM falso (C-16) e `pdq-aceitacao.jar` (C-15), executado com `$JAVA_HOME/bin/java` (definido por `bin/java21`). Apoios em `e2e/apoio/`: limpar banco e criar massa base antes de cada CT, contar tabelas, criar e remover gatilho de falha de gravação, ajustar o relógio (`PUT /__teste/relogio`), roteirizar e consultar o LLM falso, rodar a linha de comando da migração. CTs com o provedor real (`@provedor-real`: CT-A029 e CT-A080 segunda rodada, CT-A145, CT-A146) e com a exportação real (`@historico-real`) rodam em execuções separadas, fora do gate:
  - `bin/java21 npm run aceitacao:provedor-real -w e2e` (exige `PDQ_LLM_CHAVE`; só dados sintéticos ou autorizados).
  - `bin/java21 npm run aceitacao:historico-real -w e2e` (exige `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`, caminhos fora do repositório).

## Comandos do gate
| Etapa | Comando (vazio se não se aplica) |
|---|---|
| lint | `npm ci --no-audit --no-fund && npm run lint && bin/java21 ./mvnw -B -q spotless:check` |
| tipos | `npm run tipos && bin/java21 ./mvnw -B -q -DskipTests test-compile` |
| build | `npm run build -w frontend && bin/java21 ./mvnw -B package -DskipITs` |
| integracao | `bin/java21 ./mvnw -B verify -DskipUTs` |
| aceitacao | `bin/java21 ./mvnw -B -q package -DskipTests && npx -w e2e playwright install chromium && bin/java21 npm run aceitacao -w e2e` |

Observações:
- Todos rodam da raiz. Ordem esperada: lint, tipos, build, integracao, aceitacao. O `npm ci` do lint instala as dependências usadas pelos passos seguintes e falha logo se o Node não for 24 (`engine-strict`).
- `bin/java21` garante o JDK 21 mesmo com o JDK 17 como padrão do SDKMAN e em shell não interativo (sem `sdkman-init.sh`). Sem JDK 21, sai com 1 e diz como instalar.
- `-DskipUTs` é propriedade do `pom.xml` raiz ligada ao `skipTests` do Surefire. `-DskipITs` é do Failsafe.
- `npm run lint` = ESLint + Prettier `--check` + `secretlint`. `npm run tipos` = `tsc --noEmit` em `frontend` e `e2e`.
- `npm run aceitacao -w e2e` = `playwright test --grep-invert "@provedor-real|@historico-real"`. Roda dentro de `bin/java21` para que `subir.ts` e `bin/pdq` achem o JDK 21.
- Integração e aceitação precisam do Docker ativo na estação.

**Pastas de teste:** `backend/src/test`, `e2e/testes`

## Mapa UC → componentes
| UC | Componentes | Contratos |
|---|---|---|
| UC-01 | C-01, C-02, C-11, C-12 | CT-API-01, CT-API-02, CT-API-03, CT-CLI-01 |
| UC-02 | C-01, C-03, C-04, C-11 | CT-API-04 a CT-API-11 |
| UC-03 | C-01, C-03, C-11 | CT-API-12 |
| UC-04 | C-01, C-05, C-10, C-11 | CT-API-12 (lista de locais), CT-API-13, CT-API-14, CT-API-15, CT-API-16, CT-API-17 |
| UC-05 | C-01, C-05, C-04, C-09, C-03, C-06, C-11 | CT-API-18, CT-API-19, CT-API-20, CT-API-21, CT-API-04, CT-LLM-01, CT-LLM-03 |
| UC-06 | C-01, C-05, C-04, C-09, C-03, C-06, C-07, C-11 | CT-API-18 a CT-API-21, CT-LLM-01, CT-LLM-03 |
| UC-07 | C-01, C-06, C-11 | CT-API-22 |
| UC-08 | C-01, C-06, C-11 | CT-API-23, CT-API-24 |
| UC-09 | C-01, C-06, C-10, C-11 | CT-API-28, CT-API-29, CT-API-25, CT-API-27 |
| UC-10 | C-01, C-08, C-04, C-09, C-06, C-03, C-11 | CT-API-33 a CT-API-39, CT-API-25, CT-API-04, CT-LLM-02, CT-LLM-03 |
| UC-11 | C-01, C-10, C-11 | CT-API-25, CT-API-26, CT-API-27 |
| UC-12 | C-01, C-06, C-11 | CT-API-30 |
| UC-13 | C-01, C-07, C-06, C-10, C-11 | CT-API-31, CT-API-32, CT-API-25 |
| UC-14 | C-01, C-10, C-11 | CT-API-13, CT-API-15, CT-API-40, CT-API-04 |
| UC-15 | C-13, C-03, C-04, C-11 | CT-CLI-02, CT-CLI-03 |
| UC-16 | C-13, C-11 | CT-CLI-04 |

Todos os 16 UCs têm componente. T-02 Início usa CT-API-13 (jogos abertos), CT-API-26, CT-API-31 (contagem) e CT-API-33 (`comPendentes=true`), cada bloco com sua chamada, para que a falha de um não derrube os outros (05-ux).

## Decisões sobre pendências
- **P-08 (identidade da entrada e "dúvida"):** ADR-06. Identidade = SHA-256 de `data | valor em centavos | pagador | descrição`, com pagador e descrição normalizados (chave de nome + sem pontuação). Contagem de ocorrências com `unique(identidade_chave, ocorrencia)`. Mesmo arquivo reaproveita a mesma leitura (ADR-05), então reenvio do mesmo arquivo dá a mesma identidade. Para período sobreposto, a normalização reduz a variação. O risco que sobra é avisado na conferência (`possivelRepeticao`). Dúvida sem igualdade: candidato semelhante por conjunto de palavras contido, Jaro-Winkler ≥ 0,90 ou distância de Levenshtein até 1 (chave até 5 letras) ou até 2 (acima), até 5 candidatos.
- **P-13 (guardar a leitura):** ADR-05. Guarda a última leitura bem-sucedida por conteúdo do arquivo e versão do prompt, em tabela técnica (`leitura_extrato`). Não é entrada nem pagamento. Reabrir a conferência não chama o serviço de novo. Também garante que o dado lido usado na confirmação é o do servidor (INV-34).
- **P-14 (sessão no meio da conferência):** ADR-07. Expiração por inatividade de 8 h (cobre conferência longa; qualquer chamada renova). O rascunho da conferência (texto, itens, decisões) fica no `sessionStorage` da aba. Se a sessão expirar, T-01 aparece e, depois de entrar, a SPA volta à tela (UC-01 A2) e restaura o rascunho. O rascunho é apagado ao confirmar, descartar ou sair.
- **P-15 (situação do arquivo):** ADR-05. Calculada, nesta ordem: "Lendo" (leitura em andamento); "Leitura falhou" (última tentativa falhou e não há leitura guardada); "Não conferido" (leitura guardada com pelo menos uma entrada nova pela regra de RN-48); "Com pendentes" (há entrada gravada pendente); "Conciliado" (o resto, inclusive arquivo sem crédito ou só com entradas já importadas).
- **P-19 (emoji, asteriscos, zero à esquerda, saídas, provedor real):** ADR-06 e ADR-04. A chave de nome tira emoji, símbolos e marcas de formatação do WhatsApp (`* _ ~` e crase) e normaliza letras estilizadas (NFKD), além do que RN-09 já diz. "*NAALDI* 🔥" casa com "Naaldi". O zero à esquerda (RN-19) e o filtro de saídas (RN-46) ficam no sistema: o LLM devolve o número como escrito e a natureza de cada lançamento. Há execução com o provedor real, separada do gate (seção Testes).
- **P-20 (recursos do plano):** relógio controlável (bean `Clock`, ajustável por `PUT /__teste/relogio` só no `pdq-aceitacao.jar`); LLM falso por configuração (`PDQ_LLM_URL_BASE` aponta para C-16, com modos normal, fora do ar, lento, resposta inválida e registro de chamadas); falha de gravação por gatilho SQL criado pelo teste no banco de teste (nada no código de uso); expiração da sessão de 8 h (`PDQ_SESSAO_INATIVIDADE`); tipos de extrato aceitos PDF, PNG, JPEG e WEBP até 10 MB; exportação do Histórico em CSV e revisão em CSV (ADR-09); catálogo de telas e rotas em `contratos/catalogo-rotas.json`. A exportação real entra por `PDQ_HISTORICO_EXPORTACAO`, fora do Git.
- **P-25 (versões da estação):** ADR-01, ADR-02, ADR-10. Java 21 LTS (Temurin, suporte do Adoptium até pelo menos setembro de 2031) em vez de 25, instalado pelo SDKMAN no usuário e achado por `bin/java21`. Spring Boot 4.2 aceita de Java 17 a 27. Node 24 LTS (em manutenção desde 20/10/2026, fim em 30/04/2028) em vez de 26. Vite 8 pede Node 20.19+ ou 22.12+; Playwright pede a última 22.x, 24.x ou 26.x. Os três rodam com Java 21 e Node 24.
- **P-28 (códigos que faltavam):** parâmetro ou campo em formato inválido → 400 `requisicao_invalida` com `campos` (Convenções; CT-API-22, 25, 27, 31, 33). `numeroComoEscrito` "0" e "00" → nulo (CT-LLM-01). Segunda confirmação do mesmo extrato, em sequência ou concorrente → 409 `conciliacao_alterada`, nada gravado, nunca 500 (CT-API-38, CT-API-39). Senha de 15 a 128 caracteres (CT-CLI-01). Limites do LLM na integração: 2 s lista, 3 s extrato (Testes, ADR-10).
- **P-31 (mover):** cada destino traz `pagamentoId`, opcional só com um pagamento na origem; parte zero ou negativa → 422 `parte_invalida`; novos códigos `pagamento_origem_obrigatorio`, `pagamento_de_outra_cobranca`, `origem_sem_pagamento`, `destino_repetido`, `destino_inexistente` (CT-API-32). `pendencia_movimento.pagamento_origem_id` e `pagamento.movido_de_pagamento_id` ficam sem FK, porque o pagamento de origem é removido quando todo o valor sai.
- **P-35 (cobrança já dispensada, RN-74):** `dispensar` → 409 `cobranca_ja_dispensada`, nada muda, pendência aberta. `motivo` em `mover` é ignorado e a dispensa original fica. CT-API-31 devolve `cobranca.dispensa {motivo, data, origem}` para o aviso de D-03.
- **RNF-06, RNF-03, UC-15, UC-16:** ADR-08 e ADR-09.

## Pendências
- **Passo 8, `08-plano-testes.md`, alinhar aos códigos desta volta:**
  - CT-I081: a segunda confirmação responde 409 `conciliacao_alterada` (não 422 `chave_desconhecida`, que fica para chave que nunca existiu na leitura).
  - CT-I067: parte zero ou negativa confirmada como 422 `parte_invalida`. Há códigos novos de CT-API-32 sem CT: `pagamento_origem_obrigatorio`, `pagamento_de_outra_cobranca`, `origem_sem_pagamento` (pagamento em dinheiro excluído com a pendência aberta), `destino_repetido`, `destino_inexistente`.
  - CT-I111: data e motivo da dispensa agora vêm em CT-API-31 (`cobranca.dispensa`); o CT pode conferir ali em vez de CT-API-27. Premissas de 409 `cobranca_ja_dispensada` e de `motivo` ignorado em `mover` confirmadas.
  - CT-I100: mínimo de 15 caracteres; a borda é 14 recusado e 15 aceito (16 aceito e 1 recusado continuam valendo). Acima de 128 também recusa.
  - CT-I052, CT-I057 e os parâmetros inválidos de CT-API-27, 31 e 33: premissa 400 `requisicao_invalida` confirmada, com `campos[].codigo` `formato_invalido`.
- **Passo 5, `05-ux.md`, D-03:** falta o texto para 409 `cobranca_ja_dispensada` (UC-13 E4), já registrado em P-35. A resposta traz `dispensa {motivo, data}`, que permite mostrar o aviso de cobrança já dispensada sem nova consulta.
- **Para o orquestrador (P-29):** CTs com etiqueta `@historico-real` e `@provedor-real` ficam fora do gate (dependem de arquivo fora do Git e de custo do provedor). Falta decidir em que ponto de validação eles rodam.
- **Lacuna (P-25, não verificada):** Docker Engine com Compose v2 na estação. A fatia base confere, instala o Java 21 pelo SDKMAN, grava o identificador em `.sdkmanrc` e confere que o Node 24 instalado é a última 24.x (exigência do Playwright).
- **Lacuna (P-25):** formato exato das datas da linha 5 na exportação CSV do Histórico (ex.: `21/08/2025` ou `21/08`). ADR-09 aceita `dd/mm/aaaa` e `dd/mm/aa`; outro formato cai em E3 e a regra é ajustada quando a exportação real for vista.

Fontes:
- [Spring Boot 4.1.0 available now](https://spring.io/blog/2026/06/10/spring-boot-4/)
- [Spring Boot system requirements (4.2.0: Java 17 a 27, Maven 3.6.3+)](http://docs.spring.io/spring-boot/system-requirements.html)
- [Eclipse Temurin support (Java 21: jdk-21.0.13.1+2, suporte até pelo menos set/2031)](https://adoptium.net/support)
- [PostgreSQL 18.7 release notes](https://www.postgresql.org/docs/release/18.7.0/)
- [Node.js releases](https://nodejs.org/about/releases/)
- [Node.js release schedule (24.x Maintenance LTS até 2028-04-30)](https://github.com/nodejs/Release)
- [Vite, Getting Started (v8.4.2: Node 20.19+ ou 22.12+)](https://vite.dev/guide/)
- [Announcing Vite 8](https://vite.dev/blog/announcing-vite8.html)
- [React 19](https://react.dev/blog/2024/12/05/react-19)
- [Playwright, Installation (Node 22.x, 24.x ou 26.x)](https://playwright.dev/docs/intro)
- [Playwright releases (1.66.0)](https://github.com/microsoft/playwright/releases)
- [Testcontainers JUnit Jupiter (mvnrepository)](https://mvnrepository.com/artifact/org.testcontainers/testcontainers-junit-jupiter)
- [anthropic-java 2.49.0 (mvnrepository)](https://mvnrepository.com/artifact/com.anthropic/anthropic-java/2.49.0)
- [Claude models overview](https://platform.claude.com/docs/en/about-claude/models/overview)
- [Claude PDF support](https://platform.claude.com/docs/en/build-with-claude/pdf-support)
- [Claude structured outputs](https://platform.claude.com/docs/en/build-with-claude/structured-outputs)
- [Anthropic: how long do you store my organization's data](https://privacy.claude.com/en/articles/7996866-how-long-do-you-store-my-organization-s-data)
- [Anthropic: is my data used for model training](https://privacy.claude.com/en/articles/7996868-is-my-data-used-for-model-training)
- [NIST SP 800-63B-4 (senha como fator único: mínimo de 15 caracteres; máximo aceito de pelo menos 64)](https://pages.nist.gov/800-63-4/sp800-63b.html)
- [Lei 13.709/2018 (LGPD)](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm)
