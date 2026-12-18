package br.pdq.migracao.adaptador.persistencia;

import br.pdq.migracao.dominio.BancoNaoVazio.Ocupacao;
import br.pdq.migracao.dominio.Conferencia;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Gravação e leitura da migração do Histórico (C-13): locais, jogadores, apelidos de origem {@code migracao}, jogos
 * migrados e presenças sem seção (RN-66, RN-68, INV-14). Nunca toca cobrança, pagamento nem configuração.
 */
@Repository
public class RepositorioDaMigracao {

    /** Local com o número de jogos, para o resumo de S-03. */
    public record LocalComJogos(String nome, long jogos) {}

    /** Contagens de S-03, lidas do banco depois da carga. */
    public record Resumo(
            long jogadores,
            long jogos,
            LocalDate primeiro,
            LocalDate ultimo,
            long presencas,
            long faltas,
            List<LocalComJogos> locais,
            long apelidos,
            long cobrancas,
            long pagamentos) {}

    private final JdbcClient jdbc;

    public RepositorioDaMigracao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Ocupacao ocupacao() {
        return jdbc.sql("""
                        select (select count(*) from jogador) as jogadores,
                               (select count(*) from jogo) as jogos,
                               (select count(*) from presenca) as presencas,
                               (select count(*) from local) as locais
                        """)
                .query((rs, n) -> new Ocupacao(
                        rs.getLong("jogadores"), rs.getLong("jogos"), rs.getLong("presencas"), rs.getLong("locais")))
                .single();
    }

    /** Trava as tabelas da carga contra gravação concorrente até o fim da transação. */
    public void travarTabelasDaCarga() {
        jdbc.sql("lock table local, jogador, jogador_apelido, jogo, presenca in share row exclusive mode")
                .update();
    }

    public long inserirLocal(String nome, String chave) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", chave)
                .query(Long.class)
                .single();
    }

    public long inserirJogador(String nome, String chave, String posicaoPadrao, String origem) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo, origem)
                        values (:nome, :chave, 'avulso', :posicao, true, :origem)
                        returning id
                        """)
                .param("origem", origem)
                .param("nome", nome)
                .param("chave", chave)
                .param("posicao", posicaoPadrao)
                .query(Long.class)
                .single();
    }

    public void definirConvidante(long jogadorId, long convidanteId) {
        jdbc.sql("update jogador set convidante_id = :convidante where id = :id")
                .param("id", jogadorId)
                .param("convidante", convidanteId)
                .update();
    }

    public void inserirApelido(long jogadorId, String texto, String chave) {
        jdbc.sql("""
                        insert into jogador_apelido (jogador_id, texto, texto_chave, origem)
                        values (:jogador, :texto, :chave, 'migracao')
                        """)
                .param("jogador", jogadorId)
                .param("texto", texto)
                .param("chave", chave)
                .update();
    }

    /** Jogo migrado: origem {@code migracao}, situação {@code conferido}, sem marcação (INV-11, INV-49). */
    public long inserirJogo(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'migracao', 'conferido', null)
                        returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    /** Presença migrada: sem seção, número, nome como escrito e anotação (RN-68, INV-14). */
    public void inserirPresenca(long jogoId, long jogadorId, String situacao) {
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, situacao)
                        values (:jogo, :jogador, :situacao)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("situacao", situacao)
                .update();
    }

    public Resumo resumo() {
        Map<String, Object> linha = jdbc.sql("""
                        select (select count(*) from jogador) as jogadores,
                               (select count(*) from jogo where origem = 'migracao') as jogos,
                               (select min(data) from jogo where origem = 'migracao') as primeiro,
                               (select max(data) from jogo where origem = 'migracao') as ultimo,
                               (select count(*) from presenca p join jogo g on g.id = p.jogo_id
                                 where g.origem = 'migracao' and p.situacao = 'presente') as presencas,
                               (select count(*) from presenca p join jogo g on g.id = p.jogo_id
                                 where g.origem = 'migracao' and p.situacao = 'falta') as faltas,
                               (select count(*) from jogador_apelido) as apelidos,
                               (select count(*) from cobranca) as cobrancas,
                               (select count(*) from pagamento) as pagamentos
                        """).query().singleRow();
        List<LocalComJogos> locais = jdbc.sql("""
                        select l.nome, count(j.id) as jogos
                          from local l left join jogo j on j.local_id = l.id
                         group by l.id, l.nome
                         order by count(j.id) desc, l.nome_chave, l.id
                        """)
                .query((rs, n) -> new LocalComJogos(rs.getString("nome"), rs.getLong("jogos")))
                .list();
        return new Resumo(
                numero(linha.get("jogadores")),
                numero(linha.get("jogos")),
                data(linha.get("primeiro")),
                data(linha.get("ultimo")),
                numero(linha.get("presencas")),
                numero(linha.get("faltas")),
                locais,
                numero(linha.get("apelidos")),
                numero(linha.get("cobrancas")),
                numero(linha.get("pagamentos")));
    }

    /** Leitura para a conferência (UC-16): só jogos de origem migração. */
    public Conferencia.Banco paraConferencia() {
        List<Conferencia.JogadorMigrado> jogadores = jdbc.sql("""
                        select j.id, j.nome, a.texto
                          from jogador j
                          join jogador_apelido a on a.id = (select min(b.id) from jogador_apelido b
                                                             where b.jogador_id = j.id and b.origem = 'migracao')
                         order by j.id
                        """)
                .query((rs, n) ->
                        new Conferencia.JogadorMigrado(rs.getLong("id"), rs.getString("nome"), rs.getString("texto")))
                .list();
        List<Conferencia.JogoMigrado> jogos = jdbc.sql(
                        "select id, data from jogo where origem = 'migracao' order by data, id")
                .query((rs, n) -> new Conferencia.JogoMigrado(rs.getLong("id"), rs.getObject("data", LocalDate.class)))
                .list();
        List<Conferencia.PresencaMigrada> presencas = jdbc.sql("""
                        select p.jogo_id, p.jogador_id, p.situacao
                          from presenca p join jogo g on g.id = p.jogo_id
                         where g.origem = 'migracao'
                         order by p.jogo_id, p.jogador_id
                        """)
                .query((rs, n) -> new Conferencia.PresencaMigrada(
                        rs.getLong("jogo_id"), rs.getLong("jogador_id"), rs.getString("situacao")))
                .list();
        Map<Long, String> outros = new LinkedHashMap<>();
        jdbc.sql("""
                        select distinct j.id, j.nome
                          from presenca p join jogo g on g.id = p.jogo_id join jogador j on j.id = p.jogador_id
                         where g.origem = 'migracao'
                        """)
                .query((rs, n) -> outros.put(rs.getLong("id"), rs.getString("nome")))
                .list();
        return new Conferencia.Banco(jogadores, jogos, presencas, outros);
    }

    private static long numero(Object valor) {
        return valor == null ? 0 : ((Number) valor).longValue();
    }

    private static LocalDate data(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        return (LocalDate) valor;
    }
}
