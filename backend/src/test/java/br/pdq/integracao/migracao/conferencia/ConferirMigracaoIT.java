package br.pdq.integracao.migracao.conferencia;

import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.DATA_21_08_2025;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.FALTAS;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.JOGADORES;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.JOGADOR_TESTE;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.JOGOS;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.LINHA_JOGADOR_TESTE;
import static br.pdq.integracao.migracao.conferencia.CargaSinteticaConferencia.PRESENCAS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.migracao.conferencia.ExecucaoPdq.Banco;
import br.pdq.integracao.migracao.conferencia.ExecucaoPdq.Resultado;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * CT-I106 CT-CLI-04 Conferir migração (UC-16, RN-70 a RN-72, CA-109 a CA-112, E1, ADR-09, RNF-16).
 *
 * <p>{@code pdq migracao conferir --exportacao <arquivo.csv> --saida <pasta>} pelo jar de uso, contra o banco de
 * teste. O estado depois da carga sintética (UC-15) é gravado direto no banco por {@link CargaSinteticaConferencia}.
 * Saídas: 0 CONFERE, 1 DIVERGE, 4 arquivo não encontrado ou ilegível (sem relatório).
 */
@SpringBootTest
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class ConferirMigracaoIT {

    private static final String PASTA_EXPORTACOES = "historico/conferencia/";
    private static final String EXPORTACAO_BASE = "exportacao-base.csv";
    private static final String EXPORTACAO_TOTAL_ALTERADO = "exportacao-total-alterado.csv";
    private static final String AVISO_ARQUIVO =
            "Arquivo exportado não encontrado ou ilegível. Relatório não gerado.";
    private static final Pattern NOME_RELATORIO = Pattern.compile("conferencia-historico-\\d{8}-\\d{6}\\.txt");

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PostgreSQLContainer bancoDeTeste;

    @TempDir
    Path pastaDeTrabalho;

    Path saida;

    @BeforeEach
    void bancoLimpoEPastaDeSaida() throws IOException {
        EstadoDoBanco.limpar(jdbc);
        saida = Files.createDirectories(pastaDeTrabalho.resolve("saida"));
    }

    @Test
    @DisplayName("CT-I106 depois da carga sintética: saída 0, CONFERE, totais de ADR-09 e relatório gravado")
    void ctI106Confere() {
        CargaSinteticaConferencia.gravar(jdbc);
        Path exportacao = copiarExportacao(EXPORTACAO_BASE);

        Resultado conferencia = conferir(exportacao);

        assertThat(conferencia.saida()).as(conferencia.terminal()).isZero();
        String relatorio = relatorioGravado(conferencia);
        for (String texto : List.of(conferencia.terminal(), relatorio)) {
            assertThat(texto)
                    .contains("CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO")
                    .contains("SHA-256: " + sha256(exportacao))
                    .contains("Resultado: CONFERE")
                    .doesNotContain("DIVERGE")
                    .doesNotContain("Quintas")
                    .doesNotContain("Divergências");
            assertTotais(texto, JOGADORES, JOGADORES, JOGOS, JOGOS, PRESENCAS, PRESENCAS, FALTAS, FALTAS);
        }
        assertThat(conferencia.terminal()).contains(saida.toString());
    }

    @Test
    @DisplayName("CT-I106 presença removida depois da carga: saída 1, DIVERGE, jogador, linha, jogo e contagens")
    void ctI106DivergePresencaRemovida() {
        CargaSinteticaConferencia carga = CargaSinteticaConferencia.gravar(jdbc);
        int removidas = jdbc.sql("delete from presenca where jogo_id = :jogo and jogador_id = :jogador")
                .param("jogo", carga.jogoMigrado(DATA_21_08_2025))
                .param("jogador", carga.jogador(JOGADOR_TESTE))
                .update();
        assertThat(removidas).isEqualTo(1);
        Path exportacao = copiarExportacao(EXPORTACAO_BASE);

        Resultado conferencia = conferir(exportacao);

        assertThat(conferencia.saida()).as(conferencia.terminal()).isEqualTo(1);
        String relatorio = relatorioGravado(conferencia);
        for (String texto : List.of(conferencia.terminal(), relatorio)) {
            assertThat(texto).contains("Resultado: DIVERGE").doesNotContain("Resultado: CONFERE");
            assertTotais(texto, JOGADORES, JOGADORES, JOGOS, JOGOS, PRESENCAS, PRESENCAS - 1, FALTAS, FALTAS);
            List<String> divergencias = linhasDeDivergencia(texto);
            assertThat(divergencias).as(texto).hasSize(1);
            assertThat(divergencias.getFirst())
                    .contains(JOGADOR_TESTE)
                    .contains("linha " + LINHA_JOGADOR_TESTE)
                    .contains("jogo de 21/08/2025")
                    .contains("presenças aba 1, banco 0");
            assertThat(texto).doesNotContain("jogo faltando no banco").doesNotContain("jogo a mais no banco");
        }
    }

    @Test
    @DisplayName("CT-I106 colunas Faltas e total da aba diferentes das marcas: não diverge (RN-70, CA-111)")
    void ctI106TotalAlteradoNaoDiverge() {
        CargaSinteticaConferencia.gravar(jdbc);
        Path exportacao = copiarExportacao(EXPORTACAO_TOTAL_ALTERADO);

        Resultado conferencia = conferir(exportacao);

        assertThat(conferencia.saida()).as(conferencia.terminal()).isZero();
        assertThat(conferencia.terminal())
                .contains("Resultado: CONFERE")
                .doesNotContain("DIVERGE")
                .doesNotContain("Divergências");
        assertTotais(
                conferencia.terminal(), JOGADORES, JOGADORES, JOGOS, JOGOS, PRESENCAS, PRESENCAS, FALTAS, FALTAS);
    }

    @Test
    @DisplayName("CT-I106 jogo de sistema aberto na data de um jogo migrado fica fora da comparação: CONFERE")
    void ctI106JogoDoSistemaNaMesmaDataNaoEntra() {
        CargaSinteticaConferencia carga = CargaSinteticaConferencia.gravar(jdbc);
        long jogoDoSistema = jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (:data, :local, 'sistema', 'aberto', true) returning id")
                .param("data", DATA_21_08_2025)
                .param("local", carga.local("Fair Play"))
                .query(Long.class)
                .single();
        jdbc.sql("insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)"
                        + " values (:jogo, :jogador, 'linha', 1, :nome, 'presente')")
                .param("jogo", jogoDoSistema)
                .param("jogador", carga.jogador(JOGADOR_TESTE))
                .param("nome", JOGADOR_TESTE)
                .update();
        Path exportacao = copiarExportacao(EXPORTACAO_BASE);

        Resultado conferencia = conferir(exportacao);

        assertThat(conferencia.saida()).as(conferencia.terminal()).isZero();
        assertThat(conferencia.terminal())
                .contains("Resultado: CONFERE")
                .doesNotContain("DIVERGE")
                .doesNotContain("jogo a mais no banco");
        assertTotais(
                conferencia.terminal(), JOGADORES, JOGADORES, JOGOS, JOGOS, PRESENCAS, PRESENCAS, FALTAS, FALTAS);
    }

    @Test
    @DisplayName("CT-I106 só leitura: contagens de todas as tabelas, dados migrados e SHA-256 iguais (RN-72, CA-112)")
    void ctI106SoLeitura() {
        CargaSinteticaConferencia carga = CargaSinteticaConferencia.gravar(jdbc);
        Path exportacao = copiarExportacao(EXPORTACAO_BASE);
        Map<String, Long> contagensAntes = EstadoDoBanco.contagens(jdbc);
        Map<String, List<Map<String, Object>>> conteudoAntes = EstadoDoBanco.conteudo(jdbc);
        String hashAntes = sha256(exportacao);
        long modificadoAntes = ultimaModificacao(exportacao);

        Resultado confere = conferir(exportacao);
        assertThat(confere.saida()).as(confere.terminal()).isZero();

        assertThat(EstadoDoBanco.contagens(jdbc)).isEqualTo(contagensAntes);
        assertThat(EstadoDoBanco.conteudo(jdbc)).isEqualTo(conteudoAntes);
        assertThat(sha256(exportacao)).isEqualTo(hashAntes);
        assertThat(ultimaModificacao(exportacao)).isEqualTo(modificadoAntes);

        // Também com divergência: a conferência não corrige o banco.
        jdbc.sql("delete from presenca where jogo_id = :jogo and jogador_id = :jogador")
                .param("jogo", carga.jogoMigrado(DATA_21_08_2025))
                .param("jogador", carga.jogador(JOGADOR_TESTE))
                .update();
        Map<String, Long> contagensDivergentes = EstadoDoBanco.contagens(jdbc);
        Map<String, List<Map<String, Object>>> conteudoDivergente = EstadoDoBanco.conteudo(jdbc);

        Resultado diverge = conferir(exportacao);
        assertThat(diverge.saida()).as(diverge.terminal()).isEqualTo(1);

        assertThat(EstadoDoBanco.contagens(jdbc)).isEqualTo(contagensDivergentes);
        assertThat(EstadoDoBanco.conteudo(jdbc)).isEqualTo(conteudoDivergente);
        assertThat(sha256(exportacao)).isEqualTo(hashAntes);
        assertThat(ultimaModificacao(exportacao)).isEqualTo(modificadoAntes);
    }

    @Test
    @DisplayName("CT-I106 exportação inexistente ou ilegível: saída 4, aviso de E1 e nenhum relatório")
    void ctI106ArquivoInexistenteOuIlegivel() throws IOException {
        CargaSinteticaConferencia.gravar(jdbc);
        Map<String, Long> contagensAntes = EstadoDoBanco.contagens(jdbc);

        Resultado inexistente = conferir(pastaDeTrabalho.resolve("nao-existe.csv"));

        assertThat(inexistente.saida()).as(inexistente.terminal()).isEqualTo(4);
        assertThat(inexistente.terminal()).contains(AVISO_ARQUIVO).doesNotContain("Resultado:");
        assertThat(relatorios()).isEmpty();
        assertThat(EstadoDoBanco.contagens(jdbc)).isEqualTo(contagensAntes);

        Path ilegivel = copiarExportacao(EXPORTACAO_BASE);
        Files.setPosixFilePermissions(ilegivel, PosixFilePermissions.fromString("---------"));
        assumeFalse(Files.isReadable(ilegivel), "o usuário do teste lê arquivos sem permissão de leitura");
        try {
            Resultado semLeitura = conferir(ilegivel);

            assertThat(semLeitura.saida()).as(semLeitura.terminal()).isEqualTo(4);
            assertThat(semLeitura.terminal()).contains(AVISO_ARQUIVO).doesNotContain("Resultado:");
            assertThat(relatorios()).isEmpty();
            assertThat(EstadoDoBanco.contagens(jdbc)).isEqualTo(contagensAntes);
        } finally {
            Files.setPosixFilePermissions(ilegivel, PosixFilePermissions.fromString("rw-------"));
        }
    }

    private Resultado conferir(Path exportacao) {
        Banco banco = new Banco(bancoDeTeste.getJdbcUrl(), bancoDeTeste.getUsername(), bancoDeTeste.getPassword());
        return ExecucaoPdq.executar(
                banco, "migracao", "conferir", "--exportacao", exportacao.toString(), "--saida", saida.toString());
    }

    private Path copiarExportacao(String nome) {
        Path destino = pastaDeTrabalho.resolve(nome);
        try (InputStream origem = new ClassPathResource(PASTA_EXPORTACOES + nome).getInputStream()) {
            Files.copy(origem, destino);
            return destino;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<Path> relatorios() {
        try (Stream<Path> arquivos = Files.list(saida)) {
            return arquivos.toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** O único arquivo da pasta de saída é o relatório, com o nome de ADR-09 e o caminho impresso no terminal. */
    private String relatorioGravado(Resultado conferencia) {
        List<Path> arquivos = relatorios();
        assertThat(arquivos).as(conferencia.terminal()).hasSize(1);
        Path relatorio = arquivos.getFirst();
        assertThat(relatorio.getFileName().toString()).matches(NOME_RELATORIO);
        assertThat(conferencia.terminal()).contains(relatorio.getFileName().toString());
        try {
            return Files.readString(relatorio, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void assertTotais(
            String texto,
            long jogadoresAba,
            long jogadoresBanco,
            long jogosAba,
            long jogosBanco,
            long presencasAba,
            long presencasBanco,
            long faltasAba,
            long faltasBanco) {
        assertThat(texto).containsPattern(Pattern.compile("Totais\\s+Aba\\s+Banco"));
        assertThat(texto).containsPattern(linhaDeTotal("Jogadores", jogadoresAba, jogadoresBanco));
        assertThat(texto).containsPattern(linhaDeTotal("Jogos", jogosAba, jogosBanco));
        assertThat(texto).containsPattern(linhaDeTotal("Presenças", presencasAba, presencasBanco));
        assertThat(texto).containsPattern(linhaDeTotal("Faltas", faltasAba, faltasBanco));
    }

    private static Pattern linhaDeTotal(String rotulo, long aba, long banco) {
        return Pattern.compile("(?m)^" + rotulo + "[ \\t]+" + aba + "[ \\t]+" + banco + "[ \\t]*$");
    }

    private static List<String> linhasDeDivergencia(String texto) {
        return texto.lines()
                .map(String::strip)
                .filter(linha -> linha.startsWith("Jogador ") || linha.startsWith("Jogo de "))
                .toList();
    }

    private static String sha256(Path arquivo) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(arquivo));
            return HexFormat.of().formatHex(resumo);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long ultimaModificacao(Path arquivo) {
        try {
            return Files.getLastModifiedTime(arquivo).toMillis();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
