# ADR-02 Interface em SPA React com TypeScript, servida pelo servidor

- **Situação:** proposta
- **Requisitos ligados:** RNF-02, RNF-07, RNF-09, UC-05, UC-06, UC-10, P-14

## Contexto
As telas de conferência (T-09, T-17) têm muito estado local antes de gravar: itens, escolhas, correções, partes de pagamento. Nada pode ir ao banco antes da confirmação (RN-26, RN-55). O usuário é um só, em navegador de desktop. A preferência inclui TypeScript.

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| SPA React 19 + TypeScript + Vite 8, arquivos estáticos servidos pelo Spring Boot | Estado de conferência no cliente, sem gravar. Tipagem forte. Um processo e uma porta só (127.0.0.1:8080). Playwright testa bem. | Duas bases de código. A API precisa de contratos explícitos. |
| HTML no servidor (Thymeleaf) + htmx | Uma linguagem só. Menos JavaScript. | Estado de conferência teria de ir para a sessão do servidor ou para o banco, o que conflita com "nada gravado" e com a expiração de sessão (P-14). Interações ricas (partes, candidatos) ficam trabalhosas. |
| Next.js em servidor próprio | Ecossistema React completo, rotas prontas. | Segundo servidor Node para manter e prender ao localhost. Renderização no servidor não traz ganho para um usuário local. |

## Decisão
SPA em React 19 com TypeScript, Vite 8, React Router e TanStack Query. O build (`frontend/dist`) é copiado para `backend/src/main/resources/static` e servido pelo Spring Boot, com rota de retorno para `index.html` nas rotas da SPA. Os componentes visuais seguem `06-ui.md`. O rascunho de conferência fica em `sessionStorage` (P-14). Node 26 LTS no desenvolvimento e no gate. As versões exatas ficam fixadas no `package-lock.json` da fatia base.

## Consequências
- O arquivo base da SPA é público e não tem dado nenhum. Todo dado vem da API protegida (CA-04).
- Os tipos dos contratos ficam em `frontend/src/api/` e precisam acompanhar a tabela de contratos de 07.
- Conversão de "25,00" para centavos fica na SPA (`util/dinheiro.ts`), com teste de unidade.
