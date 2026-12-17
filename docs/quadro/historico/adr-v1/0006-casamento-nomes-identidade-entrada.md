# ADR-06 Chave de nome, critério de semelhança e identidade da entrada do extrato

- **Situação:** proposta
- **Requisitos ligados:** RNF-04, RNF-10, UC-02, UC-03, UC-05, UC-10, UC-15, RN-09, RN-20, RN-24, RN-48, RN-49, RN-53, CA-24, CA-29, CA-107, P-08, P-19

## Contexto
RN-09 manda ignorar maiúsculas, acentos e espaços. RN-20 deixa para a arquitetura o critério de "dúvida" sem igualdade. CA-29 traz nome com asterisco e emoji ("*NAALDI* 🔥", P-19). RN-48 reconhece entrada repetida por data, valor, pagador e descrição, mas o LLM pode ler a mesma entrada com pontuação diferente (P-08). O casamento poderia usar o LLM, mas isso mandaria o cadastro para fora (RNF-04).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Casamento local, determinístico, em Java | Nenhum dado do cadastro sai da estação. Testável. Rápido (centenas de nomes). | Critério de semelhança é heurístico. |
| Casamento pelo LLM, mandando a lista de jogadores | Entende apelidos e erros de digitação. | Envia o cadastro ao provedor (contra RNF-04). Resultado varia entre chamadas. |
| Semelhança no banco (`pg_trgm`, `unaccent`) | Menos código Java. | Normalização dividida entre banco e Java; migração e testes de unidade ficariam dependentes do banco. |

## Decisão
**Chave de nome** (`ChaveDeNome`, usada em nome, apelido, local e pagador):
1. Normalização Unicode NFKD (letras estilizadas, como negrito Unicode, viram letras comuns).
2. Remove marcas de acento.
3. Remove emoji e símbolos (categorias Unicode So, Sk, Cs, Co, Cf) e as marcas `*`, `_`, `~` e crase.
4. Minúsculas (`Locale.ROOT`).
5. Tira espaços das pontas e troca sequências de espaço por um só.
Outras pontuações (hífen, parênteses) ficam, para manter RN-09 e CA-107. Resultado: "*NAALDI* 🔥" e "Naaldi" têm a mesma chave.

**Classificação (RN-20)**, contra nome e apelidos de jogadores ativos e inativos:
- Reconhecido: chave igual à de exatamente um jogador.
- Dúvida: chave igual à de mais de um jogador; ou nenhuma igual, mas há candidatos semelhantes.
- Semelhante quando qualquer um vale entre a chave do item e a chave de um nome ou apelido:
  - todas as palavras da chave mais curta estão na mais longa (ex.: "bruno" e "bruno silva");
  - Jaro-Winkler ≥ 0,90;
  - distância de Levenshtein ≤ 1 para chave de até 5 letras, ≤ 2 acima disso (ex.: "naldi" e "naaldi").
- Até 5 candidatos, do mais parecido ao menos. Implementação com Apache Commons Text.
- Novo: nenhum candidato.

**Convidante sugerido (RN-24):** o sistema procura na anotação trechos de uma a três palavras cuja chave seja igual à de exatamente um jogador. Um só achado vira sugestão. Nenhum ou mais de um: sem sugestão.

**Jogador pagador (RN-49):** igualdade de chave entre o pagador e nome ou apelidos. Sem semelhança, como diz RN-49.

**Identidade da entrada (RN-48, P-08):**
- `identidade_chave` = SHA-256 de `data ISO | valor em centavos | chave do pagador sem pontuação | chave da descrição sem pontuação`, sempre do dado lido.
- "Sem pontuação" remove tudo que não for letra, dígito ou espaço, depois junta os espaços.
- Para cada identidade, as primeiras `n` ocorrências do arquivo (n = já gravadas) aparecem como "já importada"; as demais são novas e recebem `ocorrencia` n+1, n+2...
- `unique(identidade_chave, ocorrencia)` no banco.
- O mesmo arquivo usa a mesma leitura guardada (ADR-05), então reenvio não varia.
- Risco que sobra: arquivos diferentes com o mesmo lançamento lido de forma diferente além da normalização. A conferência marca `possivelRepeticao` quando já existe entrada gravada com mesma data e mesmo valor e pagador semelhante pelo critério acima. É só aviso; o organizador decide (ignorar ou deixar pendente).

## Consequências
- RN-09 fica mais ampla (emoji e marcas). Vale também para apelido repetido e local repetido. Pendência para o passo 4 registrar.
- Os testes de unidade fixam exemplos de cada regra (CA-08, CA-13, CA-24, CA-29, CA-107, "naldi").
- A migração usa a mesma chave, então o texto original vira apelido que casa na lista colada (CA-107).
