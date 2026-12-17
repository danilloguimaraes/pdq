# ADR-01 Servidor em Java 21 com Spring Boot 4.2, monólito modular

- **Situação:** proposta (revista no V4: Java 25 → Java 21)
- **Requisitos ligados:** RNF-02, RNF-08, RNF-09, RNF-13, UC-01 a UC-16, P-25

## Contexto
O produto tem regras de dinheiro, operações que gravam tudo ou nada em vários agregados (04, "Operações que cruzam agregados"), linha de comando para migração e usuário, e um só usuário numa estação. O Danillo prefere Java e TypeScript, sem ser condição. Postgres já está definido. A estação tem JDK 17 instalado pelo SDKMAN; outro JDK pode ser instalado pelo SDKMAN no usuário, sem permissão de administrador.

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Java 21 (LTS, Temurin) + Spring Boot 4.2 | Preferência do Danillo. Transação declarativa madura, Spring Security pronto (sessão, CSRF, Argon2), integração com Testcontainers e Flyway. Mesmo jar serve web e linha de comando. Boot 4.2 exige Java 17 ou mais e é compatível até Java 27. Temurin 21 tem suporte do Adoptium até pelo menos setembro de 2031. Traz `switch` com padrões e padrões de `record` como recurso final, úteis no domínio. Instala pelo SDKMAN no usuário. | Inicialização mais lenta que Node. Mais configuração que um servidor mínimo. Boot 4 separou módulos de autoconfiguração (ex.: Flyway precisa do starter próprio). Exige instalar o 21 ao lado do 17 e um meio de escolhê-lo nos comandos (`bin/java21`). |
| Java 17 (já instalado) + Spring Boot 4.2 | Nada a instalar. Boot 4.2 aceita 17. | LTS mais antiga, mais perto do fim do suporte. Sem `switch` com padrões e padrões de `record` como recurso final. Subir de versão depois custa uma volta inteira de testes. |
| Java 25 (LTS) + Spring Boot 4.2 | LTS mais nova. | Mais distante do que a estação já usa. Sem ganho que o produto precise. Decisão anterior, revista a pedido do orquestrador no V4. |
| TypeScript de ponta a ponta (Node 24 + Fastify ou NestJS + ORM) | Uma linguagem só com a SPA. Tipos compartilhados entre cliente e servidor. Node 24 já está na estação. | Ecossistema de transação e segurança menos uniforme. Dinheiro exige cuidado extra (sem tipo inteiro de 64 bits nativo além de `bigint`). Mais escolhas soltas a fazer (ORM, auth). |
| Kotlin + Spring Boot | Mesmo ecossistema, código mais curto. | Fora da preferência declarada. Mais uma linguagem para os papéis 9 a 11. |

## Decisão
Java 21 (Temurin) com Spring Boot 4.2, Maven com wrapper. `maven.compiler.release=21` e `maven-enforcer-plugin` com `requireJavaVersion [21,22)`. O JDK 21 é instalado pelo SDKMAN no usuário, sem virar o padrão, e o identificador fica em `.sdkmanrc`. Os comandos que usam Java passam por `bin/java21`, que define `JAVA_HOME` a partir de `PDQ_JAVA_HOME` ou do SDKMAN e confere a versão.

Um monólito com módulos por assunto (acesso, cadastro, casamento, jogos, financeiro, pendências, extratos, llm, consultas, migração, cli). Cada módulo tem `dominio` em Java puro, `aplicacao` com transação e adaptadores web e de persistência. O mesmo jar executável (`pdq.jar`) roda o servidor ou um subcomando de linha de comando (`usuario`, `migracao`), sem servidor web no segundo caso.

## Consequências
- Operações que cruzam agregados ficam num método `@Transactional`, o que atende RNF-08 sem coordenação distribuída.
- Migração e servidor usam o mesmo domínio e a mesma `ChaveDeNome`, então o casamento do Histórico e o da lista são iguais (CA-107).
- O build tem duas ferramentas (Maven e npm). Os comandos do gate juntam as duas e chamam o Maven por `bin/java21`.
- O JDK 17 continua o padrão da estação para outros projetos. Nada do pdq depende dele.
- Regra de camadas precisa de teste (ArchUnit) para não se perder.
- Subir para Java 25 depois é trocar `release`, enforcer e `.sdkmanrc`, sem mudança de código esperada.

Fontes:
- [Spring Boot system requirements](http://docs.spring.io/spring-boot/system-requirements.html)
- [Eclipse Temurin support](https://adoptium.net/support)
