# ADR-09 Migração do Histórico por linha de comando: CSV de entrada, revisão em CSV e relatório em texto

- **Situação:** proposta
- **Requisitos ligados:** RNF-16, UC-15, UC-16, RN-64 a RN-72, N-22, N-23, N-24

## Contexto
A aba Histórico entra uma vez, por script, sem alterar a planilha (RN-64). O formato da exportação, do arquivo de revisão (S-02) e do relatório (S-04) ficou para a arquitetura (05-ux, Pendências). O organizador revisa a separação de nomes num editor de planilha. A exportação tem nomes de pessoas e fica fora do Git.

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
**Comandos** (CT-CLI-02 a CT-CLI-04): `bin/pdq migracao preparar`, `carregar`, `conferir`. Abrem a exportação só para leitura, calculam SHA-256 antes e depois e mostram os dois (CA-103). Preparar e carregar recusam banco com jogador, jogo, presença ou local (E1). Carga numa transação (RN-69).

**Exportação aceita:** CSV UTF-8 (com ou sem BOM), separador vírgula, como sai da exportação de uma aba:
- Linha 1: local de cada coluna de quinta.
- Linhas 2 a 4: ignoradas.
- Linha 5: data de cada quinta, `dd/mm/aaaa` ou `dd/mm/aa`.
- Colunas `POSICAO` e `JOGADORES` achadas pelo cabeçalho; colunas `POS`, `CLASSE`, `ID`, `Faltas` e total ignoradas.
- Linhas a partir da 6: um jogador por linha; células das quintas com X, F, "-" ou vazio, sem diferença de maiúsculas e espaços.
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
| `sinalizacao` | `convidante_nao_encontrado`, `gk_com_posicao_l` ou vazio | não |

Na carga, o convidante é resolvido por `convidante_linha`; se vazia e `convidante_nome` preenchido, pela chave de nome entre os nomes da revisão, e precisa dar exatamente um. Erros de E5 apontam a linha e o motivo: `convidante_inexistente`, `convidante_ambiguo`, `nome_vazio`, `linha_inexistente`, `linha_repetida`, `posicao_invalida`.

**Relatório de conferência (S-04):** texto UTF-8 em `conferencia-historico-<aaaammdd-hhmmss>.txt` e na saída do terminal:
```
CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO
Exportação: <caminho>  SHA-256: <hash>
Resultado: CONFERE | DIVERGE

Totais            Aba     Banco
Jogadores         145     145
Quintas           127     127
Presenças        2371    2371
Faltas             16      16

Divergências (só com DIVERGE)
Jogador <nome> (linha <n>), quinta dd/mm/aaaa: presenças aba 1, banco 0
Quinta dd/mm/aaaa: jogo a mais no banco | jogo faltando no banco
```
A comparação usa só as marcas X e F (RN-70, RN-71).

## Consequências
- Exportações sintéticas pequenas, no mesmo formato, ficam versionadas em `e2e/dados/historico/` e `backend/src/test/resources/historico/`.
- Se a exportação real tiver data em outro formato, a preparação para em E3 e o leitor é ajustado (lacuna em 07).
- Revisão e relatório têm nomes de pessoas e ficam fora do Git por padrão.
