# Pendências

Registradas pelo orquestrador a partir da seção "Pendências" de cada artefato. Situação: `aberta`, `em volta` ou `resolvida`.

| Id | Aberta por | Artefato com problema | O que está errado | Situação | Resolvida em |
|---|---|---|---|---|---|
| P-01 | passo 2 | 02-necessidades.md | Decisão do Danillo: jogo anterior ao início do controle financeiro gera cobrança de avulso? Premissa: não gera | resolvida | 2026-12-16, V1: só o Histórico entra; Página5 fora |
| P-02 | passo 2 | 01-problema.md | S-06 podia ser lido como se mensalista que falta não pagasse | resolvida | 2026-12-16, redação ajustada |
| P-03 | passo 3 | docs/especificacao.md | Passo 5 da migração ainda manda lançar 28/08/2025 e a Página5; o V1 substitui | resolvida | 2026-12-17, especificação ajustada a pedido do Danillo |
| P-04 | passo 3 | 03-casos-de-uso/ | Pergunta ao Danillo: sobra de entrada do extrato maior que as cobranças. Premissa RN-51: fica como valor não distribuído, sem crédito | resolvida | 2026-12-17, premissa aceita no V2 |
| P-05 | passo 3 | 03-casos-de-uso/ | Pergunta ao Danillo: dispensa pode ser desfeita? Premissa RN-58: não | resolvida | 2026-12-17, premissa aceita no V2 |
| P-06 | passo 3 | 03-casos-de-uso/ | Pergunta ao Danillo: mesma pessoa em duas linhas do Histórico. Premissa RN-67: cada linha vira um jogador; unir fica fora | resolvida | 2026-12-17, premissa aceita no V2 |
| P-07 | passo 3 | 04-dominio.md | Seção das presenças migradas fica vazia (RN-68) | resolvida | 2026-12-17, INV-14 em 04-dominio.md |
| P-08 | passo 3 | 07-arquitetura.md | Duplicidade de entrada do extrato depende de leitura estável (normalizar) e critério de semelhança para "dúvida" (RN-48, RN-20) | resolvida | 2026-12-17, ADR-06 |
| P-09 | passo 4 | 03-casos-de-uso/UC-13.md | Pergunta ao Danillo: mover pagamentos pode ser parcial? Premissa: pode | resolvida | 2026-12-17, Danillo: pode mover parte |
| P-10 | passo 4 | 03-casos-de-uso/UC-06.md, UC-13.md | Duas recolagens na mesma cobrança e se pendência bloqueia. Premissa: uma pendência aberta por cobrança; não bloqueia | resolvida | 2026-12-17, volta desenho 1 (04) |
| P-11 | passo 4 | 03-casos-de-uso/UC-09.md | Excluir pagamento em dinheiro de cobrança dispensada. Premissa: aceito, segue dispensada | resolvida | 2026-12-17, volta desenho 1 (04) |
| P-12 | passo 4 | 03-casos-de-uso/indice.md | Referência RN-57 em vez de RN-58 (dispensa sem volta) | resolvida | 2026-12-17, corrigida |
| P-13 | passo 5 | 07-arquitetura.md | Conferência do extrato abandonada: guardar ou não a leitura do serviço (custo, RNF-12). Premissa UX: não guarda | resolvida | 2026-12-17, 07 (ADR-05/07) e volta desenho 1 (05) |
| P-14 | passo 5 | 07-arquitetura.md | Sessão expirando no meio de uma conferência longa perde o trabalho: tempo de expiração ou rascunho | resolvida | 2026-12-17, 07 (ADR-05/07) e volta desenho 1 (05) |
| P-15 | passo 5 | 07-arquitetura.md | Situações do arquivo de extrato em T-16 (Lendo, Leitura falhou, Não conferido, Com pendentes, Conciliado): calcular a partir do domínio | resolvida | 2026-12-17, 07 (ADR-05/07) e volta desenho 1 (05) |
| P-16 | passo 5 | 05-ux.md | Pergunta ao Danillo: oferecer "Aceitar todas as sugestões" na conciliação? Premissa: não | resolvida | 2026-12-17, Danillo: sem aceitar todas |
| P-17 | passo 8 | 03-casos-de-uso/indice.md | Referências de RNF a CAs deslocadas | resolvida | 2026-12-17, corrigidas |
| P-18 | passo 8 | 03-casos-de-uso/UC-08.md | CA-56 com redação contraditória (falta em todos e presente em outro) | resolvida | 2026-12-17, volta desenho 1 (03) |
| P-19 | passo 8 | 07-arquitetura.md | Emoji e negrito saem do nome antes da comparação (CA-29, RN-09)? Zero à esquerda e filtro de saídas: sistema ou LLM? Execução com provedor real? | resolvida | 2026-12-17, 07/08 |
| P-20 | passo 8 | 07-arquitetura.md | Recursos de teste: relógio controlável, LLM falso, injeção de falha só em teste, expiração de sessão, tipos de arquivo, formato da exportação, catálogo de rotas | resolvida | 2026-12-17, 07/08 |
| P-21 | passo 8 | (Danillo) | Exportação real da aba Histórico (fora do Git) e extrato de outro banco para os testes com dados reais | aberta | |
| P-22 | passo 7 | 04-dominio.md | Presença sem "nome como escrito" (T-08 mostra); chave de nome estendida (emoji, marcas, NFKD) em RN-09/INV-04/INV-07; INV-39 deve citar a leitura do extrato guardada | resolvida | 2026-12-17, volta desenho 1 (04) |
| P-23 | passo 7 | 05-ux.md | T-16/T-17: "Conferir" em Não conferido, rótulo de arquivo sem crédito, texto de possível repetição, aviso de rascunho restaurado; apelido novo também ao trocar jogador de item reconhecido | resolvida | 2026-12-17, 07 (ADR-05/07) e volta desenho 1 (05) |
| P-24 | passo 7 | (Danillo) | Provedor do LLM: Anthropic API (chave em ~/.config/pdq/pdq.env, dados nos EUA, retenção até 30 dias). Cópias de segurança só no disco da estação | resolvida | 2026-12-17, Danillo: Anthropic mantido; backup só local por ora |
| P-25 | passo 7 | (ambiente) | Conferir Docker com Compose v2, JDK 25 e Node 26 na estação; formato das datas na exportação CSV | aberta | |
| P-26 | passo 6 | 05-ux.md, 06-ui.md | Alinhar à arquitetura: leitura do extrato fica guardada (ADR-05), "Conferir" em Não conferido; aviso padrão do navegador ao fechar a aba; textos propostos no passo 6 a registrar na UX; vista de extrato conciliado em T-16 | resolvida | 2026-12-17, volta desenho 1 (05, 06) |
| P-27 | passo 6 | 03-casos-de-uso/UC-05.md | Pergunta ao Danillo: jogador novo cadastrado com nome diferente do escrito ("Caio" → "Caio Martins"), o escrito vira apelido? Arquitetura: sim; protótipo: não | resolvida | 2026-12-17, Danillo: nome escrito vira apelido |
| P-28 | passo 8 | 07-arquitetura.md | Códigos de erro para parâmetro inválido (CT-API-22/25/27/31/33), numero "0" vira nulo, confirmação repetida da conciliação (409/422), tamanho mínimo de senha, limites de tempo do LLM na integração | resolvida | 2026-12-17, volta desenho 3 (07, 05) |
| P-29 | passo 8 | (Danillo) | Quando rodar os testes @provedor-real e @historico-real (fora do gate): antes da entrega, com ok para custo e envio de dados | aberta | |
| P-30 | passo 6 | prototipo/ S-01 a S-04 | Saídas de terminal ainda com comando ilustrativo e .xlsx; alinhar a `bin/pdq migracao` e CSV (ADR-09) | resolvida | 2026-12-17, volta desenho 2 (06) |
| P-31 | passo 8 | 07-arquitetura.md | Contrato de "mover" (CT-API-32) não diz de qual pagamento sai cada parte; código para parte zero ou negativa | resolvida | 2026-12-17, volta desenho 3 (07, 05) |
| P-32 | passo 8 | 03/UC-13, 04-dominio.md, 05-ux.md | Resolver pendência com cobrança já dispensada pela tela. Decisão do orquestrador: "dispensar" indisponível; "manter" e "mover" aceitos; origem segue dispensada | resolvida | 2026-12-17, volta desenho 2 |
| P-33 | passo 8 | 05-ux.md | Textos de T-15 ao excluir pagamento: cobrança dispensada segue dispensada; aberta segue aberta | resolvida | 2026-12-17, volta desenho 2 |
| P-34 | passo 8 | 03/UC-05.md | A3 (troca do jogador de item reconhecido) sem a regra do apelido do escrito e sem CA | resolvida | 2026-12-17, RN-28a e CA-120 |
| P-35 | passo 8 | 07-arquitetura.md, 05-ux.md | Contrato com cobrança já dispensada (código ao dispensar, motivo em mover, data e motivo em CT-API-31); texto de UC-13 E4 em D-03 | resolvida | 2026-12-17, volta desenho 3 (07, 05) |
| P-36 | passo 7 | 08-plano-testes.md | Alinhar CTs aos códigos novos (CT-I081 409 conciliacao_alterada, CT-I067 e códigos de mover, CT-I111, CT-I100 mínimo 15, 400 requisicao_invalida). Limite de voltas de desenho atingido: tratar nos passos 9 e 10, que leem 07 | aberta | |
| P-37 | passo 6 (pedido do Danillo) | 03, 04, 05, 07, 08 | Foto e contatos do jogador, perfil do local (T-05b) e "R$ X por N partidas" na mensalidade: desenhados só no protótipo; faltam casos de uso, domínio, UX, arquitetura e testes. N partidas, respostas do Danillo repassadas pelo coordenador em 17/12/2026: jogo fora de quinta geralmente não acontece, mas pode, e conta se houver; quinta de feriado ou véspera conta como prevista; N varia com as partidas do mês (não fica fixo na geração); N só informa, não muda o valor | aberta | |
| P-38 | Danillo | 03, 04, 05, 06, 07, 08 | Isenção ou abatimento para quem ajuda na administração. Respostas do Danillo, repassadas pelo coordenador em 17/12/2026: (1) customizável por jogador e pela contribuição dele; (2) vale para mensalidade e avulso; (3) vale até ser revogada. Falta levar a casos de uso, domínio, UX, protótipo, arquitetura e testes, junto com P-37 | aberta | |
| P-39 | Danillo | 02 a 08 | Dia (ou dias) de jogo configurável, sem quinta fixa no código; jogo fora do dia pode ser marcado como extra e entrar no N (palavras do Danillo repassadas pelo coordenador em 17/12/2026). Partidas avulsas fora do dia são ilimitadas e devem ser o cenário comum | aberta | |
