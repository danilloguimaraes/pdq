# ADR-05 Leitura do extrato assíncrona, com guarda da leitura e situação calculada

- **Situação:** proposta
- **Requisitos ligados:** RNF-07, RNF-10, RNF-12, RNF-15, UC-10, INV-31, INV-34, P-13, P-15

## Contexto
A leitura de um extrato pode levar até 2 minutos. T-16 mostra a situação "Lendo" na lista de arquivos, então a leitura precisa continuar mesmo se o organizador sair de T-17. P-13 pergunta se a leitura fica guardada quando a conferência é abandonada. P-15 pede que as situações do arquivo venham do domínio. A identidade da entrada (RN-48) depende de o mesmo arquivo ser lido do mesmo jeito (P-08).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Leitura síncrona na requisição, sem guarda (premissa da UX) | Simples. Nada guardado além do arquivo. | Requisição de até 3 min. Sair da tela perde a leitura. Reabrir chama o serviço de novo (custo e espera). Duas leituras do mesmo arquivo podem diferir, o que ameaça CA-69. O dado lido precisaria vir do cliente na confirmação. |
| Leitura assíncrona com guarda por conteúdo do arquivo | "Lendo" real em T-16. Reabrir é imediato. Mesmo arquivo dá a mesma leitura (estabiliza RN-48). O dado lido gravado vem do servidor (INV-34). | Mais uma tabela técnica. Precisa tratar leitura interrompida por parada do servidor. |
| Fila externa (ex.: mensageria) | Robusta para muito volume. | Desproporcional para um usuário e poucos arquivos por mês. |

## Decisão
- `POST /api/extratos` guarda o arquivo (`extrato_arquivo`, por SHA-256) e o `extrato`, responde 202 e dispara a leitura numa thread virtual.
- A leitura grava uma linha em `leitura_extrato` (`lendo` → `concluida` com o resultado em `jsonb`, ou `falhou` com o código). Se já existe leitura `concluida` para o mesmo SHA-256 e a mesma versão de prompt, ela é reaproveitada sem chamar o serviço.
- A guarda é técnica: não cria entrada, pagamento nem apelido. Entradas só nascem na confirmação (RN-55).
- T-17 consulta `GET /api/extratos/{id}/conferencia` a cada 2 s enquanto a resposta for 202.
- Na subida do servidor, leitura `lendo` mais antiga que o limite vira `falhou`.
- Situação do arquivo, calculada nesta ordem:
  1. "Lendo": há leitura `lendo` para o arquivo.
  2. "Leitura falhou": a última tentativa falhou e não há leitura `concluida`.
  3. "Não conferido": há leitura `concluida` com pelo menos uma entrada nova pela contagem de RN-48 (contra o que está gravado agora).
  4. "Com pendentes": há entrada gravada deste extrato na situação pendente.
  5. "Conciliado": o resto (inclusive sem crédito e só com já importadas).
- "Ler de novo" (`POST /api/extratos/{id}/leitura`) só vale sem leitura `concluida`.

## Consequências
- P-13 resolvida: a leitura fica guardada. Abandonar a conferência (A7) mantém arquivo e leitura; nenhuma entrada é gravada.
- Reenviar o mesmo arquivo (CA-69) não chama o serviço e dá exatamente a mesma identidade.
- INV-39 do domínio precisa citar a leitura guardada (pendência para o passo 4).
- Mudar o prompt exige nova versão; leituras antigas continuam válidas para os extratos já confirmados, porque as entradas gravadas guardam o dado lido.
