package br.pdq.cadastro.adaptador.persistencia;

import br.pdq.cadastro.dominio.Contatos;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code jogador}, {@code jogador_apelido} e leitura de {@code jogador_beneficio} (07, Modelo de dados). Nunca
 * lê o {@code bytea} das fotos: da foto só vêm a versão (id) e as dimensões.
 */
@Repository
public class RepositorioDeJogadores {

    /** Linha do jogador com convidante, versão da foto e benefício. */
    public record LinhaDeJogador(
            long id,
            String nome,
            String tipo,
            String posicaoPadrao,
            Long convidanteId,
            String convidanteNome,
            boolean ativo,
            String origem,
            Contatos contatos,
            Long fotoVersao,
            Integer fotoLargura,
            Integer fotoAltura,
            Integer beneficioPercentual,
            String beneficioContribuicao,
            LocalDate beneficioDesde) {}

    public record LinhaDeApelido(long id, long jogadorId, String texto, String origem) {}

    /** Jogador que já usa um texto (pelo nome ou por um apelido). */
    public record Dono(long id, String nome) {}

    private static final String SELECAO = """
            select j.id, j.nome, j.tipo, j.posicao_padrao, j.ativo, j.origem, j.convidante_id, c.nome as convidante_nome,
                   j.contato_telefone, j.contato_email, j.contato_whatsapp, j.contato_instagram,
                   j.contato_linkedin, j.contato_facebook,
                   f.id as foto_id, f.largura as foto_largura, f.altura as foto_altura,
                   b.percentual as beneficio_percentual, b.contribuicao as beneficio_contribuicao,
                   b.desde as beneficio_desde
              from jogador j
              left join jogador c on c.id = j.convidante_id
              left join jogador_foto f on f.jogador_id = j.id
              left join jogador_beneficio b on b.jogador_id = j.id
            """;

    private final JdbcClient jdbc;

    public RepositorioDeJogadores(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- leitura ----------

    public Optional<LinhaDeJogador> porId(long id) {
        return jdbc.sql(SELECAO + " where j.id = :id")
                .param("id", id)
                .query(RepositorioDeJogadores::linha)
                .optional();
    }

    /**
     * Lista com filtros (CT-API-04). A busca compara a chave de nome com o nome e os apelidos, nunca com os contatos.
     *
     * @param situacao {@code ativos}, {@code inativos} ou {@code todos}
     * @param chaveDaBusca chave de nome da busca; vazia lista todos
     */
    public List<LinhaDeJogador> listar(String situacao, String chaveDaBusca, boolean soComBeneficio) {
        return jdbc.sql(SELECAO + """
                         where (:situacao = 'todos' or j.ativo = (:situacao = 'ativos'))
                           and (:busca = '' or strpos(j.nome_chave, :busca) > 0
                                or exists (select 1 from jogador_apelido a
                                            where a.jogador_id = j.id and strpos(a.texto_chave, :busca) > 0))
                           and (not :comBeneficio or b.jogador_id is not null)
                         order by j.nome_chave, j.id
                        """)
                .param("situacao", situacao)
                .param("busca", chaveDaBusca)
                .param("comBeneficio", soComBeneficio)
                .query(RepositorioDeJogadores::linha)
                .list();
    }

    public List<LinhaDeApelido> apelidosDe(Collection<Long> jogadores) {
        if (jogadores.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("select id, jogador_id, texto, origem from jogador_apelido where jogador_id in (:ids)"
                        + " order by id")
                .param("ids", jogadores)
                .query((rs, n) -> new LinhaDeApelido(
                        rs.getLong("id"), rs.getLong("jogador_id"), rs.getString("texto"), rs.getString("origem")))
                .list();
    }

    public boolean existe(long id) {
        return jdbc.sql("select count(*) from jogador where id = :id")
                        .param("id", id)
                        .query(Long.class)
                        .single()
                > 0;
    }

    /** Outro jogador com a mesma chave de nome (RN-04), sem contar o próprio. */
    public boolean nomeEmUso(String nomeChave, Long excetoId) {
        return jdbc.sql("select count(*) from jogador where nome_chave = :chave and (cast(:exceto as bigint) is null"
                                + " or id <> :exceto)")
                        .param("chave", nomeChave)
                        .param("exceto", excetoId)
                        .query(Long.class)
                        .single()
                > 0;
    }

    /** Jogadores (fora o próprio) cujo nome ou algum apelido tem a chave pedida (RN-08). */
    public List<Dono> donosDoTexto(String chave, Long excetoId) {
        return jdbc.sql("""
                        select distinct j.id, j.nome from jogador j
                         where (cast(:exceto as bigint) is null or j.id <> :exceto)
                           and (j.nome_chave = :chave
                                or exists (select 1 from jogador_apelido a
                                            where a.jogador_id = j.id and a.texto_chave = :chave))
                         order by j.id
                        """)
                .param("chave", chave)
                .param("exceto", excetoId)
                .query((rs, n) -> new Dono(rs.getLong("id"), rs.getString("nome")))
                .list();
    }

    public boolean apelidoExiste(long jogadorId, String textoChave) {
        return jdbc.sql("select count(*) from jogador_apelido where jogador_id = :id and texto_chave = :chave")
                        .param("id", jogadorId)
                        .param("chave", textoChave)
                        .query(Long.class)
                        .single()
                > 0;
    }

    /** Registros que impedem a exclusão (RN-10): {@code presenca}, {@code cobranca}, {@code pagamento}, {@code convidante}. */
    public List<String> registrosLigados(long id) {
        List<String> motivos = new ArrayList<>();
        if (contar("select count(*) from presenca where jogador_id = :id", id) > 0) {
            motivos.add("presenca");
        }
        if (contar("select count(*) from cobranca where jogador_id = :id", id) > 0) {
            motivos.add("cobranca");
        }
        if (contar(
                                "select count(*) from pagamento p join cobranca c on c.id = p.cobranca_id"
                                        + " where c.jogador_id = :id",
                                id)
                        > 0
                || contar("select count(*) from extrato_entrada where jogador_pagador_id = :id", id) > 0) {
            motivos.add("pagamento");
        }
        if (contar("select count(*) from jogador where convidante_id = :id", id) > 0) {
            motivos.add("convidante");
        }
        return motivos;
    }

    // ---------- gravação ----------

    public long inserir(
            String nome, String nomeChave, String tipo, String posicaoPadrao, Long convidanteId, Contatos c) {
        return inserir(nome, nomeChave, tipo, posicaoPadrao, convidanteId, null, c);
    }

    /** @param origem de onde o jogador foi captado, já aparada; nula quando não há */
    public long inserir(
            String nome,
            String nomeChave,
            String tipo,
            String posicaoPadrao,
            Long convidanteId,
            String origem,
            Contatos c) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo, origem,
                                             contato_telefone, contato_email, contato_whatsapp, contato_instagram,
                                             contato_linkedin, contato_facebook)
                        values (:nome, :chave, :tipo, :posicao, :convidante, true, :origem,
                                :telefone, :email, :whatsapp, :instagram, :linkedin, :facebook)
                        returning id
                        """)
                .param("origem", origem)
                .param("nome", nome)
                .param("chave", nomeChave)
                .param("tipo", tipo)
                .param("posicao", posicaoPadrao)
                .param("convidante", convidanteId)
                .param("telefone", c.telefone())
                .param("email", c.email())
                .param("whatsapp", c.whatsapp())
                .param("instagram", c.instagram())
                .param("linkedin", c.linkedin())
                .param("facebook", c.facebook())
                .query(Long.class)
                .single();
    }

    /**
     * Grava os dados de CT-API-07. Com {@code alterarOrigem} falso a origem fica como está (cliente que não envia o
     * campo).
     */
    public int alterarDados(
            long id,
            String nome,
            String nomeChave,
            String tipo,
            String posicaoPadrao,
            Long convidanteId,
            boolean alterarOrigem,
            String origem) {
        return jdbc.sql("""
                        update jogador set nome = :nome, nome_chave = :chave, tipo = :tipo,
                                           posicao_padrao = :posicao, convidante_id = :convidante,
                                           origem = case when :alterarOrigem then cast(:origem as text) else origem end
                         where id = :id
                        """)
                .param("id", id)
                .param("alterarOrigem", alterarOrigem)
                .param("origem", origem)
                .param("nome", nome)
                .param("chave", nomeChave)
                .param("tipo", tipo)
                .param("posicao", posicaoPadrao)
                .param("convidante", convidanteId)
                .update();
    }

    public int definirContatos(long id, Contatos c) {
        return jdbc.sql("""
                        update jogador set contato_telefone = :telefone, contato_email = :email,
                                           contato_whatsapp = :whatsapp, contato_instagram = :instagram,
                                           contato_linkedin = :linkedin, contato_facebook = :facebook
                         where id = :id
                        """)
                .param("id", id)
                .param("telefone", c.telefone())
                .param("email", c.email())
                .param("whatsapp", c.whatsapp())
                .param("instagram", c.instagram())
                .param("linkedin", c.linkedin())
                .param("facebook", c.facebook())
                .update();
    }

    public int definirAtivo(long id, boolean ativo) {
        return jdbc.sql("update jogador set ativo = :ativo where id = :id")
                .param("id", id)
                .param("ativo", ativo)
                .update();
    }

    /** Apaga o jogador; apelidos, foto e benefício saem por cascata (INV-05, RNF-18). */
    public int excluir(long id) {
        return jdbc.sql("delete from jogador where id = :id").param("id", id).update();
    }

    public LinhaDeApelido inserirApelido(long jogadorId, String texto, String textoChave, String origem) {
        long id = jdbc.sql("insert into jogador_apelido (jogador_id, texto, texto_chave, origem)"
                        + " values (:jogador, :texto, :chave, :origem) returning id")
                .param("jogador", jogadorId)
                .param("texto", texto)
                .param("chave", textoChave)
                .param("origem", origem)
                .query(Long.class)
                .single();
        return new LinhaDeApelido(id, jogadorId, texto, origem);
    }

    public int removerApelido(long jogadorId, long apelidoId) {
        return jdbc.sql("delete from jogador_apelido where id = :apelido and jogador_id = :jogador")
                .param("apelido", apelidoId)
                .param("jogador", jogadorId)
                .update();
    }

    // ---------- apoio ----------

    private long contar(String sql, long id) {
        return jdbc.sql(sql).param("id", id).query(Long.class).single();
    }

    private static LinhaDeJogador linha(ResultSet rs, int n) throws SQLException {
        Contatos contatos = new Contatos(
                rs.getString("contato_telefone"),
                rs.getString("contato_email"),
                rs.getString("contato_whatsapp"),
                rs.getString("contato_instagram"),
                rs.getString("contato_linkedin"),
                rs.getString("contato_facebook"));
        return new LinhaDeJogador(
                rs.getLong("id"),
                rs.getString("nome"),
                rs.getString("tipo"),
                rs.getString("posicao_padrao"),
                rs.getObject("convidante_id", Long.class),
                rs.getString("convidante_nome"),
                rs.getBoolean("ativo"),
                rs.getString("origem"),
                contatos,
                rs.getObject("foto_id", Long.class),
                rs.getObject("foto_largura", Integer.class),
                rs.getObject("foto_altura", Integer.class),
                rs.getObject("beneficio_percentual", Integer.class),
                rs.getString("beneficio_contribuicao"),
                rs.getObject("beneficio_desde", LocalDate.class));
    }
}
