package br.pdq.integracao.lista;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração da lista (UC-05). Grava direto nas tabelas, para que os
 * testes desta fatia não dependam de UC-01 (usuário), UC-02 (jogador, foto, contatos), UC-03 (local), UC-04 (jogo),
 * UC-07 (valores e dias de jogo), UC-15 (jogo migrado) nem UC-17 (benefício).
 */
final class ApoioLista {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int QUINTA = 1 << 3;

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    static final LocalDate DEZ_17 = LocalDate.of(2026, 12, 17);

    private final JdbcClient jdbc;

    ApoioLista(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Chave de nome de ADR-06, calculada aqui para gravar as colunas {@code *_chave} da massa: NFKD, sem acentos, sem
     * emoji e símbolos (So, Sk, Cs, Co, Cf) e sem {@code * _ ~ `}, minúsculas, espaços das pontas fora e sequências de
     * espaço trocadas por um só.
     */
    static String chave(String texto) {
        String decomposto = Normalizer.normalize(texto, Normalizer.Form.NFKD);
        StringBuilder limpo = new StringBuilder();
        decomposto.codePoints().forEach(ponto -> {
            int tipo = Character.getType(ponto);
            boolean descartar = tipo == Character.NON_SPACING_MARK
                    || tipo == Character.OTHER_SYMBOL
                    || tipo == Character.MODIFIER_SYMBOL
                    || tipo == Character.SURROGATE
                    || tipo == Character.PRIVATE_USE
                    || tipo == Character.FORMAT
                    || ponto == '*'
                    || ponto == '_'
                    || ponto == '~'
                    || ponto == '`';
            if (!descartar) {
                limpo.appendCodePoint(ponto);
            }
        });
        return limpo.toString().toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        String lista = tabelas().stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    /**
     * Massa base da integração (08, Dados e ambiente de teste): usuário "organizador", local "Fair Play", avulso 2500
     * e mensalidade 12000 desde 2026-12-01 (vencimento dia 10), dias de jogo "quinta-feira" desde 2026-12-01.
     *
     * @return id do local "Fair Play"
     */
    long massaBase() {
        jdbc.sql("insert into usuario (login, hash_senha, ativo) values ('organizador', '$argon2id$v=19$teste', true)")
                .update();
        long fairPlay = local("Fair Play");
        configuracaoValor("avulso", 2500, null, DEZ_01);
        configuracaoValor("mensalidade", 12000, 10, DEZ_01);
        jdbc.sql("insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias)")
                .param("desde", DEZ_01)
                .param("dias", (short) QUINTA)
                .update();
        return fairPlay;
    }

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", chave(nome))
                .query(Long.class)
                .single();
    }

    /** Preenche o perfil do local com endereço, observações e contatos fictícios (RN-79). */
    void perfilDoLocal(long localId, String endereco, String observacoes, String email, String site) {
        jdbc.sql("""
                        update local set endereco = :endereco, observacoes = :observacoes,
                          contato_telefone = '1133334444', contato_whatsapp = '11988887777',
                          contato_email = :email, contato_site = :site, contato_instagram = 'fairplay.exemplo'
                        where id = :id
                        """)
                .param("endereco", endereco)
                .param("observacoes", observacoes)
                .param("email", email)
                .param("site", site)
                .param("id", localId)
                .update();
    }

    long fotoDoLocal(long localId, String legenda, byte[] exibicao, byte[] miniatura) {
        return jdbc.sql("""
                        insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime,
                          largura, altura)
                        values (:local, :legenda, :exibicao, 'image/jpeg', :miniatura, 'image/jpeg', 40, 30)
                        returning id
                        """)
                .param("local", localId)
                .param("legenda", legenda)
                .param("exibicao", exibicao)
                .param("miniatura", miniatura)
                .query(Long.class)
                .single();
    }

    long configuracaoValor(String tipo, long valorCentavos, Integer diaVencimento, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values (:tipo, :valor, :dia, :desde) returning id
                        """)
                .param("tipo", tipo)
                .param("valor", valorCentavos)
                .param("dia", diaVencimento)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    void apagarConfiguracoesDeAvulso() {
        jdbc.sql("delete from configuracao_valor where tipo = 'avulso'").update();
    }

    long idDaConfiguracaoAvulso(LocalDate desde) {
        return jdbc.sql("select id from configuracao_valor where tipo = 'avulso' and vigente_desde = :desde")
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    long avulso(String nome) {
        return jogador(nome, "avulso", "linha", true);
    }

    long mensalista(String nome) {
        return jogador(nome, "mensalista", "linha", true);
    }

    long jogador(String nome, String tipo, String posicaoPadrao, boolean ativo) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)
                        values (:nome, :chave, :tipo, :posicao, :ativo) returning id
                        """)
                .param("nome", nome)
                .param("chave", chave(nome))
                .param("tipo", tipo)
                .param("posicao", posicaoPadrao)
                .param("ativo", ativo)
                .query(Long.class)
                .single();
    }

    long apelido(long jogadorId, String texto, String origem) {
        return jdbc.sql("""
                        insert into jogador_apelido (jogador_id, texto, texto_chave, origem)
                        values (:jogador, :texto, :chave, :origem) returning id
                        """)
                .param("jogador", jogadorId)
                .param("texto", texto)
                .param("chave", chave(texto))
                .param("origem", origem)
                .query(Long.class)
                .single();
    }

    /** Os seis contatos do jogador, já na forma normalizada (INV-44). */
    void contatosDoJogador(
            long jogadorId,
            String telefone,
            String email,
            String whatsapp,
            String instagram,
            String linkedin,
            String facebook) {
        jdbc.sql("""
                        update jogador set contato_telefone = :telefone, contato_email = :email,
                          contato_whatsapp = :whatsapp, contato_instagram = :instagram,
                          contato_linkedin = :linkedin, contato_facebook = :facebook
                        where id = :id
                        """)
                .param("telefone", telefone)
                .param("email", email)
                .param("whatsapp", whatsapp)
                .param("instagram", instagram)
                .param("linkedin", linkedin)
                .param("facebook", facebook)
                .param("id", jogadorId)
                .update();
    }

    void fotoDoJogador(long jogadorId, byte[] exibicao, byte[] miniatura) {
        jdbc.sql("""
                        insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime,
                          largura, altura)
                        values (:jogador, :exibicao, 'image/jpeg', :miniatura, 'image/jpeg', 40, 30)
                        """)
                .param("jogador", jogadorId)
                .param("exibicao", exibicao)
                .param("miniatura", miniatura)
                .update();
    }

    /** Benefício ativo do jogador (RN-82), como o UC-17 gravaria. Substitui o que houver. */
    void beneficio(long jogadorId, int percentual, String contribuicao) {
        jdbc.sql("""
                        insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)
                        values (:jogador, :percentual, :contribuicao, :desde)
                        on conflict (jogador_id) do update
                          set percentual = excluded.percentual, contribuicao = excluded.contribuicao,
                              atualizado_em = now()
                        """)
                .param("jogador", jogadorId)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("desde", DEZ_01)
                .update();
    }

    long jogoAberto(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', 'aberto', true) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    long jogoMigrado(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'migracao', 'conferido', null) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    /**
     * Jogo de sistema conferido, como o UC-05 deixaria: situação conferido e uma versão atual da lista com o texto.
     *
     * @return id da versão atual
     */
    long conferir(long jogoId, String texto, OffsetDateTime confirmadaEm) {
        jdbc.sql("update jogo set situacao = 'conferido' where id = :id").param("id", jogoId).update();
        return versaoLista(jogoId, texto, confirmadaEm, null);
    }

    long versaoLista(long jogoId, String texto, OffsetDateTime confirmadaEm, OffsetDateTime substituidaEm) {
        return jdbc.sql("""
                        insert into versao_lista (jogo_id, texto, confirmada_em, substituida_em)
                        values (:jogo, :texto, :confirmada, :substituida) returning id
                        """)
                .param("jogo", jogoId)
                .param("texto", texto)
                .param("confirmada", confirmadaEm)
                .param("substituida", substituidaEm)
                .query(Long.class)
                .single();
    }

    void presenca(long jogoId, long jogadorId, String secao, Integer numero, String nomeComoEscrito, String situacao) {
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)
                        values (:jogo, :jogador, :secao, :numero, :nome, :situacao)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("secao", secao)
                .param("numero", numero)
                .param("nome", nomeComoEscrito)
                .param("situacao", situacao)
                .update();
    }

    String situacaoDoJogo(long jogoId) {
        return jdbc.sql("select situacao from jogo where id = :id")
                .param("id", jogoId)
                .query(String.class)
                .single();
    }

    Long idDoJogador(String nome) {
        return jdbc.sql("select id from jogador where nome = :nome")
                .param("nome", nome)
                .query(Long.class)
                .optional()
                .orElse(null);
    }

    Map<String, Object> linhaDoJogador(long jogadorId) {
        return jdbc.sql("select nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo from jogador where id = :id")
                .param("id", jogadorId)
                .query()
                .singleRow();
    }

    /** Apelidos do jogador como "texto|origem", em ordem de texto. */
    List<String> apelidos(long jogadorId) {
        return jdbc.sql("select texto || '|' || origem from jogador_apelido where jogador_id = :id order by texto")
                .param("id", jogadorId)
                .query(String.class)
                .list();
    }

    /** Apelidos de origem lista gravados, como "texto|nome do jogador", em ordem de texto. */
    List<String> apelidosDeLista() {
        return jdbc.sql("""
                        select a.texto || '|' || j.nome from jogador_apelido a join jogador j on j.id = a.jogador_id
                        where a.origem = 'lista' order by a.texto
                        """)
                .query(String.class)
                .list();
    }

    List<Map<String, Object>> presencas(long jogoId) {
        return jdbc.sql("""
                        select j.nome as jogador, p.secao, p.numero, p.nome_como_escrito, p.situacao, p.anotacao
                        from presenca p join jogador j on j.id = p.jogador_id
                        where p.jogo_id = :jogo order by j.nome
                        """)
                .param("jogo", jogoId)
                .query()
                .listOfRows();
    }

    List<Map<String, Object>> cobrancasDoJogo(long jogoId) {
        return jdbc.sql("""
                        select j.nome as jogador, c.tipo, c.valor_cheio_centavos, c.beneficio_percentual,
                          c.beneficio_contribuicao, c.valor_centavos, c.isenta, c.vencimento, c.configuracao_id,
                          c.situacao, c.id
                        from cobranca c join jogador j on j.id = c.jogador_id
                        where c.jogo_id = :jogo order by j.nome
                        """)
                .param("jogo", jogoId)
                .query()
                .listOfRows();
    }

    long pagamentosDaCobranca(long cobrancaId) {
        return jdbc.sql("select count(*) from pagamento where cobranca_id = :id")
                .param("id", cobrancaId)
                .query(Long.class)
                .single();
    }

    List<Map<String, Object>> versoes(long jogoId) {
        return jdbc.sql("select id, texto, substituida_em from versao_lista where jogo_id = :jogo order by id")
                .param("jogo", jogoId)
                .query()
                .listOfRows();
    }

    /** "Nada gravado": contagem de linhas de cada tabela do esquema (08, Convenções). */
    Map<String, Long> contagens() {
        Map<String, Long> contagens = new TreeMap<>();
        for (String tabela : tabelas()) {
            contagens.put(
                    tabela,
                    jdbc.sql("select count(*) from \"" + tabela + "\"")
                            .query(Long.class)
                            .single());
        }
        return contagens;
    }

    /**
     * Falha de gravação forçada (ADR-10): gatilho {@code before insert} que levanta erro na tabela. O teste remove o
     * gatilho com {@link #removerGatilhoDeFalha(String)}.
     */
    void criarGatilhoDeFalha(String tabela) {
        jdbc.sql("""
                        create or replace function falha_forcada_teste() returns trigger language plpgsql as $$
                        begin
                          raise exception 'falha forçada pelo teste em %', tg_table_name;
                        end $$
                        """)
                .update();
        jdbc.sql("create trigger falha_forcada_teste before insert on " + tabela
                        + " for each row execute function falha_forcada_teste()")
                .update();
    }

    void removerGatilhoDeFalha(String tabela) {
        jdbc.sql("drop trigger if exists falha_forcada_teste on " + tabela).update();
    }

    private List<String> tabelas() {
        return jdbc.sql("""
                        select table_name from information_schema.tables
                        where table_schema = 'public' and table_type = 'BASE TABLE'
                          and table_name <> 'flyway_schema_history'
                        order by table_name
                        """)
                .query(String.class)
                .list();
    }
}
