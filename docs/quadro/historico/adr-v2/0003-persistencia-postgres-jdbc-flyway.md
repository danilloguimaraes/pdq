# ADR-03 Postgres 18 com SQL explícito (JdbcClient), Flyway, centavos e arquivos em bytea

- **Situação:** proposta
- **Requisitos ligados:** RNF-06, RNF-08, RNF-09, RNF-10, RNF-13, RNF-15, INV-07, INV-09, INV-12, INV-19, INV-20, INV-23, INV-33

## Contexto
Postgres está definido. O domínio pede unicidades entre instâncias (04 deixa para o passo 7 reforçar no armazenamento), dinheiro exato, consultas agregadas rápidas (RNF-13) e guarda do arquivo de cada extrato (RNF-15). Os agregados têm filhos com identidade própria (pagamento é referenciado por exclusão e por movimento).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| `JdbcClient` do Spring com SQL escrito à mão + Flyway | Controle total do SQL, das travas (`for update`) e dos índices parciais. Sem carga preguiçosa nem atualização implícita. Simples de testar com Testcontainers. | Mais código de mapeamento. Sem verificação de SQL em tempo de compilação. |
| JPA/Hibernate (Spring Data JPA) | Conhecido, menos mapeamento manual. | Carga preguiçosa e atualização implícita escondem gravações; ruim para "tudo ou nada" auditável. Consultas agregadas acabam em SQL nativo de qualquer jeito. |
| jOOQ | SQL tipado, verificado na compilação. | Geração de código precisa de banco no build. Licença comercial para alguns bancos (não para Postgres), mais uma ferramenta. |
| Spring Data JDBC | Pensado para agregados. | Regrava as coleções filhas apagando e inserindo de novo; o id do pagamento mudaria a cada gravação. |

Arquivo do extrato:
| Alternativa | A favor | Contra |
|---|---|---|
| `bytea` no Postgres, chave SHA-256 | Uma cópia de segurança cobre tudo (RNF-06). Transação única. Volume pequeno (poucos arquivos por mês). | Banco cresce com os arquivos. |
| Pasta no disco | Banco menor. | Cópia e restauração em dois lugares; risco de arquivo órfão ou faltando. |

## Decisão
- PostgreSQL 18, esquema criado só por Flyway (`backend/src/main/resources/db/migration`).
- Repositórios por agregado com `JdbcClient` e SQL explícito.
- Dinheiro em centavos (`bigint`), sem ponto flutuante (RNF-09).
- Unicidades de 04 como índices únicos, inclusive parciais (ver Modelo de dados em 07). A contagem de ocorrências da entrada do extrato vira `unique(identidade_chave, ocorrencia)`.
- Invariantes de soma (pagamentos até o valor, partes até o valor da entrada) garantidas na operação, com `select ... for update` das cobranças envolvidas, dentro da transação.
- Arquivo do extrato em `extrato_arquivo.conteudo` (`bytea`), um registro por SHA-256.

## Consequências
- Violação de unicidade no banco vira o código de erro da regra (ex.: `jogo_na_data`), o que protege contra duas abas abertas.
- A cópia diária leva também os arquivos de extrato.
- Os papéis 9 a 11 escrevem SQL; cada consulta de tela tem teste de integração com Postgres real.
