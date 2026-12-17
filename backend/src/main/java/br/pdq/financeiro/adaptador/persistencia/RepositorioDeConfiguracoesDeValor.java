package br.pdq.financeiro.adaptador.persistencia;

import br.pdq.financeiro.dominio.ConfiguracaoDeValor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabela {@code configuracao_valor} (07, Modelo de dados; INV-22, INV-23). "Em uso" é calculado: a configuração tem
 * ao menos uma cobrança ligada a ela (RN-34). A FK de {@code cobranca} sem cascata barra a exclusão no banco.
 */
@Repository
public class RepositorioDeConfiguracoesDeValor {

    /** Configuração gravada, com a marca de uso por cobrança. */
    public record Gravada(
            long id, String tipo, LocalDate vigenteDesde, long valorCentavos, Integer diaVencimento, boolean emUso) {}

    private static final String SELECAO = """
            select c.id, c.tipo, c.vigente_desde, c.valor_centavos, c.dia_vencimento,
                   exists (select 1 from cobranca b where b.configuracao_id = c.id) as em_uso
            from configuracao_valor c
            """;

    private final JdbcClient jdbc;

    public RepositorioDeConfiguracoesDeValor(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Todas, por tipo e "vigente desde". */
    public List<Gravada> todas() {
        return jdbc.sql(SELECAO + " order by c.tipo, c.vigente_desde")
                .query((rs, n) -> gravada(rs))
                .list();
    }

    /**
     * Lê e trava a configuração até o fim da transação ({@code for update}): a cobrança que a referencia espera a
     * trava, e a checagem de uso não corre contra uma geração de cobrança em andamento.
     */
    public Optional<Gravada> travar(long id) {
        return jdbc.sql(SELECAO + " where c.id = :id for update of c")
                .param("id", id)
                .query((rs, n) -> gravada(rs))
                .optional();
    }

    public long inserir(ConfiguracaoDeValor configuracao) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values (:tipo, :valor, :dia, :desde) returning id
                        """)
                .param("tipo", configuracao.tipo())
                .param("valor", configuracao.valorCentavos())
                .param("dia", configuracao.diaVencimento())
                .param("desde", configuracao.vigenteDesde())
                .query(Long.class)
                .single();
    }

    public int alterar(long id, ConfiguracaoDeValor configuracao) {
        return jdbc.sql("""
                        update configuracao_valor
                        set tipo = :tipo, valor_centavos = :valor, dia_vencimento = :dia, vigente_desde = :desde
                        where id = :id
                        """)
                .param("tipo", configuracao.tipo())
                .param("valor", configuracao.valorCentavos())
                .param("dia", configuracao.diaVencimento())
                .param("desde", configuracao.vigenteDesde())
                .param("id", id)
                .update();
    }

    public int excluir(long id) {
        return jdbc.sql("delete from configuracao_valor where id = :id")
                .param("id", id)
                .update();
    }

    private static Gravada gravada(ResultSet rs) throws SQLException {
        return new Gravada(
                rs.getLong("id"),
                rs.getString("tipo"),
                rs.getObject("vigente_desde", LocalDate.class),
                rs.getLong("valor_centavos"),
                rs.getObject("dia_vencimento", Integer.class),
                rs.getBoolean("em_uso"));
    }
}
