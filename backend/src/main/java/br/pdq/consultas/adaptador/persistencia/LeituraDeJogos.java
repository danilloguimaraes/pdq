package br.pdq.consultas.adaptador.persistencia;

import br.pdq.consultas.aplicacao.VistasDeJogo.JogadorDaPresenca;
import br.pdq.consultas.aplicacao.VistasDeJogo.LocalDoJogo;
import br.pdq.consultas.aplicacao.VistasDeJogo.Presenca;
import br.pdq.consultas.aplicacao.VistasDeJogo.VersaoAnterior;
import br.pdq.consultas.aplicacao.VistasDeJogo.VersaoAtual;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Leituras de jogo sem efeito (C-10): lista com totais, jogo, presenças e versões da lista. */
@Repository
public class LeituraDeJogos {

    /** Linha de jogo com local e totais das presenças (RN-62). */
    public record Linha(
            long id,
            LocalDate data,
            LocalDoJogo local,
            String origem,
            String situacao,
            Boolean contaNasPartidas,
            long presentes,
            long faltas,
            long reservas) {}

    /** Filtros de CT-API-13, já validados; nulo = sem filtro. */
    public record Filtro(LocalDate de, LocalDate ate, String origem, String situacao) {}

    private static final String SELECAO = """
            select j.id, j.data, j.origem, j.situacao, j.conta_nas_partidas, l.id as local_id, l.nome as local_nome,
                   (select count(*) from presenca p where p.jogo_id = j.id and p.situacao = 'presente') as presentes,
                   (select count(*) from presenca p where p.jogo_id = j.id and p.situacao = 'falta') as faltas,
                   (select count(*) from presenca p where p.jogo_id = j.id and p.situacao = 'reserva') as reservas
              from jogo j
              join local l on l.id = j.local_id
            """;

    private final JdbcClient jdbc;

    public LeituraDeJogos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** CT-API-13: ordem por data, depois local e id (RN-13). */
    public List<Linha> listar(Filtro filtro) {
        return jdbc.sql(SELECAO + """
                         where (cast(:de as date) is null or j.data >= cast(:de as date))
                           and (cast(:ate as date) is null or j.data <= cast(:ate as date))
                           and (cast(:origem as text) is null or j.origem = cast(:origem as text))
                           and (cast(:situacao as text) is null or j.situacao = cast(:situacao as text))
                         order by j.data, l.nome_chave, l.id, j.id
                        """)
                .param("de", filtro.de())
                .param("ate", filtro.ate())
                .param("origem", filtro.origem())
                .param("situacao", filtro.situacao())
                .query(LeituraDeJogos::linha)
                .list();
    }

    public Optional<Linha> porId(long id) {
        return jdbc.sql(SELECAO + " where j.id = :id")
                .param("id", id)
                .query(LeituraDeJogos::linha)
                .optional();
    }

    /** Presenças por seção (goleiro fixo, linha, reserva) e número; as migradas, sem seção, pelo nome. */
    public List<Presenca> presencas(long jogoId) {
        return jdbc.sql("""
                        select p.jogador_id, g.nome, p.secao, p.numero, p.nome_como_escrito, p.situacao, p.anotacao
                          from presenca p
                          join jogador g on g.id = p.jogador_id
                         where p.jogo_id = :jogo
                         order by case p.secao when 'goleiro_fixo' then 0 when 'linha' then 1 when 'reserva' then 2
                                  else 3 end,
                                  p.numero nulls last, g.nome_chave, p.id
                        """)
                .param("jogo", jogoId)
                .query((rs, n) -> new Presenca(
                        new JogadorDaPresenca(rs.getLong("jogador_id"), rs.getString("nome")),
                        rs.getString("secao"),
                        (Integer) rs.getObject("numero"),
                        rs.getString("nome_como_escrito"),
                        rs.getString("situacao"),
                        rs.getString("anotacao")))
                .list();
    }

    /** Versão atual da lista (INV-16), se houver. */
    public Optional<VersaoAtual> versaoAtual(long jogoId) {
        return jdbc.sql("""
                        select id, texto, confirmada_em from versao_lista
                         where jogo_id = :jogo and substituida_em is null
                        """)
                .param("jogo", jogoId)
                .query((rs, n) -> new VersaoAtual(
                        rs.getLong("id"), rs.getString("texto"), rs.getObject("confirmada_em", OffsetDateTime.class)))
                .optional();
    }

    /** Versões substituídas, da mais recente para a mais antiga. */
    public List<VersaoAnterior> versoesAnteriores(long jogoId) {
        return jdbc.sql("""
                        select id, texto, confirmada_em, substituida_em from versao_lista
                         where jogo_id = :jogo and substituida_em is not null
                         order by substituida_em desc, id desc
                        """)
                .param("jogo", jogoId)
                .query((rs, n) -> new VersaoAnterior(
                        rs.getLong("id"),
                        rs.getString("texto"),
                        rs.getObject("confirmada_em", OffsetDateTime.class),
                        rs.getObject("substituida_em", OffsetDateTime.class)))
                .list();
    }

    private static Linha linha(ResultSet rs, int n) throws SQLException {
        return new Linha(
                rs.getLong("id"),
                rs.getObject("data", LocalDate.class),
                new LocalDoJogo(rs.getLong("local_id"), rs.getString("local_nome")),
                rs.getString("origem"),
                rs.getString("situacao"),
                (Boolean) rs.getObject("conta_nas_partidas"),
                rs.getLong("presentes"),
                rs.getLong("faltas"),
                rs.getLong("reservas"));
    }
}
