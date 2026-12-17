# 03 Casos de uso: índice

Entradas: `docs/quadro/01-problema.md` e `docs/quadro/02-necessidades.md` (validados no V1) e `docs/especificacao.md`. Vale a decisão do Danillo no V1: da planilha só entra a aba Histórico. As 14 listas da Página5 não entram. Jogos migrados nunca geram cobrança.

Volta 3 (pedidos do Danillo, P-37 e P-38, e correções sobre o dia de jogo e as partidas avulsas). Mudaram: UC-02 (foto e contatos do jogador), UC-03 (perfil do local), UC-04 (dia de jogo configurado, partidas avulsas sem limite, vários jogos na mesma data), UC-05 e UC-06 (benefício no avulso), UC-07 (configuração dos dias de jogo), UC-08 ("R$ {valor} por {N} partidas" e benefício na mensalidade), UC-11 (o que T-13 e T-15 mostram), UC-15 e UC-16 (sem "quinta" fixa) e o UC-17, novo (benefício por ajudar na administração). Nenhum UC fixa mais "quinta": vale o dia de jogo configurado (RN-75). Partida avulsa (jogo fora do dia de jogo) é normal, sem limite, sem aviso nem confirmação (RN-14). Ids novos: RN-75 a RN-85 e CA-122 a CA-159. RN-13 mudou: deixou de haver um jogo por data.

| UC | Nome | Ator principal | Necessidades cobertas | Prioridade |
|---|---|---|---|---|
| UC-01 | Entrar no sistema | Organizador | N-01 | essencial |
| UC-02 | Manter jogadores e apelidos | Organizador | N-02, N-03 | essencial |
| UC-03 | Manter locais | Organizador | N-26 | importante |
| UC-04 | Abrir um jogo | Organizador | N-04 | essencial |
| UC-05 | Registrar a lista do jogo | Organizador | N-03, N-05, N-06, N-07, N-08, N-12, N-28, N-29, N-30 | essencial |
| UC-06 | Colar de novo a lista de um jogo conferido | Organizador | N-08, N-09, N-27, N-29, N-31 | essencial |
| UC-07 | Configurar valores, vencimento e dias de jogo | Organizador | N-04, N-10 | essencial |
| UC-08 | Gerar as mensalidades do mês | Organizador | N-11, N-28, N-31 | essencial |
| UC-09 | Registrar pagamento em dinheiro | Organizador | N-13, N-31 | essencial |
| UC-10 | Conciliar o extrato bancário | Organizador | N-03, N-14, N-15, N-16, N-17, N-18, N-31 | essencial |
| UC-11 | Consultar cobranças em aberto | Organizador | N-19, N-31 | essencial |
| UC-12 | Dispensar uma cobrança | Organizador | N-20 | importante |
| UC-13 | Resolver pendências de cobrança | Organizador | N-27 | importante |
| UC-14 | Consultar presenças e faltas | Organizador | N-21 | essencial |
| UC-15 | Migrar a aba Histórico | Organizador | N-22, N-23, N-26 | essencial |
| UC-16 | Conferir a migração | Organizador | N-24 | essencial |
| UC-17 | Manter benefício por ajuda na administração | Organizador | N-38 | importante |

## Cobertura das necessidades
| Necessidade | Casos de uso |
|---|---|
| N-01 | UC-01 |
| N-02 | UC-02 |
| N-03 | UC-02, UC-05, UC-10 |
| N-04 | UC-04, UC-07 |
| N-05 | UC-05 |
| N-06 | UC-05 |
| N-07 | UC-05 |
| N-08 | UC-05, UC-06 |
| N-09 | UC-06 |
| N-10 | UC-07 |
| N-11 | UC-08, UC-17 |
| N-12 | UC-05, UC-17 |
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
| N-33 | UC-02 |
| N-34 | UC-03 |
| N-35 | UC-04, UC-07, UC-08, UC-15, UC-16 |
| N-36 | UC-04, UC-08 |
| N-37 | UC-08, UC-11 |
| N-38 | UC-17, UC-05, UC-06, UC-08, UC-11 |

## Pedidos do Danillo da volta 3 (necessidades N-33 a N-38)
| Pedido | Origem | Casos de uso | Regras e critérios |
|---|---|---|---|
| Foto e contatos do jogador | P-37 | UC-02 (A6 a A9, E5 a E7) | RN-77, RN-78; CA-122 a CA-128 |
| Perfil do local: fotos com legenda, endereço, contatos, observações | P-37 | UC-03 (A3 a A6, E3 a E6) | RN-79, RN-80; CA-129 a CA-135 |
| Dias de jogo configuráveis, sem "quinta" fixa | correção do Danillo (volta 3) | UC-07, UC-04, UC-08, UC-15, UC-16 | RN-31, RN-75; CA-142 a CA-145 |
| Partidas avulsas sem limite, vários jogos na mesma data, cada jogo conta ou não no N | correção do Danillo (volta 3) | UC-04, UC-08 | RN-13, RN-14, RN-76; CA-17, CA-18, CA-136 a CA-138, CA-158, CA-159 |
| "R$ {valor} por {N} partidas" na mensalidade | P-37 | UC-08, UC-11 | RN-81; CA-146 a CA-151 |
| Benefício (isenção ou abatimento) por ajudar na administração | P-38 | UC-17, UC-05, UC-06, UC-08, UC-11 | RN-82 a RN-85; CA-139 a CA-141, CA-152 a CA-157 |

## Necessidades sem caso de uso
- **N-25:** removida no V1. As listas da Página5 não são lançadas.
- **N-32 (desejável):** adiada. As metas S-04 e S-05 podem ser medidas à mão nas primeiras listas reais. Se o Danillo quiser a medição no sistema, ela entra como um passo de UC-05 numa volta.
- Os RNF-01 a RNF-16 não são casos de uso. Alguns aparecem como critério de aceite (RNF-02 em CA-04, RNF-07 em CA-30 e CA-75, RNF-08 em CA-35 e CA-77, RNF-09 em CA-59, CA-60 e CA-140, RNF-10 em CA-69 a CA-71, RNF-15 em CA-96, RNF-16 em CA-103 e CA-106). Os outros ficam para a arquitetura e o plano de testes.

## Pendências
- **Passo 2, `02-necessidades.md`:** não há necessidade para foto e contatos do jogador, perfil do local, dias de jogo configuráveis, partidas avulsas, "valor por N partidas" nem benefício por ajuda na administração. Os UCs desta volta citam as necessidades mais próximas (N-02, N-26, N-04, N-10, N-11, N-12) e a tabela acima. Sugestão: criar uma necessidade para cada pedido, todas com prioridade importante, e trocar "quinta" por "dia de jogo" em N-04, N-22, N-24 e na Restrição "Geração da mensalidade". N-04 fala em "abrir o jogo de uma quinta"; passa a "abrir um jogo, no dia de jogo ou como partida avulsa". 02 também diz que só há dois tipos de configuração (N-10); passam a ser três (RN-31).
- **Passo 4, `04-dominio.md`:** INV-09 (no máximo um jogo por data) deixa de valer (RN-13 nova). Faltam: foto e seis contatos no Jogador (RN-77, RN-78); endereço, contatos, observações e a coleção de fotos com ordem e legenda no Local (RN-79, RN-80); tipo de configuração "dias de jogo" (RN-75), que não tem valor e não fica em cobrança, e que INV-22 e INV-24 hoje não preveem; marcação "conta nas partidas da mensalidade" em todo jogo de origem sistema (RN-76); N de partidas como valor derivado, nunca gravado (RN-81); entidade Benefício, um ativo por jogador (RN-82); na Cobrança, valor cheio, percentual e contribuição aplicados e a marca de isenta (RN-83, RN-84). INV-30 diz que cobrança paga só é dispensada por pendência; a recolagem passa a dispensar também a cobrança isenta (valor zero, paga, sem pagamento) de quem saiu da lista (RN-29 b). O glossário usa "Jogo (quinta)" e "quinta" em INV e regras; trocar por "dia de jogo". "Partida avulsa" (jogo) precisa ficar separada de "avulso" (tipo de jogador e cobrança) no glossário.
- **Passos 5 a 8:** 05-ux, 06-ui (protótipo), 07-arquitetura, ADR-09 e 08-plano-testes usam "quinta" como dia fixo (D-04, T-12, S-01, S-04, relatório da migração). D-04 recusa data repetida e avisa "fora de quinta"; as duas coisas mudaram (RN-13, RN-14). Unicidade de jogo por data no armazenamento (passo 7) deve sair. O benefício não tem tela (UX e protótipo). A configuração de dias de jogo precisa entrar em T-11 ou tela própria. T-12 mostra "quintas"; passa a mostrar "dias de jogo" e partidas avulsas.
- **Perguntas ao Danillo (premissas adotadas, a mais simples):** ver Pendências de UC-04, UC-07, UC-08 e UC-17. Resumo: dias de jogo com vigência, corrigíveis a qualquer momento; vários jogos na mesma data, com confirmação contra abertura repetida por engano; todo jogo conta no N por padrão e pode ser desmarcado; partida avulsa cobra como qualquer jogo (mensalista não paga por ela); abatimento em percentual único para mensalidade e avulso; isenção gera cobrança de R$ 0,00 paga; benefício vale pelo momento da geração; revogar não muda cobrança gerada; sem histórico de benefícios além do que cada cobrança guarda.
- Premissas aceitas pelo Danillo no V2: RN-51 (sobra da entrada do extrato fica como valor não distribuído, sem crédito), RN-58 (a dispensa não se desfaz) e RN-67 (cada linha do Histórico vira um jogador; unir cadastros fica fora do primeiro release).
