# ADR-07 Autenticação, sessão e acesso só local

- **Situação:** proposta (revista na volta 3: fotos só com sessão e cabeçalhos de segurança)
- **Requisitos ligados:** RNF-01, RNF-02, RNF-03, RNF-19, RNF-20, UC-01, RN-01, RN-02, RN-03, CA-04, CA-05, P-14

## Contexto
Um usuário, numa estação. Senha só como hash (RNF-01). Toda rota exige sessão (RNF-02), inclusive o endereço de cada foto (RNF-20). Só conexões da própria estação (RNF-03). Conferências longas não podem perder o trabalho quando a sessão expira (P-14). O plano de testes precisa avançar o relógio para provar a expiração (CT-A006). Fotos e contatos não podem ir a serviço externo, nem por carregamento automático de recurso de fora (RNF-19).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Sessão em cookie com Spring Security, sessão na memória, expiração por inatividade medida pelo relógio da aplicação | Padrão do framework. CSRF e logout prontos. Expiração testável com relógio ajustável. `<img>` da mesma origem leva o cookie sem código a mais. | Reiniciar o servidor encerra a sessão (aceitável para um usuário). |
| Token JWT no navegador | Servidor sem estado. | Revogação no logout é difícil (CA-05). Token acessível por script aumenta risco. `<img>` não manda cabeçalho de autorização: fotos exigiriam URL assinada. |
| Sem login, confiando só no acesso local | Mais simples. | Contra N-01, RNF-02 e RNF-20. |

Hash:
| Alternativa | A favor | Contra |
|---|---|---|
| Argon2id | Recomendação atual para senhas; resistente a GPU. Pronto no Spring Security (com Bouncy Castle). | Uma dependência a mais. |
| bcrypt | Padrão do Spring, sem dependência extra. | Limite de 72 bytes, menos resistente que Argon2id. |

Cache das fotos:
| Alternativa | A favor | Contra |
|---|---|---|
| `Cache-Control: no-store`, como todo `/api` | Nada fica no disco do navegador depois do logout. Uma regra só (CA-05). | A foto é baixada de novo a cada tela (miniaturas de poucos KB, só na estação). |
| `private, max-age` com `ETag` | Menos tráfego. | Foto de terceiro fica no cache de disco do navegador depois do logout e da exclusão (contra RNF-18). |

## Decisão
- Spring Security 7. `POST /api/sessao` autentica e cria a sessão; `DELETE /api/sessao` invalida.
- Senha em Argon2id (`Argon2PasswordEncoder`, parâmetros padrão 5.8+). Mesma resposta 401 `credenciais_invalidas` para usuário inexistente, senha errada e inativo, com o mesmo custo de hash nos três casos.
- Usuário criado e senha trocada só por `bin/pdq usuario ...` (RN-03).
- Cookie `PDQSESSAO` `HttpOnly`, `SameSite=Strict`. CSRF com cookie `XSRF-TOKEN` e cabeçalho `X-XSRF-TOKEN`, também em `multipart/form-data`.
- Expiração por inatividade: 8 h (`PDQ_SESSAO_INATIVIDADE`). Um filtro guarda o último acesso na sessão e compara com o bean `Clock`; passou do limite, invalida e responde 401 `sessao_expirada`. O tempo limite do contêiner web fica maior que esse (9 h).
- Rascunho da conferência (P-14): a SPA guarda texto, itens e decisões de T-09/T-10 e T-17/T-18 em `sessionStorage`. Limpa ao confirmar, descartar e sair. Nunca guarda foto.
- Acesso local (RNF-03): `server.address=127.0.0.1`; Postgres publicado em `127.0.0.1:5434`; filtro de cabeçalho `Host` aceita só `localhost:8080` e `127.0.0.1:8080` (421 nos outros), contra DNS rebinding.
- Respostas `/api` com `Cache-Control: no-store` (CA-05), fotos incluídas.
- Fotos só por rotas `/api` (CT-API-42, CT-API-48), sob a mesma regra de sessão (RNF-20).
- Cabeçalhos em toda resposta: `Content-Security-Policy: default-src 'self'; img-src 'self' blob:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'`, `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff`. Nenhum recurso de fora é carregado; link externo só abre com clique do organizador (RNF-19).
- Catálogo de rotas (`contratos/catalogo-rotas.json`) e teste de integração que falha se existir rota registrada fora do catálogo ou rota protegida que responda sem sessão.

## Consequências
- Conferência de várias horas sem nenhuma chamada perde a sessão, mas não o trabalho: o rascunho volta depois do login.
- O rascunho fica no navegador da estação enquanto a aba estiver aberta. É limpo no logout.
- Com a sessão vencida, as fotos da tela deixam de carregar até o novo login.
- A CSP impede que uma dependência da SPA carregue fonte, imagem ou script de fora; qualquer recurso novo de fora exige decisão nova.
- Acesso de outra máquina fica impossível sem mudar configuração. Se um dia for preciso, é decisão nova (ADR que substitui este).
