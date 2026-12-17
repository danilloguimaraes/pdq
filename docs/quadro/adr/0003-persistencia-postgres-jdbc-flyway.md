# ADR-03 Postgres 18 com SQL explícito (JdbcClient), Flyway, centavos e arquivos em bytea

- **Situação:** proposta (revista na volta 3: sem unicidade de jogo por data, dias de jogo em tabela própria, benefício na cobrança, fotos em bytea por ADR-11)
- **Requisitos ligados:** RNF-06, RNF-08, RNF-09, RNF-10, RNF-13, RNF-15, INV-07, INV-12, INV-19, INV-20, INV-23, INV-33, INV-37, INV-49, INV-50, INV-51, INV-52, INV-53

## Contexto
Postgres está definido. O domínio pede unicidades entre instâncias (04 deixa para o passo 7 reforçar no armazenamento), dinheiro exato, consultas agregadas rápidas (RNF-13) e guarda do arquivo de cada extrato (RNF-15). Os agregados têm filhos com identidade própria (pagamento é referenciado por exclusão e por movimento). Na volta 3: deixou de haver um jogo por data (INV-09 removida), entrou a configuração de dias de jogo (sem valor, livre para corrigir), o benefício com valor cheio e percentual na cobrança, e o N de partidas calculado a cada consulta.

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| `JdbcClient` do Spring com SQL escrito à mão + Flyway | Controle total do SQL, das travas (`for update`) e dos índices parciais. Sem carga preguiçosa nem atualização implícita. Simples de testar com Testcontainers. | Mais código de mapeamento. Sem verificação de SQL em tempo de compilação. |
| JPA/Hibernate (Spring Data JPA) | Conhecido, menos mapeamento manual. | Carga preguiçosa e atualização implícita escondem gravações; ruim para "tudo ou nada" auditável. Consultas agregadas acabam em SQL nativo de qualquer jeito. |
| jOOQ | SQL tipado, verificado na compilação. | Geração de código precisa de banco no build. Mais uma ferramenta. |
| Spring Data JDBC | Pensado para agregados. | Regrava as coleções filhas apagando e inserindo de novo; o id do pagamento mudaria a cada gravação. |

Arquivo do extrato:
| Alternativa | A favor | Contra |
|---|---|---|
| `bytea` no Postgres, chave SHA-256 | Uma cópia de segurança cobre tudo (RNF-06). Transação única. Volume pequeno. | Banco cresce com os arquivos. |
| Pasta no disco | Banco menor. | Cópia e restauração em dois lugares; risco de arquivo órfão ou faltando. |

Configuração de dias de jogo:
| Alternativa | A favor | Contra |
|---|---|---|
| Tabela própria `configuracao_dias_jogo`, vigência pela mesma função `Vigencia` | Nenhuma FK de cobrança aponta para ela, o que deixa a correção livre (INV-24) sem `check` condicional. Colunas sem nulos por tipo. | Duas tabelas para uma entidade do domínio. |
| Mesma tabela `configuracao_valor` com tipo `dias_jogo` | Uma tabela, como o domínio. | Colunas nulas conforme o tipo; FK da cobrança precisaria excluir o tipo dias de jogo; regra de "em uso" diferente por tipo na mesma tabela. |

N de partidas:
| Alternativa | A favor | Contra |
|---|---|---|
| Cálculo em Java (`PartidasDoMes`) sobre duas consultas pequenas | Regra de RN-81 num lugar só, testável por unidade com `hoje` fixo. Custo independente do número de cobranças. | Duas consultas a mais por tela. |
| Cálculo em SQL (série de datas + junções) | Uma consulta só. | Regra espalhada em SQL difícil de testar; repetida em três telas. |
| Gravar N na cobrança | Leitura direta. | Proibido: N muda a cada jogo e a cada dia (INV-50). |

## Decisão
- PostgreSQL 18, esquema criado só por Flyway (`backend/src/main/resources/db/migration`). A fatia base cria o modelo inteiro em `V001__esquema_inicial.sql`; depois, uma migração nova por mudança.
- Repositórios por agregado com `JdbcClient` e SQL explícito.
- Dinheiro em centavos (`bigint`), sem ponto flutuante (RNF-09). Abatimento em inteiros: `(cheio × percentual + 50) / 100`, meio centavo para cima, repetido num `check` da tabela `cobranca`. `cobranca.isenta` é coluna gerada pelo banco a partir do percentual.
- Unicidades de 04 como índices únicos, inclusive parciais (ver Modelo de dados em 07). Sem unicidade de data em `jogo` (RN-13); a confirmação de data repetida é regra da operação. Um benefício por jogador pela chave primária de `jogador_beneficio`.
- Dias de jogo em `configuracao_dias_jogo` (conjunto de dias em bits), com `unique(vigente_desde)`.
- N de partidas e partida avulsa calculados em Java a cada consulta; nenhuma coluna.
- Invariantes de soma (pagamentos até o valor, partes até o valor da entrada) garantidas na operação, com `select ... for update` das cobranças envolvidas, dentro da transação.
- Arquivo do extrato em `extrato_arquivo.conteudo` (`bytea`), um registro por SHA-256. Fotos em `bytea` conforme ADR-11.

## Consequências
- Violação de unicidade no banco vira o código de erro da regra (ex.: `local_repetido`, `vigencia_repetida`), o que protege contra duas abas abertas.
- Dois jogos na mesma data por engano só são evitados pela confirmação da tela; não há trava no banco.
- A cópia diária leva também os arquivos de extrato e as fotos.
- Os papéis 9 a 11 escrevem SQL; cada consulta de tela tem teste de integração com Postgres real.
