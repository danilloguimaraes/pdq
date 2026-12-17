# ADR-02 Interface em SPA React com TypeScript, servida pelo servidor

- **Situação:** proposta (revista no V4: Node 26 → Node 24 LTS)
- **Requisitos ligados:** RNF-02, RNF-07, RNF-09, UC-05, UC-06, UC-10, P-14, P-25

## Contexto
As telas de conferência (T-09, T-17) têm muito estado local antes de gravar: itens, escolhas, correções, partes de pagamento. Nada pode ir ao banco antes da confirmação (RN-26, RN-55). O usuário é um só, em navegador de desktop. A preferência inclui TypeScript. A estação tem Node 24 instalado.

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| SPA React 19 + TypeScript + Vite 8, arquivos estáticos servidos pelo Spring Boot | Estado de conferência no cliente, sem gravar. Tipagem forte. Um processo e uma porta só (127.0.0.1:8080). Playwright testa bem. | Duas bases de código. A API precisa de contratos explícitos. |
| HTML no servidor (Thymeleaf) + htmx | Uma linguagem só. Menos JavaScript. | Estado de conferência teria de ir para a sessão do servidor ou para o banco, o que conflita com "nada gravado" e com a expiração de sessão (P-14). Interações ricas (partes, candidatos) ficam trabalhosas. |
| Next.js em servidor próprio | Ecossistema React completo, rotas prontas. | Segundo servidor Node para manter e prender ao localhost. Renderização no servidor não traz ganho para um usuário local. |

Versão do Node:
| Alternativa | A favor | Contra |
|---|---|---|
| Node 24 LTS (já instalado) | Nada a instalar. LTS em manutenção desde 20/10/2026, com correções até 30/04/2028. Vite 8 pede Node 20.19+ ou 22.12+. Playwright aceita a última 22.x, 24.x ou 26.x. | Fim do suporte antes do Node 26; a troca precisa entrar no plano antes de abril de 2028. |
| Node 26 LTS | LTS ativa, suporte até 30/04/2029. | Exige instalar outra versão na estação sem ganho para o produto. Decisão anterior, revista a pedido do orquestrador no V4. |

## Decisão
SPA em React 19 com TypeScript, Vite 8, React Router e TanStack Query. O build (`frontend/dist`) é copiado para `backend/src/main/resources/static` e servido pelo Spring Boot, com rota de retorno para `index.html` nas rotas da SPA. Os componentes visuais seguem `06-ui.md`. O rascunho de conferência fica em `sessionStorage` (P-14).

Node 24 LTS no desenvolvimento e no gate: `.nvmrc` com `24`, `engines.node` `^24` no `package.json` raiz e `engine-strict=true` em `.npmrc`, para o `npm ci` falhar logo com outra linha do Node. As versões exatas das bibliotecas ficam fixadas no `package-lock.json` da fatia base.

## Consequências
- O arquivo base da SPA é público e não tem dado nenhum. Todo dado vem da API protegida (CA-04).
- Os tipos dos contratos ficam em `frontend/src/api/` e precisam acompanhar a tabela de contratos de 07.
- Conversão de "25,00" para centavos fica na SPA (`util/dinheiro.ts`), com teste de unidade.
- A troca para Node 26 deve ser feita antes de 30/04/2028. É mudança de `.nvmrc` e `engines`, mais uma rodada do gate.

Fontes:
- [Node.js releases](https://nodejs.org/about/releases/)
- [Node.js release schedule](https://github.com/nodejs/Release)
- [Vite, Getting Started](https://vite.dev/guide/)
- [Playwright, Installation](https://playwright.dev/docs/intro)
