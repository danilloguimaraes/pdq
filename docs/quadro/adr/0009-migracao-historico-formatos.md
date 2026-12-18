# ADR-09 Migração do Histórico por linha de comando: CSV de entrada, revisão em CSV e relatório em texto

- **Situação:** proposta (revista na volta 3: sem "quinta" fixa; a data vem da coluna)
- **Requisitos ligados:** RNF-16, UC-15, UC-16, RN-64 a RN-72, RN-75, N-22, N-23, N-24, N-35, INV-41

## Contexto
A aba Histórico entra uma vez, por script, sem alterar a planilha (RN-64). O formato da exportação, do arquivo de revisão (S-02) e do relatório (S-04) ficou para a arquitetura (05-ux, Pendências). O organizador revisa a separação de nomes num editor de planilha. A exportação tem nomes de pessoas e fica fora do Git. Na volta 3, nenhum dia da semana é fixo (RN-75): a data de cada jogo migrado é a da coluna, sem conferir dia da semana nem configuração de dias de jogo (RN-65), e a migração não cria configuração de dias de jogo (INV-41).

## Alternativas
Exportação:
| Alternativa | A favor | Contra |
|---|---|---|
| CSV da aba (exportação de uma aba só) | Texto simples, valores e não fórmulas, fácil de ler e de criar variantes sintéticas para teste. Hash estável. | Datas vêm como texto formatado; formato exato a confirmar. |
| XLSX | Datas com tipo. | Biblioteca pesada (Apache POI). Traz fórmulas e abas que não interessam. Variantes de teste mais difíceis. |

Revisão:
| Alternativa | A favor | Contra |
|---|---|---|
| CSV com separador `;`, UTF-8 com BOM | Abre direto em editor de planilha em pt-BR, inclusive com acento. Uma linha por jogador. | Edição pode trocar a codificação; validação na carga pega isso. |
| JSON ou YAML | Estruturado. | Ruim de editar para 145 linhas e de comparar lado a lado com o texto original. |

## Decisão
**Comandos** (CT-CLI-02 a CT-CLI-04): `bin/pdq migracao preparar`, `carregar`, `conferir`. Abrem a exportação só para leitura, calculam SHA-256 antes e depois e mostram os dois (CA-103). Preparar e carregar recusam banco com jogador, jogo, presença ou local (E1); configuração de valor ou de dias de jogo já criada não impede. Carga numa transação (RN-69). A carga não cria cobrança, pagamento nem configuração de dias de jogo.

**Exportação aceita:** CSV UTF-8 (com ou sem BOM), separador vírgula, como sai da exportação de uma aba:
- Linha 1: local de cada coluna de data.
- Linhas 2 a 4: ignoradas.
- Linha 5: data de cada coluna, `dd/mm/aaaa` ou `dd/mm/aa`. O dia da semana não é conferido. Data repetida na linha 5 para a preparação (E3), para validar a exportação; o sistema aceita vários jogos por data (RN-13), mas a aba tem uma coluna por jogo.
- Colunas `POSICAO` e `JOGADORES` achadas pelo cabeçalho; colunas `POS`, `CLASSE`, `ID`, `Faltas` e total ignoradas.
- Linhas a partir da 6: um jogador por linha; células das colunas de data com X, F, "-" ou vazio, sem diferença de maiúsculas e espaços.
- Caminho passado por `--exportacao`. Nos testes com a exportação real: `PDQ_HISTORICO_EXPORTACAO`, fora do repositório.

**Arquivo de revisão:** `revisao-historico-<aaaammdd-hhmmss>.csv`, `;`, UTF-8 com BOM, em `--saida` (padrão `~/.local/share/pdq/migracao/`). Colunas:
| Coluna | Conteúdo | Editável |
|---|---|---|
| `linha` | número da linha na exportação | não |
| `texto_original` | texto da coluna JOGADORES | não |
| `nome` | nome proposto | sim |
| `posicao` | `G`, `L` ou vazio | sim |
| `convidante_linha` | linha do convidante na exportação | sim |
| `convidante_nome` | nome proposto do convidante, para leitura | sim |
| `sinalizacao` | `convidante_nao_encontrado`, `convidante_ambiguo`, `separacao_a_confirmar` (texto com mais de uma parte e sem palavra de convite, como "DAVI - GREGORY"), `gk_com_posicao_l`, separados por vírgula, ou vazio | não |
| `origem` | de onde o jogador foi captado (RN-86): `Appito` quando o texto traz "APPITO" (a palavra sai do nome), senão vazio. Última coluna e opcional na leitura: arquivo sem ela vale como sem origem; vazio = sem origem | sim |

Na carga, o convidante é resolvido por `convidante_linha`; se vazia e `convidante_nome` preenchido, pela chave de nome entre os nomes da revisão, e precisa dar exatamente um. Erros de E5 apontam a linha e o motivo: `convidante_inexistente`, `convidante_ambiguo`, `nome_vazio`, `linha_inexistente`, `linha_repetida`, `posicao_invalida`, `origem_longa` (origem acima de 100 caracteres depois de aparar). A carga grava a origem aparada em `jogador.origem`.

**Jogos migrados:** origem `migracao`, situação `conferido`, `conta_nas_partidas` nulo (conta sempre no N, INV-49, INV-50), nunca partida avulsa (INV-48).

**Relatório de conferência (S-04):** texto UTF-8 em `conferencia-historico-<aaaammdd-hhmmss>.txt` e na saída do terminal:
```
CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO
Exportação: <caminho>  SHA-256: <hash>
Resultado: CONFERE | DIVERGE

Totais            Aba     Banco
Jogadores         145     145
Jogos             127     127
Presenças        2371    2371
Faltas             16      16

Divergências (só com DIVERGE)
Jogador <nome> (linha <n>), jogo de dd/mm/aaaa: presenças aba 1, banco 0
Jogo de dd/mm/aaaa: jogo a mais no banco | jogo faltando no banco
```
A comparação usa só as marcas X e F (RN-70, RN-71) e só os jogos de origem migração; jogos abertos pelo sistema numa data do Histórico não entram na conta.

## Consequências
- Exportações sintéticas pequenas, no mesmo formato, ficam versionadas em `e2e/dados/historico/` e `backend/src/test/resources/historico/`.
- Se a exportação real tiver data em outro formato, a preparação para em E3 e o leitor é ajustado (lacuna em 07).
- Revisão e relatório têm nomes de pessoas e ficam fora do Git por padrão.
- Depois da carga, o organizador cria a primeira configuração de dias de jogo (UC-07); até lá, todo jogo novo aparece como partida avulsa (RN-14) e o N conta só os jogos.
- S-01 a S-04 do protótipo e o plano de testes precisam trocar "Quintas" por "Jogos" (07, Pendências).
