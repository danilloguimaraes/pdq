# ADR-08 Implantação na estação e cópia de segurança do Postgres

- **Situação:** proposta
- **Requisitos ligados:** RNF-03, RNF-05, RNF-06, RNF-15

## Contexto
O sistema roda numa estação Linux, para um usuário. Precisa de Postgres, de segredos fora do Git (RNF-05) e de cópia diária com restauração testada (RNF-06). Os arquivos de extrato estão no banco (ADR-03).

## Alternativas
Banco:
| Alternativa | A favor | Contra |
|---|---|---|
| Postgres 18 em contêiner (Docker Compose), porta só em 127.0.0.1 | Versão fixa, igual à dos testes. Fácil de recriar. Mesmo Docker serve ao Testcontainers. | Depende do Docker ativo. |
| Postgres instalado no sistema | Sem Docker. | Versão depende da distribuição. Diferente do ambiente de teste. |

Cópia:
| Alternativa | A favor | Contra |
|---|---|---|
| `pg_dump -Fc` diário por `systemd --user` timer, com verificação por restauração | Simples, consistente, restaura em qualquer Postgres 18. Arquivo pequeno para o volume. | Perde o que foi feito depois da última cópia (até um dia). |
| Arquivamento contínuo de WAL (recuperação a um ponto no tempo) | Perda quase zero. | Complexo demais para uma gravação por semana. |
| Cópia do volume Docker | Rápida. | Exige parar o banco para ser consistente. |

## Decisão
- `infra/compose.yml`: serviço `banco`, `postgres:18`, volume `pdq-dados`, `127.0.0.1:5433:5432`, `restart: unless-stopped`, `env_file: ~/.config/pdq/pdq.env`.
- Aplicação: `bin/pdq servidor` (perfil `uso`), unidade `infra/systemd/pdq.service` (`systemd --user`).
- Segredos: `~/.config/pdq/pdq.env` (0600) com `PDQ_BANCO_SENHA` e `PDQ_LLM_CHAVE`. O repositório traz só `infra/pdq.env.exemplo` sem valores.
- Cópia: `bin/pdq-backup` roda `docker compose exec -T banco pg_dump -Fc` para `~/.local/share/pdq/backups/pdq-AAAAMMDD-HHMMSS.dump` (pasta 0700). Mantém os 30 mais recentes. Timer diário às 21h com `Persistent=true` (roda ao ligar a estação se o horário passou). Rodar todo dia cobre a regra "pelo menos uma vez por dia em que houve gravação".
- `bin/pdq-backup` também roda antes da carga da migração.
- Verificação: `bin/pdq-backup verificar` sobe um Postgres 18 descartável, restaura o último arquivo, compara a contagem de todas as tabelas com o banco de uso e diz CONFERE ou DIVERGE. Recomendação: rodar uma vez por mês. Teste de integração faz cópia e restauração em contêiner.

## Consequências
- RNF-06 atendido na estação. Perda do disco perde banco e cópias juntos (pergunta ao Danillo em 07 sobre cópia externa).
- O gate e o uso dependem do Docker (lacuna a conferir na fatia base).
- Restaurar em produção: `pg_restore --clean` a partir de um arquivo escolhido, documentado no README pela fatia base.
