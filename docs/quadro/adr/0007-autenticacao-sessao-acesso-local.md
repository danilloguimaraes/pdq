# ADR-07 Autenticação, sessão e acesso só local

- **Situação:** proposta
- **Requisitos ligados:** RNF-01, RNF-02, RNF-03, UC-01, RN-01, RN-02, RN-03, CA-04, CA-05, P-14

## Contexto
Um usuário, numa estação. Senha só como hash (RNF-01). Toda rota exige sessão (RNF-02). Só conexões da própria estação (RNF-03). Conferências longas não podem perder o trabalho quando a sessão expira (P-14). O plano de testes precisa avançar o relógio para provar a expiração (CT-A006).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Sessão em cookie com Spring Security, sessão na memória, expiração por inatividade medida pelo relógio da aplicação | Padrão do framework. CSRF e logout prontos. Expiração testável com relógio ajustável. | Reiniciar o servidor encerra a sessão (aceitável para um usuário). |
| Token JWT no navegador | Servidor sem estado. | Revogação no logout é difícil (CA-05). Token acessível por script aumenta risco. Sem ganho para um usuário. |
| Sem login, confiando só no acesso local | Mais simples. | Contra N-01 e RNF-02. |

Hash:
| Alternativa | A favor | Contra |
|---|---|---|
| Argon2id | Recomendação atual para senhas; resistente a GPU. Pronto no Spring Security (com Bouncy Castle). | Uma dependência a mais. |
| bcrypt | Padrão do Spring, sem dependência extra. | Limite de 72 bytes, menos resistente que Argon2id. |

## Decisão
- Spring Security 7. `POST /api/sessao` autentica e cria a sessão; `DELETE /api/sessao` invalida.
- Senha em Argon2id (`Argon2PasswordEncoder`, parâmetros padrão 5.8+). Mesma resposta 401 `credenciais_invalidas` para usuário inexistente, senha errada e inativo, com o mesmo custo de hash nos três casos.
- Usuário criado e senha trocada só por `bin/pdq usuario ...` (RN-03).
- Cookie `PDQSESSAO` `HttpOnly`, `SameSite=Strict`. CSRF com cookie `XSRF-TOKEN` e cabeçalho `X-XSRF-TOKEN`.
- Expiração por inatividade: 8 h (`PDQ_SESSAO_INATIVIDADE`). Um filtro guarda o último acesso na sessão e compara com o bean `Clock`; passou do limite, invalida e responde 401 `sessao_expirada`. O tempo limite do contêiner web fica maior que esse (9 h), para não cortar antes.
- Rascunho da conferência (P-14): a SPA guarda texto, itens e decisões de T-09/T-10 e T-17/T-18 em `sessionStorage`, por jogo ou extrato. Depois de entrar de novo, volta à tela pedida e restaura. Limpa ao confirmar, descartar e sair.
- Acesso local (RNF-03): `server.address=127.0.0.1`; Postgres publicado em `127.0.0.1:5433`; filtro de cabeçalho `Host` aceita só `localhost:8080` e `127.0.0.1:8080` (421 nos outros), contra DNS rebinding.
- Respostas `/api` com `Cache-Control: no-store` (CA-05).
- Catálogo de rotas (`contratos/catalogo-rotas.json`) e teste de integração que falha se existir rota registrada fora do catálogo ou rota protegida que responda sem sessão.

## Consequências
- Conferência de várias horas sem nenhuma chamada perde a sessão, mas não o trabalho: o rascunho volta depois do login.
- O rascunho fica no navegador da estação enquanto a aba estiver aberta. É limpo no logout.
- Acesso de outra máquina fica impossível sem mudar configuração. Se um dia for preciso, é decisão nova (ADR que substitui este).
