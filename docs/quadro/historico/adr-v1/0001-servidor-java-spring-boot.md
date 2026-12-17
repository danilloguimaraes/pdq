# ADR-01 Servidor em Java 25 com Spring Boot 4.2, monólito modular

- **Situação:** proposta
- **Requisitos ligados:** RNF-02, RNF-08, RNF-09, RNF-13, UC-01 a UC-16

## Contexto
O produto tem regras de dinheiro, operações que gravam tudo ou nada em vários agregados (04, "Operações que cruzam agregados"), linha de comando para migração e usuário, e um só usuário numa estação. O Danillo prefere Java e TypeScript, sem ser condição. Postgres já está definido.

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Java 25 (LTS) + Spring Boot 4.2 | Preferência do Danillo. Transação declarativa madura, Spring Security pronto (sessão, CSRF, Argon2), integração com Testcontainers e Flyway. Mesmo jar serve web e linha de comando. Java 25 é LTS; Boot 4.2 suporta até Java 26. | Inicialização mais lenta que Node. Mais configuração que um servidor mínimo. Boot 4 separou módulos de autoconfiguração (ex.: Flyway precisa do starter próprio). |
| TypeScript de ponta a ponta (Node 26 + Fastify ou NestJS + ORM) | Uma linguagem só com a SPA. Tipos compartilhados entre cliente e servidor. | Ecossistema de transação e segurança menos uniforme. Dinheiro exige cuidado extra (sem tipo inteiro de 64 bits nativo além de `bigint`). Mais escolhas soltas a fazer (ORM, auth). |
| Kotlin + Spring Boot | Mesmo ecossistema, código mais curto. | Fora da preferência declarada. Mais uma linguagem para os papéis 9 a 11. |

## Decisão
Java 25 com Spring Boot 4.2, Maven com wrapper. Um monólito com módulos por assunto (acesso, cadastro, casamento, jogos, financeiro, pendências, extratos, llm, consultas, migração, cli). Cada módulo tem `dominio` em Java puro, `aplicacao` com transação e adaptadores web e de persistência. O mesmo jar executável (`pdq.jar`) roda o servidor ou um subcomando de linha de comando (`usuario`, `migracao`), sem servidor web no segundo caso.

## Consequências
- Operações que cruzam agregados ficam num método `@Transactional`, o que atende RNF-08 sem coordenação distribuída.
- Migração e servidor usam o mesmo domínio e a mesma `ChaveDeNome`, então o casamento do Histórico e o da lista são iguais (CA-107).
- O build tem duas ferramentas (Maven e npm). Os comandos do gate juntam as duas.
- Regra de camadas precisa de teste (ArchUnit) para não se perder.
