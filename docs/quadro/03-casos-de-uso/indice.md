# 03 Casos de uso: índice

Entradas: `docs/quadro/01-problema.md` e `docs/quadro/02-necessidades.md` (validados no V1) e `docs/especificacao.md`. Vale a decisão do Danillo no V1: da planilha só entra a aba Histórico. As 14 listas da Página5 não entram. Jogos migrados nunca geram cobrança.

| UC | Nome | Ator principal | Necessidades cobertas | Prioridade |
|---|---|---|---|---|
| UC-01 | Entrar no sistema | Organizador | N-01 | essencial |
| UC-02 | Manter jogadores e apelidos | Organizador | N-02, N-03 | essencial |
| UC-03 | Manter locais | Organizador | N-26 | importante |
| UC-04 | Abrir o jogo da quinta | Organizador | N-04 | essencial |
| UC-05 | Registrar a lista do jogo | Organizador | N-03, N-05, N-06, N-07, N-08, N-12, N-28, N-29, N-30 | essencial |
| UC-06 | Colar de novo a lista de um jogo conferido | Organizador | N-08, N-09, N-27, N-29, N-31 | essencial |
| UC-07 | Configurar valores e vencimento | Organizador | N-10 | essencial |
| UC-08 | Gerar as mensalidades do mês | Organizador | N-11, N-28, N-31 | essencial |
| UC-09 | Registrar pagamento em dinheiro | Organizador | N-13, N-31 | essencial |
| UC-10 | Conciliar o extrato bancário | Organizador | N-03, N-14, N-15, N-16, N-17, N-18, N-31 | essencial |
| UC-11 | Consultar cobranças em aberto | Organizador | N-19, N-31 | essencial |
| UC-12 | Dispensar uma cobrança | Organizador | N-20 | importante |
| UC-13 | Resolver pendências de cobrança | Organizador | N-27 | importante |
| UC-14 | Consultar presenças e faltas | Organizador | N-21 | essencial |
| UC-15 | Migrar a aba Histórico | Organizador | N-22, N-23, N-26 | essencial |
| UC-16 | Conferir a migração | Organizador | N-24 | essencial |

## Cobertura das necessidades
| Necessidade | Casos de uso |
|---|---|
| N-01 | UC-01 |
| N-02 | UC-02 |
| N-03 | UC-02, UC-05, UC-10 |
| N-04 | UC-04 |
| N-05 | UC-05 |
| N-06 | UC-05 |
| N-07 | UC-05 |
| N-08 | UC-05, UC-06 |
| N-09 | UC-06 |
| N-10 | UC-07 |
| N-11 | UC-08 |
| N-12 | UC-05 |
| N-13 | UC-09 |
| N-14 | UC-10 |
| N-15 | UC-10 |
| N-16 | UC-10 |
| N-17 | UC-10 |
| N-18 | UC-10 |
| N-19 | UC-11 |
| N-20 | UC-12 |
| N-21 | UC-14 |
| N-22 | UC-15 |
| N-23 | UC-15 |
| N-24 | UC-16 |
| N-25 | removida no V1 |
| N-26 | UC-03, UC-15 |
| N-27 | UC-06, UC-13 |
| N-28 | UC-05, UC-08 |
| N-29 | UC-05, UC-06 |
| N-30 | UC-05 |
| N-31 | UC-06, UC-08, UC-09, UC-10, UC-11 |
| N-32 | nenhum |

## Necessidades sem caso de uso
- **N-25:** removida no V1. As listas da Página5 não são lançadas.
- **N-32 (desejável):** adiada. As metas S-04 e S-05 podem ser medidas à mão nas primeiras listas reais. Se o Danillo quiser a medição no sistema, ela entra como um passo de UC-05 numa volta.
- Os RNF-01 a RNF-16 não são casos de uso. Alguns aparecem como critério de aceite (RNF-02 em CA-04, RNF-07 em CA-30 e CA-75, RNF-08 em CA-35 e CA-77, RNF-09 em CA-59 e CA-60, RNF-10 em CA-69 a CA-71, RNF-15 em CA-96, RNF-16 em CA-103 e CA-106). Os outros ficam para a arquitetura e o plano de testes.

## Pendências
- **Pergunta ao Danillo (não bloqueia):** uma entrada do extrato maior que as cobranças que ela quita (ex.: pagou R$ 30,00 por um avulso de R$ 25,00). Premissa (RN-51): a sobra fica registrada na entrada como valor não distribuído. Não vira crédito do jogador.
- **Pergunta ao Danillo (não bloqueia):** dispensa de cobrança pode ser desfeita? Premissa (RN-58): não. Para cobrar de novo, o organizador precisa de outro caminho, que hoje não existe.
- **Pergunta ao Danillo (não bloqueia):** a mesma pessoa pode estar em duas linhas do Histórico. Não há necessidade de "unir jogadores". Premissa (RN-67): cada linha da aba vira um jogador, para manter as 145 linhas de S-01. Unir cadastros fica fora do primeiro release.
- **Para o domínio (passo 4):** a seção das presenças migradas. O Histórico não diz a seção. Premissa (RN-68): fica vazia. O modelo da especificação prevê seção em toda presença.
- **Para a arquitetura (passo 7):** a identificação de entrada repetida do extrato (RN-48) depende de o LLM ler a mesma entrada do mesmo jeito nas duas vezes. Se a leitura variar (ex.: descrição com outra pontuação), a entrada pode ser duplicada. A arquitetura deve tratar esse risco (ex.: normalizar os campos antes de comparar).
- **Para a arquitetura (passo 7):** o critério de semelhança que leva um nome a "dúvida" sem igualdade exata (RN-20) não está na especificação. Fica para a arquitetura. Os critérios de aceite só usam igualdade exata.
