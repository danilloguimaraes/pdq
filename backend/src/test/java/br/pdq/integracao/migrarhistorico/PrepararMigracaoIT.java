package br.pdq.integracao.migrarhistorico;

import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.D3;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.D4;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.D6;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.FULANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.GOLEIRAO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGADOR_TESTE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_BELTRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_FULANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_GOLEIRAO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_JOGADOR_TESTE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_NETO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_SICRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_ZE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.NETO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.SICRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.ZE;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.migrarhistorico.LinhaDeComandoMigracao.Execucao;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CT-CLI-02 Preparar migração (UC-15 passos 1 a 3, E1 a E4; RN-64, RN-65, RN-67; CA-99, CA-103, CA-105; ADR-09):
 * {@code pdq migracao preparar --exportacao <arquivo.csv> --saida <pasta>}. Saídas: 0 revisão gravada; 2 problemas
 * na exportação; 3 banco não vazio; 4 arquivo não encontrado ou ilegível. Nunca grava no banco.
 */
class PrepararMigracaoIT extends MigracaoHistoricoBase {

    private static final String PREFIXO_REVISAO = "revisao-historico-";
    private static final String NADA_GRAVADO = "Nada foi gravado.";
    private static final String SO_BANCO_VAZIO = "A migração só roda em banco vazio.";

    @Test
    @DisplayName("CT-I101 preparação grava a revisão com a separação dos nomes e não toca a exportação nem o banco")
    void ctI101PrepararGravaRevisao() throws IOException {
        for (boolean comBom : List.of(false, true)) {
            esvaziarBanco();
            limparSaida();
            ExportacaoSintetica base = ExportacaoSintetica.base();
            Path exportacao = (comBom ? base.comBom() : base)
                    .gravar(pasta.resolve(comBom ? "exportacao-com-bom.csv" : "exportacao-sem-bom.csv"));
            String hashAntes = sha256(exportacao);
            Map<String, Long> antes = contagens();

            Execucao execucao = preparar(exportacao);

            String caso = comBom ? "exportação com BOM" : "exportação sem BOM";
            assertThat(execucao.saida()).as(caso + "\n" + execucao.terminal()).isZero();

            // RN-64, CA-103: arquivo intacto, SHA-256 impresso antes e depois, iguais ao calculado.
            assertThat(sha256(exportacao)).as(caso).isEqualTo(hashAntes);
            assertThat(ocorrencias(execucao.terminal().toLowerCase(), hashAntes))
                    .as(caso + ": SHA-256 impresso antes e depois\n" + execucao.terminal())
                    .isGreaterThanOrEqualTo(2);

            // O banco não muda.
            assertThat(contagens()).as(caso).isEqualTo(antes);

            // Arquivo de revisão: nome, BOM, separador e colunas de ADR-09.
            List<Path> revisoes = arquivosNaSaida(PREFIXO_REVISAO);
            assertThat(revisoes).as(caso).hasSize(1);
            Path revisao = revisoes.get(0);
            assertThat(revisao.getFileName().toString()).matches("revisao-historico-\\d{8}-\\d{6}\\.csv");
            assertThat(execucao.terminal())
                    .as(caso + ": S-01 sucesso")
                    .contains("Arquivo de revisão gerado em")
                    .contains(revisao.getFileName().toString())
                    .contains("2 linhas sinalizadas");

            RevisaoCsv.Lida lida = RevisaoCsv.ler(revisao);
            assertThat(lida.comBom()).as(caso + ": UTF-8 com BOM").isTrue();
            assertThat(lida.cabecalho()).as(caso).containsExactlyElementsOf(RevisaoCsv.COLUNAS_DA_PROPOSTA);
            assertThat(lida.porLinha().keySet())
                    .as(caso + ": uma linha por jogador da aba")
                    .containsExactly(
                            String.valueOf(LINHA_FULANO),
                            String.valueOf(LINHA_BELTRANO),
                            String.valueOf(LINHA_SICRANO),
                            String.valueOf(LINHA_JOGADOR_TESTE),
                            String.valueOf(LINHA_GOLEIRAO),
                            String.valueOf(LINHA_NETO),
                            String.valueOf(LINHA_ZE));

            // CA-99 (com nomes fictícios): nome, convidante e posição propostos, com o texto original ao lado.
            confere(
                    lida,
                    LINHA_FULANO,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", FULANO)
                            .containsEntry("nome", "Fulano")
                            .containsEntry("posicao", "G")
                            .containsEntry("convidante_linha", String.valueOf(LINHA_BELTRANO))
                            .containsEntry("convidante_nome", "Beltrano")
                            .containsEntry("sinalizacao", ""));
            confere(
                    lida,
                    LINHA_SICRANO,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", SICRANO)
                            .containsEntry("nome", "Sicrano")
                            .containsEntry("convidante_linha", String.valueOf(LINHA_BELTRANO))
                            .containsEntry("convidante_nome", "Beltrano")
                            .containsEntry("sinalizacao", ""));

            // RN-67: convidante fora da aba fica vazio e sinalizado; "GK" com POSICAO L é sinalizado.
            confere(
                    lida,
                    LINHA_NETO,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", NETO)
                            .containsEntry("nome", "Neto")
                            .containsEntry("convidante_linha", "")
                            .containsEntry("convidante_nome", "")
                            .containsEntry("sinalizacao", "convidante_nao_encontrado"));
            confere(
                    lida,
                    LINHA_GOLEIRAO,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", GOLEIRAO)
                            .containsEntry("sinalizacao", "gk_com_posicao_l"));

            // A1: nome simples vem como está, sem sinalização; POSICAO vazia vira posição vazia (RN-65).
            confere(
                    lida,
                    LINHA_ZE,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", ZE)
                            .containsEntry("nome", ZE)
                            .containsEntry("posicao", "")
                            .containsEntry("convidante_linha", "")
                            .containsEntry("convidante_nome", "")
                            .containsEntry("sinalizacao", "")
                            .containsEntry("origem", ""));
            confere(
                    lida,
                    LINHA_JOGADOR_TESTE,
                    linha -> assertThat(linha)
                            .containsEntry("texto_original", JOGADOR_TESTE)
                            .containsEntry("nome", JOGADOR_TESTE)
                            .containsEntry("posicao", "L")
                            .containsEntry("sinalizacao", ""));
        }
    }

    @Test
    @DisplayName("CT-I102 preparação recusa banco não vazio, exportação com problema e arquivo ilegível, sem gravar")
    void ctI102PrepararRecusa() throws IOException {
        Path base = ExportacaoSintetica.base().gravar(pasta.resolve("exportacao-base.csv"));

        // E1: banco com um jogador, um local, um jogo ou uma presença -> saída 3.
        recusaComBancoNaoVazio("um jogador", () -> inserirJogador("Naaldi"), base);
        recusaComBancoNaoVazio("um local", () -> inserirLocal("Fair Play"), base);
        recusaComBancoNaoVazio("um jogo", () -> inserirJogoAberto("2026-12-10", inserirLocal("Fair Play")), base);
        recusaComBancoNaoVazio(
                "uma presença",
                () -> inserirPresenca(
                        inserirJogoAberto("2026-12-10", inserirLocal("Fair Play")), inserirJogador("Naaldi")),
                base);

        // E2 (CA-105): marca inválida, apontada por jogador e coluna de data; cada célula listada.
        Execucao marcas = recusaPorProblema(
                "marca inválida",
                ExportacaoSintetica.base().marca(JOGADOR_TESTE, D3, "x?").marca(ZE, D6, "P"));
        assertThat(marcas.terminal())
                .contains("Marca inválida \"x?\" em Jogador Teste, coluna de 15/05/2025.")
                .contains("Marca inválida \"P\" em Zé, coluna de 21/08/2025.");

        // E3: data repetida e data em formato inválido na linha 5; cada coluna listada.
        Execucao repetida =
                recusaPorProblema("data repetida", ExportacaoSintetica.base().trocarData(D4, D6));
        assertThat(repetida.terminal()).contains("21/08/2025");
        Execucao invalida =
                recusaPorProblema("data inválida", ExportacaoSintetica.base().trocarData(D6, "21-08-2025"));
        assertThat(invalida.terminal()).contains("21-08-2025");

        // E4: coluna com marca e sem local na linha 1.
        Execucao semLocal =
                recusaPorProblema("coluna sem local", ExportacaoSintetica.base().localDaColuna(D4, ""));
        assertThat(semLocal.terminal()).contains("14/08/2025");

        // Saída 4: arquivo inexistente.
        Map<String, Long> antes = contagens();
        Execucao inexistente = preparar(pasta.resolve("nao-existe.csv"));
        assertThat(inexistente.saida())
                .as("arquivo inexistente\n" + inexistente.terminal())
                .isEqualTo(4);
        assertThat(arquivosNaSaida(PREFIXO_REVISAO)).isEmpty();
        assertThat(contagens()).isEqualTo(antes);

        // Saída 4: arquivo sem permissão de leitura (só faz sentido se o sistema respeitar a permissão).
        Path semLeitura = ExportacaoSintetica.base().gravar(pasta.resolve("sem-leitura.csv"));
        Files.setPosixFilePermissions(semLeitura, PosixFilePermissions.fromString("-w-------"));
        try {
            if (!Files.isReadable(semLeitura)) {
                Execucao ilegivel = preparar(semLeitura);
                assertThat(ilegivel.saida())
                        .as("arquivo sem leitura\n" + ilegivel.terminal())
                        .isEqualTo(4);
                assertThat(arquivosNaSaida(PREFIXO_REVISAO)).isEmpty();
                assertThat(contagens()).isEqualTo(antes);
            }
        } finally {
            Files.setPosixFilePermissions(semLeitura, PosixFilePermissions.fromString("rw-------"));
        }
    }

    private void recusaComBancoNaoVazio(String caso, Runnable massa, Path exportacao) {
        esvaziarBanco();
        massa.run();
        Map<String, Long> antes = contagens();
        String hashAntes = sha256(exportacao);

        Execucao execucao = preparar(exportacao);

        assertThat(execucao.saida()).as(caso + "\n" + execucao.terminal()).isEqualTo(3);
        assertThat(execucao.terminal()).as(caso).contains(SO_BANCO_VAZIO).contains(NADA_GRAVADO);
        assertThat(contagens()).as(caso).isEqualTo(antes);
        assertThat(arquivosNaSaida(PREFIXO_REVISAO)).as(caso).isEmpty();
        assertThat(sha256(exportacao)).as(caso).isEqualTo(hashAntes);
        esvaziarBanco();
    }

    private Execucao recusaPorProblema(String caso, ExportacaoSintetica exportacao) {
        Path arquivo = exportacao.gravar(pasta.resolve("exportacao-" + caso.replace(' ', '-') + ".csv"));
        String hashAntes = sha256(arquivo);
        Map<String, Long> antes = contagens();

        Execucao execucao = preparar(arquivo);

        assertThat(execucao.saida()).as(caso + "\n" + execucao.terminal()).isEqualTo(2);
        assertThat(execucao.terminal()).as(caso).contains(NADA_GRAVADO);
        assertThat(contagens()).as(caso).isEqualTo(antes);
        assertThat(arquivosNaSaida(PREFIXO_REVISAO)).as(caso).isEmpty();
        assertThat(sha256(arquivo)).as(caso).isEqualTo(hashAntes);
        return execucao;
    }

    private static void confere(RevisaoCsv.Lida lida, int linha, Consumer<Map<String, String>> conferencia) {
        Map<String, String> valores = lida.porLinha().get(String.valueOf(linha));
        assertThat(valores).as("linha " + linha + " da revisão").isNotNull();
        conferencia.accept(valores);
    }

    private void limparSaida() throws IOException {
        for (Path arquivo : arquivosNaSaida("")) {
            Files.delete(arquivo);
        }
    }
}
