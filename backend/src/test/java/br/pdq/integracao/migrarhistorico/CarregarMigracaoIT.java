package br.pdq.integracao.migrarhistorico;

import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.FALTAS;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGADORES;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGOS;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGOS_BORA_BOLA;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGOS_FAIR_PLAY;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_BELTRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_JOGADOR_TESTE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_SICRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_ZE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LOCAIS;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.PRESENTES;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.migrarhistorico.LinhaDeComandoMigracao.Execucao;
import br.pdq.integracao.migrarhistorico.RevisaoCsv.Linha;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CT-CLI-03 Carregar migração (UC-15 passos 5 a 7, A2, E1, E5, E6; RN-65 a RN-69; INV-14, INV-41; CA-100, CA-101,
 * CA-102, CA-104, CA-106, CA-108; ADR-09): {@code pdq migracao carregar --exportacao <csv> --revisao <csv> --saida
 * <pasta>}. Saídas: 0 carga feita (imprime S-03 e roda CT-CLI-04); 2 revisão inválida; 3 banco não vazio; 4 arquivo
 * ilegível; 5 erro na gravação. Uma transação.
 */
class CarregarMigracaoIT extends MigracaoHistoricoBase {

    private static final String NADA_GRAVADO = "Nada foi gravado.";
    private static final String SO_BANCO_VAZIO = "A migração só roda em banco vazio.";
    private static final List<String> TABELAS_DA_CARGA =
            List.of("local", "jogador", "jogador_apelido", "jogo", "presenca");

    @Test
    @DisplayName("CT-I103 carga grava locais, jogadores, jogos e presenças da aba, sem cobrança nem dias de jogo")
    void ctI103CarregarGravaTudo() {
        Path exportacao = ExportacaoSintetica.base().gravar(pasta.resolve("exportacao.csv"));
        // ADR-09: o organizador preencheu a origem do Zé na coluna opcional origem (aparada na carga).
        Path revisao = RevisaoCsv.gravar(
                RevisaoCsv.alterar(RevisaoCsv.aprovadaDaBase(), LINHA_ZE, l -> l.comOrigem(" Appito ")),
                pasta.resolve("revisao.csv"));
        String hashAntes = sha256(exportacao);
        // ADR-09: configuração de valor já criada não impede a carga.
        inserirConfiguracaoAvulso();

        Execucao execucao = carregar(exportacao, revisao);

        assertThat(execucao.saida()).as(execucao.terminal()).isZero();
        assertThat(sha256(exportacao)).as("RN-64: exportação sem alteração").isEqualTo(hashAntes);

        // CA-100 (contagens da base sintética): jogadores avulsos e ativos, jogos, presenças, faltas.
        assertThat(contar("select count(*) from jogador")).isEqualTo(JOGADORES);
        assertThat(contar("select count(*) from jogador where tipo = 'avulso' and ativo"))
                .isEqualTo(JOGADORES);
        assertThat(jdbc.sql("select nome from jogador where origem = 'Appito'")
                        .query(String.class)
                        .list())
                .as("origem da revisão gravada só no jogador que a tem")
                .containsExactly("Zé");
        assertThat(contar("select count(*) from jogo")).isEqualTo(JOGOS);
        assertThat(contar("select count(*) from presenca where situacao = 'presente'"))
                .isEqualTo(PRESENTES);
        assertThat(contar("select count(*) from presenca where situacao = 'falta'"))
                .isEqualTo(FALTAS);
        assertThat(contar("select count(*) from presenca")).isEqualTo(PRESENTES + FALTAS);

        // RN-66, INV-41: nenhuma cobrança, pagamento ou configuração de dias de jogo; configuração de valor intacta.
        assertThat(contar("select count(*) from cobranca")).isZero();
        assertThat(contar("select count(*) from pagamento")).isZero();
        assertThat(contar("select count(*) from configuracao_dias_jogo")).isZero();
        assertThat(contar("select count(*) from configuracao_valor")).isEqualTo(1);

        // Jogos migrados: origem migracao, conferido, sem marcação, sem texto de lista (RN-66, INV-49).
        assertThat(contar("select count(*) from jogo where origem = 'migracao' and situacao = 'conferido'"
                        + " and conta_nas_partidas is null"))
                .isEqualTo(JOGOS);
        assertThat(contar("select count(*) from versao_lista")).isZero();
        List<LocalDate> datas = jdbc.sql("select data from jogo order by data")
                .query(LocalDate.class)
                .list();
        assertThat(datas)
                .as("RN-65: data da coluna, sem conferir o dia da semana (19/08/2025 é terça-feira);"
                        + " RN-66: coluna vazia de 28/08/2025 não vira jogo")
                .containsExactly(
                        LocalDate.of(2023, 2, 23),
                        LocalDate.of(2023, 3, 2),
                        LocalDate.of(2025, 5, 15),
                        LocalDate.of(2025, 8, 14),
                        LocalDate.of(2025, 8, 19),
                        LocalDate.of(2025, 8, 21));

        // CA-101 (base sintética): "Bora bola" e "Bora Bola" são um só local (RN-65, RN-09).
        assertThat(contar("select count(*) from local")).isEqualTo(LOCAIS);
        assertThat(contar("select count(*) from jogo j join local l on l.id = j.local_id where l.nome = 'Fair Play'"))
                .isEqualTo(JOGOS_FAIR_PLAY);
        assertThat(contar("select count(*) from jogo j join local l on l.id = j.local_id"
                        + " where lower(l.nome) = 'bora bola'"))
                .isEqualTo(JOGOS_BORA_BOLA);

        // RN-68, INV-14: presenças migradas sem seção, número, nome como escrito e anotação.
        assertThat(contar("select count(*) from presenca where secao is null and numero is null"
                        + " and nome_como_escrito is null and anotacao is null"))
                .isEqualTo(PRESENTES + FALTAS);
        assertThat(situacaoDe("Beltrano", "2025-08-21")).isEqualTo("falta");
        assertThat(situacaoDe("Zé", "2025-08-21")).as("marca \" x \" vale X").isEqualTo("presente");
        assertThat(situacaoDe("Neto", "2023-02-23")).as("marca \"f\" vale F").isEqualTo("falta");
        assertThat(contar("select count(*) from presenca p join jogador j on j.id = p.jogador_id"
                        + " join jogo g on g.id = p.jogo_id where j.nome = 'Beltrano' and g.data = date '2023-03-02'"))
                .as("\"-\" não gera registro")
                .isZero();

        // RN-67: nomes da revisão, posição da revisão, texto original como apelido de origem migracao.
        assertThat(jdbc.sql("select nome from jogador order by nome")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("Fulano", "Beltrano", "Sicrano", "Jogador Teste", "Goleirão", "Neto", "Zé");
        assertThat(posicaoDe("Fulano")).isEqualTo("goleiro");
        assertThat(posicaoDe("Goleirão")).isEqualTo("goleiro");
        assertThat(posicaoDe("Beltrano")).isEqualTo("linha");
        assertThat(posicaoDe("Zé")).isNull();
        assertThat(contar("select count(*) from jogador_apelido")).isEqualTo(JOGADORES);
        assertThat(contar("select count(*) from jogador_apelido where origem = 'migracao'"))
                .isEqualTo(JOGADORES);
        Map<String, String> apelidos = new LinkedHashMap<>();
        jdbc.sql("select j.nome, a.texto from jogador_apelido a join jogador j on j.id = a.jogador_id")
                .query((rs, n) -> apelidos.put(rs.getString(1), rs.getString(2)))
                .list();
        assertThat(apelidos)
                .containsEntry("Fulano", ExportacaoSintetica.FULANO)
                .containsEntry("Sicrano", ExportacaoSintetica.SICRANO)
                .containsEntry("Goleirão", ExportacaoSintetica.GOLEIRAO)
                .containsEntry("Neto", ExportacaoSintetica.NETO)
                .containsEntry("Zé", ExportacaoSintetica.ZE);

        // Convidante por convidante_linha (Fulano) e, sem ela, por convidante_nome (Sicrano); Neto sem convidante.
        assertThat(convidanteDe("Fulano")).isEqualTo("Beltrano");
        assertThat(convidanteDe("Sicrano")).isEqualTo("Beltrano");
        assertThat(convidanteDe("Neto")).isNull();
        assertThat(convidanteDe("Beltrano")).isNull();

        // S-03: resumo e lembrete dos dias de jogo; em seguida a conferência (CT-CLI-04).
        assertThat(execucao.terminal())
                .contains("Carga concluída")
                .contains(JOGADORES + " jogadores")
                .contains(JOGOS + " jogos")
                .contains(PRESENTES + " presenças")
                .contains(FALTAS + " faltas")
                .contains(LOCAIS + " locais")
                .contains("0 cobranças")
                .contains("0 pagamentos")
                .contains("Dias de jogo não são migrados")
                .contains("CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO")
                .contains("CONFERE")
                .doesNotContain("DIVERGE");
        assertThat(arquivosNaSaida("conferencia-historico-")).hasSize(1);

        // A2, RN-69, CA-106: outra carga num banco limpo, com os mesmos arquivos, dá as mesmas contagens.
        Map<String, Long> primeira = contagensDaCarga();
        esvaziarBanco();
        inserirConfiguracaoAvulso();

        Execucao segunda = carregar(exportacao, revisao);

        assertThat(segunda.saida()).as(segunda.terminal()).isZero();
        assertThat(contagensDaCarga()).isEqualTo(primeira);
        assertThat(sha256(exportacao)).isEqualTo(hashAntes);
    }

    @Test
    @DisplayName("CT-I104 carga recusa revisão inválida (cada motivo de ADR-09) e banco não vazio, sem gravar")
    void ctI104CarregarRecusa() {
        Path exportacao = ExportacaoSintetica.base().gravar(pasta.resolve("exportacao.csv"));
        List<Linha> aprovada = RevisaoCsv.aprovadaDaBase();

        // E5, CA-108: convidante que não é jogador da aba.
        recusaRevisao(
                "convidante_inexistente",
                RevisaoCsv.alterar(aprovada, LINHA_SICRANO, l -> l.comConvidante("", "Ernesto Lima")),
                exportacao,
                "Linha " + LINHA_SICRANO + ": convidante_inexistente");

        // Convidante pelo nome que casa com dois nomes da revisão (mesma chave de nome).
        recusaRevisao(
                "convidante_ambiguo",
                RevisaoCsv.alterar(aprovada, LINHA_ZE, l -> l.comNome("BELTRANO")),
                exportacao,
                "Linha " + LINHA_SICRANO + ": convidante_ambiguo");

        recusaRevisao(
                "nome_vazio",
                RevisaoCsv.alterar(aprovada, LINHA_JOGADOR_TESTE, l -> l.comNome("")),
                exportacao,
                "Linha " + LINHA_JOGADOR_TESTE + ": nome_vazio");

        List<Linha> comLinhaExtra = new ArrayList<>(aprovada);
        comLinhaExtra.add(RevisaoCsv.linha(40, "CICRANO", "Cicrano", "L", "", "", ""));
        recusaRevisao("linha_inexistente", comLinhaExtra, exportacao, "Linha 40: linha_inexistente");

        List<Linha> comLinhaRepetida = new ArrayList<>(aprovada);
        comLinhaRepetida.add(aprovada.get(1));
        recusaRevisao("linha_repetida", comLinhaRepetida, exportacao, "Linha " + LINHA_BELTRANO + ": linha_repetida");

        recusaRevisao(
                "posicao_invalida",
                RevisaoCsv.alterar(aprovada, LINHA_ZE, l -> l.comPosicao("X")),
                exportacao,
                "Linha " + LINHA_ZE + ": posicao_invalida");

        // Mais de um problema: todos listados na mesma rodada.
        Execucao dois = recusaRevisao(
                "dois problemas",
                RevisaoCsv.alterar(
                        RevisaoCsv.alterar(aprovada, LINHA_JOGADOR_TESTE, l -> l.comNome("  ")),
                        LINHA_ZE,
                        l -> l.comPosicao("Z")),
                exportacao,
                "Linha " + LINHA_JOGADOR_TESTE + ": nome_vazio");
        assertThat(dois.terminal()).contains("Linha " + LINHA_ZE + ": posicao_invalida");

        // E1, CA-104: banco com um jogador -> saída 3 e o banco continua só com aquele jogador.
        Path revisao = RevisaoCsv.gravar(aprovada, pasta.resolve("revisao-aprovada.csv"));
        esvaziarBanco();
        long naaldi = inserirJogador("Naaldi");
        Map<String, Long> antes = contagens();
        Execucao comJogador = carregar(exportacao, revisao);
        assertThat(comJogador.saida()).as(comJogador.terminal()).isEqualTo(3);
        assertThat(comJogador.terminal()).contains(SO_BANCO_VAZIO).contains(NADA_GRAVADO);
        assertThat(contagens()).isEqualTo(antes);
        assertThat(jdbc.sql("select id from jogador").query(Long.class).list()).containsExactly(naaldi);

        // Variante: só um local.
        esvaziarBanco();
        inserirLocal("Fair Play");
        antes = contagens();
        Execucao comLocal = carregar(exportacao, revisao);
        assertThat(comLocal.saida()).as(comLocal.terminal()).isEqualTo(3);
        assertThat(comLocal.terminal()).contains(SO_BANCO_VAZIO).contains(NADA_GRAVADO);
        assertThat(contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I105 falha no meio da gravação não deixa nada gravado; revisão inexistente sai com 4")
    void ctI105CarregarFalhaNaGravacao() {
        Path exportacao = ExportacaoSintetica.base().gravar(pasta.resolve("exportacao.csv"));
        Path revisao = RevisaoCsv.gravar(RevisaoCsv.aprovadaDaBase(), pasta.resolve("revisao.csv"));
        String hashAntes = sha256(exportacao);

        // E6, RN-69, RNF-08: gatilho que deixa passar 3 presenças e falha na 4ª.
        criarGatilhoDeFalhaEmPresenca(3);
        try {
            Execucao execucao = carregar(exportacao, revisao);

            assertThat(execucao.saida()).as(execucao.terminal()).isEqualTo(5);
            assertThat(execucao.terminal()).contains(NADA_GRAVADO);
            for (String tabela : TABELAS_DA_CARGA) {
                assertThat(contar("select count(*) from " + tabela))
                        .as("nada gravado em " + tabela)
                        .isZero();
            }
            assertThat(contar("select count(*) from cobranca")).isZero();
            assertThat(contar("select nextval('teste_falha_presenca_seq')"))
                    .as("o gatilho chegou a ser acionado depois de algumas presenças")
                    .isGreaterThan(4);
        } finally {
            removerGatilhoDeFalhaEmPresenca();
        }
        assertThat(sha256(exportacao)).isEqualTo(hashAntes);

        // Revisão inexistente -> saída 4, nada gravado.
        Map<String, Long> antes = contagens();
        Execucao semRevisao = carregar(exportacao, pasta.resolve("revisao-que-nao-existe.csv"));
        assertThat(semRevisao.saida()).as(semRevisao.terminal()).isEqualTo(4);
        assertThat(contagens()).isEqualTo(antes);
        assertThat(sha256(exportacao)).isEqualTo(hashAntes);
    }

    private Execucao recusaRevisao(String caso, List<Linha> linhas, Path exportacao, String apontamento) {
        esvaziarBanco();
        Path revisao = RevisaoCsv.gravar(linhas, pasta.resolve("revisao-" + caso.replace(' ', '-') + ".csv"));
        Map<String, Long> antes = contagens();
        String hashAntes = sha256(exportacao);

        Execucao execucao = carregar(exportacao, revisao);

        assertThat(execucao.saida()).as(caso + "\n" + execucao.terminal()).isEqualTo(2);
        assertThat(execucao.terminal()).as(caso).contains(apontamento).contains(NADA_GRAVADO);
        assertThat(contagens()).as(caso).isEqualTo(antes);
        assertThat(sha256(exportacao)).as(caso).isEqualTo(hashAntes);
        return execucao;
    }

    private Map<String, Long> contagensDaCarga() {
        Map<String, Long> contagens = new LinkedHashMap<>();
        contagens.put("jogadores", contar("select count(*) from jogador"));
        contagens.put("jogos", contar("select count(*) from jogo"));
        contagens.put("presencas", contar("select count(*) from presenca where situacao = 'presente'"));
        contagens.put("faltas", contar("select count(*) from presenca where situacao = 'falta'"));
        contagens.put("locais", contar("select count(*) from local"));
        contagens.put("apelidos", contar("select count(*) from jogador_apelido"));
        contagens.putAll(contagens());
        return contagens;
    }

    private String situacaoDe(String jogador, String data) {
        return jdbc.sql("select p.situacao from presenca p join jogador j on j.id = p.jogador_id"
                        + " join jogo g on g.id = p.jogo_id where j.nome = :nome and g.data = cast(:data as date)")
                .param("nome", jogador)
                .param("data", data)
                .query(String.class)
                .single();
    }

    private String posicaoDe(String jogador) {
        return jdbc.sql("select posicao_padrao from jogador where nome = :nome")
                .param("nome", jogador)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    private String convidanteDe(String jogador) {
        return jdbc.sql("select c.nome from jogador j left join jogador c on c.id = j.convidante_id"
                        + " where j.nome = :nome")
                .param("nome", jogador)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    private void criarGatilhoDeFalhaEmPresenca(int deixarPassar) {
        removerGatilhoDeFalhaEmPresenca();
        jdbc.sql("create sequence teste_falha_presenca_seq").update();
        jdbc.sql("create function teste_falha_presenca() returns trigger language plpgsql as $$ begin"
                        + " if nextval('teste_falha_presenca_seq') > " + deixarPassar + " then"
                        + " raise exception 'falha de gravação simulada pelo teste'; end if;"
                        + " return new; end $$")
                .update();
        jdbc.sql("create trigger teste_falha_presenca before insert on presenca"
                        + " for each row execute function teste_falha_presenca()")
                .update();
    }

    private void removerGatilhoDeFalhaEmPresenca() {
        jdbc.sql("drop trigger if exists teste_falha_presenca on presenca").update();
        jdbc.sql("drop function if exists teste_falha_presenca()").update();
        jdbc.sql("drop sequence if exists teste_falha_presenca_seq").update();
    }
}
