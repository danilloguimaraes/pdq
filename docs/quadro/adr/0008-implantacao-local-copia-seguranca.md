# ADR-08 Implantação na estação e cópia de segurança do Postgres

- **Situação:** proposta (revista na volta 3: fotos na cópia, retenção de 30 dias por idade)
- **Requisitos ligados:** RNF-03, RNF-05, RNF-06, RNF-15, RNF-18, RNF-20

## Contexto
O sistema roda numa estação Linux, para um usuário. Precisa de Postgres, de segredos fora do Git (RNF-05) e de cópia diária com restauração testada (RNF-06), que inclua as fotos (RNF-06, RNF-20). Os arquivos de extrato e as fotos estão no banco (ADR-03, ADR-11). A exclusão de foto e contatos tem de chegar às cópias num prazo definido (RNF-18; premissa de 02: até 30 dias). A estação pode ficar dias desligada.

## Alternativas
Banco:
| Alternativa | A favor | Contra |
|---|---|---|
| Postgres 18 em contêiner (Docker Compose), porta só em 127.0.0.1 | Versão fixa, igual à dos testes. Fácil de recriar. Mesmo Docker serve ao Testcontainers. | Depende do Docker ativo. |
| Postgres instalado no sistema | Sem Docker. | Versão depende da distribuição. Diferente do ambiente de teste. |

Cópia:
| Alternativa | A favor | Contra |
|---|---|---|
| `pg_dump -Fc` diário por `systemd --user` timer, com verificação por restauração | Simples, consistente, restaura em qualquer Postgres 18. Leva extratos e fotos. | Perde o que foi feito depois da última cópia (até um dia). |
| Arquivamento contínuo de WAL (recuperação a um ponto no tempo) | Perda quase zero. | Complexo demais. Guarda cada alteração, o que dificulta garantir o prazo de exclusão de foto. |
| Cópia do volume Docker | Rápida. | Exige parar o banco para ser consistente. |

Retenção:
| Alternativa | A favor | Contra |
|---|---|---|
| Por idade: apagar cópias com mais de 30 dias, só depois de uma cópia nova bem-sucedida | Prazo de RNF-18 garantido mesmo com a estação desligada por dias. Sempre há pelo menos a cópia nova. | Com a rotina falhando por muitos dias seguidos, as antigas ficam além do prazo até a próxima cópia boa (aparece no log e na verificação). |
| Por quantidade: manter as 30 mais recentes | Simples. | Com a estação desligada em parte dos dias, 30 arquivos cobrem mais de 30 dias e a foto apagada continua nas cópias além do prazo. |

## Decisão
- `infra/compose.yml`: serviço `banco`, `postgres:18`, volume `pdq-dados`, `127.0.0.1:5433:5432`, `restart: unless-stopped`, `env_file: ~/.config/pdq/pdq.env`.
- Aplicação: `bin/pdq servidor` (perfil `uso`), unidade `infra/systemd/pdq.service` (`systemd --user`).
- Segredos: `~/.config/pdq/pdq.env` (0600) com `PDQ_BANCO_SENHA` e `PDQ_LLM_CHAVE`. O repositório traz só `infra/pdq.env.exemplo` sem valores.
- Cópia: `bin/pdq-backup` roda `docker compose exec -T banco pg_dump -Fc` para `~/.local/share/pdq/backups/pdq-AAAAMMDD-HHMMSS.dump` (pasta 0700). Timer diário às 21h com `Persistent=true`.
- Retenção (RNF-18): prazo final de 30 dias (`PDQ_BACKUP_RETENCAO_DIAS`, padrão 30). Depois de cada cópia bem-sucedida, a rotina apaga os `.dump` cuja data no nome é anterior a hoje menos 30 dias. Se a cópia falha, não apaga nada e sai com 1. Vale também para a cópia feita antes da carga da migração.
- `bin/pdq-backup` também roda antes da carga da migração.
- Verificação: `bin/pdq-backup verificar` sobe um Postgres 18 descartável, restaura o último arquivo, compara a contagem de todas as tabelas com o banco de uso e um `md5` agregado das fotos (`md5(string_agg(md5(exibicao) || md5(miniatura), '' order by id))` em `jogador_foto` e em `local_foto`), e diz CONFERE ou DIVERGE. Recomendação: rodar uma vez por mês. Teste de integração faz cópia e restauração em contêiner, com fotos, e testa a retenção com arquivos datados.

## Consequências
- RNF-06 atendido na estação, com as fotos. Perda do disco perde banco e cópias juntos (cópia externa fica para decisão futura do Danillo; P-24: backup só local por ora).
- Foto ou contato apagados somem das cópias em até 30 dias, contados da cópia mais antiga que ainda os tinha.
- O gate e o uso dependem do Docker (lacuna a conferir na fatia base).
- Restaurar em produção: `pg_restore --clean` a partir de um arquivo escolhido, documentado no README pela fatia base. Restaurar uma cópia antiga traz de volta fotos e contatos apagados depois dela; o README avisa.
