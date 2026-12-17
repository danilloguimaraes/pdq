# ADR-11 Fotos de jogador e de local: bytea no Postgres, só versões derivadas, sem metadados

- **Situação:** proposta
- **Requisitos ligados:** RNF-06, RNF-17, RNF-18, RNF-19, RNF-20, UC-02, UC-03, RN-77, RN-80, INV-43, INV-46, N-33, N-34

## Contexto
O jogador ganha uma foto opcional e o local ganha uma galeria com legenda (N-33, N-34). Arquivo aceito: JPG, PNG ou WebP de até 5 MB (RN-77, RN-80). As fotos são dados pessoais de terceiros. Precisam: sair do armazenamento com toda cópia derivada quando apagadas (RNF-18), entrar na cópia de segurança (RNF-06), ser servidas só com sessão (RNF-20) e nunca ir a serviço externo (RNF-19). Foto de celular costuma trazer EXIF com localização (GPS), modelo do aparelho e data; nada disso é necessário (RNF-17). A tela usa a foto do jogador em 32 px e 96 px e a do local em destaque até 640 px de largura e em miniatura de 96 × 72 px (06-ui). O JDK lê e grava JPEG e PNG, mas não WebP.

## Alternativas
Onde guardar:
| Alternativa | A favor | Contra |
|---|---|---|
| `bytea` no Postgres, em tabelas próprias (`jogador_foto`, `local_foto`), exibição e miniatura na mesma linha | Igual ao extrato (ADR-03). Uma cópia de segurança cobre tudo e a verificação de restauração já existe (RNF-06). Apagar a linha apaga as duas versões; cascata leva tudo com o jogador ou o local (RNF-18). Gravação na mesma transação do resto (envio de várias fotos tudo ou nada, INV-46). Volume pequeno: cerca de 150 jogadores e poucos locais, centenas de KB por foto. | Banco e cópias crescem. Bytes apagados ficam no espaço livre do arquivo do banco até serem reaproveitados (`VACUUM`). |
| Pasta no disco (`~/.local/share/pdq/fotos/`), caminho no banco | Banco menor. Servir arquivo é simples. | Duas coisas para copiar e restaurar juntas. Risco de arquivo órfão ou faltando quando a transação falha depois de gravar o arquivo. Exclusão em dois lugares. |
| Large Objects do Postgres | Leitura em partes. | API própria, objeto órfão quando a linha é apagada sem `lo_unlink`. Sem ganho para arquivos de poucos KB. |

Como tratar a imagem:
| Alternativa | A favor | Contra |
|---|---|---|
| Decodificar e recodificar em Java (ImageIO do JDK + TwelveMonkeys `imageio-jpeg` e `imageio-webp` para leitura + `metadata-extractor` para a orientação), guardando só exibição e miniatura | Recodificar descarta todo metadado (EXIF, GPS, XMP, ICC de câmera) sem depender de lista de campos. Prova que o arquivo é imagem legível. Java puro, entra pelo Maven, sem binário novo na estação. | WebP não é gravado (TwelveMonkeys só lê): saída em JPEG ou PNG. Recodificar perde um pouco de qualidade. CPU por envio (pequena). |
| Programa externo (libvips ou ImageMagick) chamado pelo servidor | Rápido, grava WebP. | Binário a instalar e manter na estação, fora do gate atual. Superfície de ataque maior ao decodificar arquivo de fora. |
| Guardar o original e só cortar os blocos de metadados (APP1 do JPEG, `eXIf`/`tEXt` do PNG, `EXIF`/`XMP` do WebP) | Sem perda de qualidade. | Um parser por formato; esquecer um bloco vaza dado. Não prova que a imagem decodifica. Miniatura precisa ser gerada de qualquer jeito. |
| Recodificar no navegador (canvas) antes de enviar | Tira o processamento do servidor. | O servidor não pode confiar no que chega: teria de validar e limpar de novo. |

## Decisão
- **Armazenamento:** `bytea` no Postgres. `jogador_foto` (uma por jogador, `unique(jogador_id)`, `on delete cascade`) e `local_foto` (várias por local, ordem por id, `on delete cascade`). Cada linha guarda `exibicao`, `miniatura`, os tipos (`image/jpeg` ou `image/png`), largura e altura. O arquivo enviado nunca é gravado.
- **Entrada (C-18 `ProcessadorDeImagens`), nesta ordem, antes de abrir a transação:**
  1. Tamanho: vazio → `arquivo_vazio`; acima de 5 MB → 413 `arquivo_grande`.
  2. Tipo pelos bytes iniciais: JPEG (`FF D8 FF`), PNG (`89 50 4E 47 0D 0A 1A 0A`), WebP (`RIFF` + `WEBP` nos bytes 8 a 11). Outro → 415 `tipo_nao_aceito`. A extensão e o tipo informado pelo navegador são ignorados.
  3. Dimensões lidas do cabeçalho pelo leitor do formato detectado (escolhido de forma explícita, nunca por descoberta automática). Acima de 50 milhões de pixels → 422 `imagem_dimensoes_excedidas`.
  4. Orientação EXIF lida com `metadata-extractor` (só a etiqueta de orientação).
  5. Decodificação com subamostragem (`ImageReadParam.setSourceSubsampling`) para que a imagem decodificada tenha no máximo o dobro do lado alvo, limitando memória. Falha → 422 `imagem_ilegivel`. WebP animado: só o primeiro quadro.
  6. Rotação ou espelhamento conforme a orientação; depois a orientação é descartada com o resto dos metadados.
  7. Saída: **exibição** com lado maior até 1.280 px (sem ampliar); **miniatura** com corte central: jogador 192 × 192 (32 e 96 px em tela de alta densidade), local 192 × 144 (96 × 72 em alta densidade). Imagem com canal de transparência sai em PNG; as demais em JPEG, qualidade 0,85. Gravação sem metadado nenhum (sem EXIF, XMP nem comentário).
- **Envio:** `multipart/form-data`. `file-size-threshold` acima do maior arquivo aceito (11 MB), para que nenhuma parte vá para arquivo temporário em disco. Local: até 10 arquivos por envio, pedido até 52 MB; todos processados antes, uma transação insere todos.
- **Servir:** só `GET /api/jogadores/{id}/foto` e `GET /api/locais/{id}/fotos/{fotoId}`, com sessão (RNF-20), `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, `Content-Disposition: inline`, parâmetro `tamanho=exibicao|miniatura`. A URL leva `v={id da linha}` para trocar a imagem na tela depois de troca de foto.
- **Excluir (RNF-18):** remover a foto apaga a linha (exibição e miniatura juntas). Excluir jogador ou local apaga as fotos por cascata. Não existe outra cópia no servidor: sem original, sem arquivo temporário, sem cache de disco no navegador (`no-store`), sem log de conteúdo.
- **Cópia (RNF-06):** fotos entram no `pg_dump`. `bin/pdq-backup verificar` compara, além das contagens, um `md5` agregado das fotos (ADR-08). Cópias com mais de 30 dias são apagadas (ADR-08).
- **Fora do repositório (RNF-20):** `.gitignore` de `*.jpg`, `*.jpeg`, `*.png`, `*.webp`, salvo as pastas de imagens sintéticas de teste.
- **Bibliotecas:** TwelveMonkeys `imageio-jpeg` e `imageio-webp` 3.15.x e `com.drewnoakes:metadata-extractor` 2.22.x (versão exata conferida pela fatia base).

## Consequências
- O que o organizador vê é a versão recodificada (até 1.280 px). O arquivo original não pode ser baixado de volta.
- WebP enviado volta como JPEG ou PNG. Não há perda de função; o tamanho guardado pode ser um pouco maior.
- A exclusão é imediata para a aplicação e para as cópias novas. Os bytes podem continuar no espaço livre dos arquivos do Postgres até o `VACUUM` automático reaproveitá-lo, e nas cópias antigas até 30 dias. Os dois ficam só no disco da estação (registrado em 07, RNF-18).
- Processar 10 fotos de 5 MB leva alguns segundos de CPU num envio; a tela mostra "enviando" (06-ui).
- Os papéis 9 a 11 testam a limpeza de metadados com imagem sintética que tem GPS no EXIF: `metadata-extractor` acha GPS na entrada e nenhum diretório EXIF na saída.
