# ADR-04 Serviço de LLM: Anthropic API, Claude Sonnet 5.5, saída em JSON Schema

- **Situação:** proposta (revista na volta 3: RNF-19, foto e contatos nunca vão ao provedor)
- **Requisitos ligados:** RNF-04, RNF-05, RNF-07, RNF-11, RNF-12, RNF-14, RNF-19, UC-05, UC-06, UC-10, P-19

## Contexto
A especificação exige um LLM para estruturar a lista colada e ler o extrato em PDF ou imagem de qualquer banco, sempre com conferência antes de gravar (N-08). O provedor e os cuidados com os dados devem ficar num ADR (RNF-04). A chave fica fora do código (RNF-05). Metas: 30 s por lista (RNF-11) e 2 min por extrato (RNF-12). Nos testes, o serviço precisa ser trocado por um dublê. Foto e contatos de jogador e de local nunca vão ao LLM nem a outro serviço externo (RNF-19).

## Alternativas
| Alternativa | A favor | Contra |
|---|---|---|
| Anthropic API, `claude-sonnet-5-5` | Lê PDF e imagem direto (PDF até 600 páginas, pedido até 128 MB). Saída em JSON Schema estável (`output_config.format`). SDK oficial em Java. Dados da API não usados para treino por padrão e apagados em até 30 dias, com exceções (violação de política, exigência legal). Preço de US$ 2 por milhão de tokens de entrada e US$ 10 de saída. Aposentadoria não antes de 28/09/2027. | Dados saem da estação para servidores do provedor. Custo por chamada (pequeno). Depende de internet. O raciocínio adaptativo não pode ser desligado neste modelo; latência controlada pelo `effort`. |
| Anthropic API, `claude-haiku-5-5` | Mais rápido e mais barato. | Menos preciso em extrato com layout complexo. Fica como troca por configuração se RNF-11 não for atingido. |
| Outro provedor comercial (OpenAI ou Google) | Leem PDF e imagem e têm saída estruturada. | Políticas de dados e preços atuais não verificados nesta pesquisa. Sem vantagem clara que justifique. |
| Modelo local (ex.: via Ollama) | Nenhum dado sai da estação. Sem custo por chamada. | Exige hardware com GPU não confirmado na estação. Qualidade de leitura de PDF e imagem incerta; PDF teria de virar imagem antes. Metas de tempo incertas. |

## Decisão
Anthropic API com `claude-sonnet-5-5`, pelo SDK `com.anthropic:anthropic-java` 2.x, atrás da porta `ServicoLlm` (C-09).

Como o pedido é montado:
- Lista: prompt de sistema fixo (`llm/lista-v1.md`) e uma mensagem do usuário só com o texto colado, sem alteração.
- Extrato: prompt fixo (`llm/extrato-v1.md`) e o arquivo como bloco `document` (PDF, base64) ou `image` (PNG, JPEG, WEBP, base64). Não usa a Files API.
- Saída em JSON Schema (`llm/*-v1.schema.json`), validada de novo no servidor.
- `effort` baixo por padrão (configurável). Limites: 60 s lista, 180 s extrato. Uma nova tentativa em 429, 5xx, 529 ou falha de conexão.

Cuidados com os dados (RNF-04, RNF-19):
- Vai ao provedor só o texto da lista ou o conteúdo do arquivo do extrato. Nunca cadastro, apelidos, foto, contatos, dados do local, cobranças, ids, senha ou chave. O casamento de nomes é local (ADR-06) e não lê contatos nem fotos.
- A porta `ServicoLlm` só recebe `String` (texto colado) ou `byte[]` do extrato; não existe método que aceite foto. Regra ArchUnit: `br.pdq.llm` não depende de `br.pdq.cadastro` nem de `br.pdq.imagens`, e só `br.pdq.llm.adaptador` usa cliente HTTP.
- O texto da lista pode ter telefone ou chave PIX no rodapé. Ele vai como está, porque é "o texto da lista" de RNF-04; o rodapé é descartado na resposta.
- Nenhum corpo de pedido ou resposta vai para o log.
- Feedback ao provedor (que estende a retenção) nunca é enviado.
- Chave em `PDQ_LLM_CHAVE`, lida de `~/.config/pdq/pdq.env` (RNF-05).

Regras que ficam no sistema, não no LLM (P-19): o LLM devolve o número como escrito ("01") e a natureza de cada lançamento (crédito, débito, indefinida). O sistema tira o zero à esquerda (RN-19), descarta o que não é crédito (RN-46) e converte o valor em centavos.

Dublês:
- Integração: WireMock no lugar de `https://api.anthropic.com` (`PDQ_LLM_URL_BASE`), exercitando o adaptador real e capturando o corpo enviado. O teste de RNF-19 grava contatos e fotos com valores únicos e confere que nenhum aparece no corpo.
- Aceitação: LLM falso C-16 (ADR-10).
- Execução com o provedor real separada do gate: `LlmAnthropicContratoRealIT` (`-Dpdq.llm.real=true`) e `npm run aceitacao:provedor-real -w e2e`, só com dados sintéticos ou autorizados.

## Consequências
- Sem internet ou sem chave, estruturar e ler falham com aviso; o resto do sistema funciona (RNF-07).
- Trocar de modelo é configuração (`PDQ_LLM_MODELO`). Trocar de provedor é um adaptador novo da mesma porta.
- Mudança de prompt muda a versão (`lista-v2`) e invalida a leitura guardada (ADR-05).
- O Danillo precisa criar a chave de API e aceitar o envio dos dados ao provedor.
