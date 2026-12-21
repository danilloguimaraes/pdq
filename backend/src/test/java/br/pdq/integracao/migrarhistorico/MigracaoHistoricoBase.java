package br.pdq.integracao.migrarhistorico;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.migrarhistorico.LinhaDeComandoMigracao.Banco;
import br.pdq.integracao.migrarhistorico.LinhaDeComandoMigracao.Execucao;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base dos testes de UC-15 (CT-CLI-02, CT-CLI-03): banco descartável do Testcontainers com o esquema do Flyway,
 * esvaziado antes de cada caso, e a linha de comando de migração rodando pelo jar de uso contra esse banco.
 */
@SpringBootTest
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
abstract class MigracaoHistoricoBase {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PostgreSQLContainer bancoDeTeste;

    @TempDir
    Path pasta;

    Path saida;

    @BeforeEach
    void bancoVazioEPastaDeSaida() throws IOException {
        esvaziarBanco();
        saida = Files.createDirectories(pasta.resolve("saida"));
    }

    void esvaziarBanco() {
        List<String> tabelas = tabelas();
        jdbc.sql("truncate table " + String.join(", ", tabelas) + " restart identity cascade")
                .update();
    }

    List<String> tabelas() {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    /** "Nada gravado": contagem de cada tabela do esquema (08, Convenções). */
    Map<String, Long> contagens() {
        Map<String, Long> contagens = new TreeMap<>();
        for (String tabela : tabelas()) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagens.put(tabela, contar("select count(*) from \"" + tabela + "\""));
        }
        return contagens;
    }

    long contar(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    Execucao pdq(String... argumentos) {
        Banco banco = new Banco(bancoDeTeste.getJdbcUrl(), bancoDeTeste.getUsername(), bancoDeTeste.getPassword());
        return LinhaDeComandoMigracao.executar(banco, pasta.resolve("dados"), argumentos);
    }

    Execucao preparar(Path exportacao) {
        return pdq("migracao", "preparar", "--exportacao", exportacao.toString(), "--saida", saida.toString());
    }

    Execucao carregar(Path exportacao, Path revisao) {
        return pdq(
                "migracao",
                "carregar",
                "--exportacao",
                exportacao.toString(),
                "--revisao",
                revisao.toString(),
                "--saida",
                saida.toString());
    }

    /** Arquivos da pasta de saída cujo nome começa com o prefixo dado. */
    List<Path> arquivosNaSaida(String prefixo) {
        try (Stream<Path> arquivos = Files.list(saida)) {
            return arquivos.filter(a -> a.getFileName().toString().startsWith(prefixo))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String sha256(Path arquivo) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(arquivo));
            return HexFormat.of().formatHex(hash);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static int ocorrencias(String texto, String trecho) {
        int total = 0;
        for (int i = texto.indexOf(trecho); i >= 0; i = texto.indexOf(trecho, i + trecho.length())) {
            total++;
        }
        return total;
    }

    // Massa de outros UCs (UC-02, UC-03, UC-04, UC-05, UC-07), gravada direto no banco.

    long inserirJogador(String nome) {
        return jdbc.sql("insert into jogador (nome, nome_chave, tipo, ativo) values (:nome, :chave, 'avulso', true)"
                        + " returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long inserirLocal(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long inserirJogoAberto(String data, long localId) {
        return jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (cast(:data as date), :local, 'sistema', 'aberto', true) returning id")
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    void inserirPresenca(long jogoId, long jogadorId) {
        jdbc.sql("insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)"
                        + " values (:jogo, :jogador, 'linha', 1, 'Naaldi', 'presente')")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .update();
    }

    void inserirConfiguracaoAvulso() {
        jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, vigente_desde)"
                        + " values ('avulso', 2500, date '2026-12-01')")
                .update();
    }
}
