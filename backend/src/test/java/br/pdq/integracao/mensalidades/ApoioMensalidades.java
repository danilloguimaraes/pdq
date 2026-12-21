package br.pdq.integracao.mensalidades;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração de mensalidades (UC-08). Grava direto nas tabelas, para que
 * os testes desta fatia não dependam de UC-02 e UC-17 (jogador e benefício), UC-04 e UC-05 (jogos e presenças), UC-07
 * (valores e dias de jogo), UC-12 (dispensa) nem UC-15 (jogo migrado).
 */
final class ApoioMensalidades {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int SEGUNDA = 1;

    static final int QUINTA = 1 << 3;

    private final JdbcClient jdbc;

    ApoioMensalidades(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- banco

    /** Tabelas do esquema {@code public}, sem a tabela técnica do Flyway, em ordem alfabética. */
    List<String> tabelas() {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        String lista = tabelas().stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    /** Contagem de todas as tabelas (08, "Nada gravado"). */
    Map<String, Long> contagens() {
        Map<String, Long> contagem = new TreeMap<>();
        for (String tabela : tabelas()) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagem.put(tabela, contar(tabela));
        }
        return contagem;
    }

    long contar(String tabela) {
        return jdbc.sql("select count(*) from \"" + tabela + "\"")
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- massa

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long configuracaoMensalidade(long valorCentavos, int diaVencimento, LocalDate desde) {
        return configuracaoValor("mensalidade", valorCentavos, diaVencimento, desde);
    }

    long configuracaoAvulso(long valorCentavos, LocalDate desde) {
        return configuracaoValor("avulso", valorCentavos, null, desde);
    }

    private long configuracaoValor(String tipo, long valorCentavos, Integer diaVencimento, LocalDate desde) {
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

    void apagarConfiguracoesDeMensalidade() {
        jdbc.sql("delete from configuracao_valor where tipo = 'mensalidade'").update();
    }

    long diasDeJogo(LocalDate desde, int dias) {
        return jdbc.sql(
                        "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias) returning id")
                .param("desde", desde)
                .param("dias", (short) dias)
                .query(Long.class)
                .single();
    }

    void apagarDiasDeJogo() {
        jdbc.sql("delete from configuracao_dias_jogo").update();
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
                .param("chave", nome.toLowerCase())
                .param("tipo", tipo)
                .param("posicao", posicaoPadrao)
                .param("ativo", ativo)
                .query(Long.class)
                .single();
    }

    /** Benefício ativo do jogador (UC-17), gravado direto em {@code jogador_beneficio}. */
    void beneficio(long jogadorId, int percentual, String contribuicao, LocalDate desde) {
        jdbc.sql("""
                        insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)
                        values (:jogador, :percentual, :contribuicao, :desde)
                        """)
                .param("jogador", jogadorId)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("desde", desde)
                .update();
    }

    /** Revogação do benefício (UC-17, CT-API-51): apaga a linha, sem tocar cobrança (RN-85). */
    void revogarBeneficio(long jogadorId) {
        jdbc.sql("delete from jogador_beneficio where jogador_id = :jogador")
                .param("jogador", jogadorId)
                .update();
    }

    long jogoSistema(LocalDate data, long localId, String situacao, boolean contaNasPartidas) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', :situacao, :conta) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .param("situacao", situacao)
                .param("conta", contaNasPartidas)
                .query(Long.class)
                .single();
    }

    long jogoAberto(LocalDate data, long localId) {
        return jogoSistema(data, localId, "aberto", true);
    }

    long jogoConferido(LocalDate data, long localId) {
        return jogoSistema(data, localId, "conferido", true);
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

    void apagarJogo(long jogoId) {
        jdbc.sql("delete from presenca where jogo_id = :jogo")
                .param("jogo", jogoId)
                .update();
        jdbc.sql("delete from versao_lista where jogo_id = :jogo")
                .param("jogo", jogoId)
                .update();
        jdbc.sql("delete from jogo where id = :jogo").param("jogo", jogoId).update();
    }

    /** Lista confirmada (UC-05) com uma presença, gravada direto no banco. */
    void presenca(long jogoId, long jogadorId, String secao, int numero, String nomeComoEscrito, String situacao) {
        Long versoes = jdbc.sql("select count(*) from versao_lista where jogo_id = :jogo")
                .param("jogo", jogoId)
                .query(Long.class)
                .single();
        if (versoes == 0) {
            jdbc.sql("""
                            insert into versao_lista (jogo_id, texto, confirmada_em, substituida_em)
                            values (:jogo, :texto, :confirmada, null)
                            """)
                    .param("jogo", jogoId)
                    .param("texto", "lista do jogo")
                    .param("confirmada", OffsetDateTime.parse("2026-12-11T10:00:00-03:00"))
                    .update();
        }
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao, anotacao)
                        values (:jogo, :jogador, :secao, :numero, :nome, :situacao, null)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("secao", secao)
                .param("numero", numero)
                .param("nome", nomeComoEscrito)
                .param("situacao", situacao)
                .update();
    }

    /** Mensalidade já gerada e dispensada (UC-12), gravada direto no banco. */
    long mensalidadeDispensada(
            long jogadorId, LocalDate mes, long valorCentavos, LocalDate vencimento, long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos,
                            vencimento, configuracao_id, situacao, gerada_em, dispensa_motivo, dispensada_em,
                            dispensa_origem)
                        values (:jogador, 'mensalidade', :mes, :valor, :valor, :vencimento, :configuracao,
                            'dispensada', :gerada, 'mensalista de férias', :dispensada, 'tela')
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("gerada", OffsetDateTime.parse("2026-12-01T10:00:00-03:00"))
                .param("dispensada", LocalDate.of(2026, 12, 5))
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- leitura

    /** Mensalidades de um mês, por jogador. */
    List<Map<String, Object>> mensalidades(LocalDate mes) {
        return jdbc.sql("""
                        select id, jogador_id, valor_cheio_centavos, beneficio_percentual, beneficio_contribuicao,
                               valor_centavos, isenta, vencimento, configuracao_id, situacao, mes_referencia
                        from cobranca where tipo = 'mensalidade' and mes_referencia = :mes order by jogador_id
                        """).param("mes", mes).query().listOfRows();
    }

    List<Map<String, Object>> mensalidadesDoJogador(long jogadorId) {
        return jdbc.sql("""
                        select id, mes_referencia, valor_cheio_centavos, valor_centavos, isenta, situacao
                        from cobranca where tipo = 'mensalidade' and jogador_id = :jogador order by mes_referencia
                        """).param("jogador", jogadorId).query().listOfRows();
    }

    long contarCobrancas(long jogadorId, String tipo) {
        return jdbc.sql("select count(*) from cobranca where jogador_id = :jogador and tipo = :tipo")
                .param("jogador", jogadorId)
                .param("tipo", tipo)
                .query(Long.class)
                .single();
    }

    long contarPagamentos(long cobrancaId) {
        return jdbc.sql("select count(*) from pagamento where cobranca_id = :cobranca")
                .param("cobranca", cobrancaId)
                .query(Long.class)
                .single();
    }

    /** Pares (jogador, mês) com mais de uma mensalidade. Deve ser sempre zero (INV-20). */
    long mensalidadesRepetidas() {
        return jdbc.sql("""
                        select count(*) from (
                            select jogador_id, mes_referencia from cobranca where tipo = 'mensalidade'
                            group by jogador_id, mes_referencia having count(*) > 1) repetidas
                        """).query(Long.class).single();
    }

    // ---------------------------------------------------------------- falha de gravação (RNF-08)

    /**
     * Gatilho que deixa passar a primeira inserção em {@code cobranca} e falha a partir da segunda. A contagem fica
     * numa sequência, que não volta no rollback.
     */
    void criarFalhaNaSegundaCobranca() {
        jdbc.sql("create sequence teste_falha_cobranca_seq").update();
        jdbc.sql("""
                        create function teste_falha_segunda_cobranca() returns trigger language plpgsql as $$
                        begin
                            if nextval('teste_falha_cobranca_seq') >= 2 then
                                raise exception 'falha de gravação forçada pelo teste';
                            end if;
                            return new;
                        end;
                        $$
                        """).update();
        jdbc.sql("""
                        create trigger teste_falha_segunda_cobranca before insert on cobranca
                        for each row execute function teste_falha_segunda_cobranca()
                        """).update();
    }

    void removerFalhaNaSegundaCobranca() {
        jdbc.sql("drop trigger if exists teste_falha_segunda_cobranca on cobranca")
                .update();
        jdbc.sql("drop function if exists teste_falha_segunda_cobranca()").update();
        jdbc.sql("drop sequence if exists teste_falha_cobranca_seq").update();
    }
}
