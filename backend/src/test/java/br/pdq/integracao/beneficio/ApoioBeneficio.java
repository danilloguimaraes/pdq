package br.pdq.integracao.beneficio;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração do benefício (UC-17). Grava direto nas tabelas, para que os
 * testes desta fatia não dependam de UC-02 (jogador), UC-05 e UC-06 (avulso), UC-07 (valores), UC-08 (mensalidades) nem
 * UC-09 (pagamento em dinheiro).
 */
final class ApoioBeneficio {

    private static final OffsetDateTime GERADA_EM = OffsetDateTime.parse("2026-12-01T10:00:00-03:00");

    private final JdbcClient jdbc;

    ApoioBeneficio(JdbcClient jdbc) {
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
            contagem.put(
                    tabela,
                    jdbc.sql("select count(*) from \"" + tabela + "\"")
                            .query(Long.class)
                            .single());
        }
        return contagem;
    }

    // ---------------------------------------------------------------- massa

    long jogador(String nome, String tipo) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)
                        values (:nome, :chave, :tipo, 'linha', true) returning id
                        """)
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .param("tipo", tipo)
                .query(Long.class)
                .single();
    }

    long mensalista(String nome) {
        return jogador(nome, "mensalista");
    }

    /** Benefício ativo gravado direto em {@code jogador_beneficio}. */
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

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long configuracaoMensalidade(long valorCentavos, int diaVencimento, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values ('mensalidade', :valor, :dia, :desde) returning id
                        """)
                .param("valor", valorCentavos)
                .param("dia", diaVencimento)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    long configuracaoAvulso(long valorCentavos, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values ('avulso', :valor, null, :desde) returning id
                        """)
                .param("valor", valorCentavos)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    long jogoConferido(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', 'conferido', true) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    /**
     * Mensalidade já gerada (UC-08), gravada direto. Percentual e contribuição nulos para cobrança sem benefício. O
     * valor segue o {@code check} de INV-52.
     */
    long mensalidade(
            long jogadorId,
            LocalDate mes,
            long valorCheioCentavos,
            Integer percentual,
            String contribuicao,
            String situacao,
            LocalDate vencimento,
            long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos,
                            beneficio_percentual, beneficio_contribuicao, valor_centavos, vencimento,
                            configuracao_id, situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :cheio, :percentual, :contribuicao, :valor,
                            :vencimento, :configuracao, :situacao, :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes)
                .param("cheio", valorCheioCentavos)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("valor", valorComBeneficio(valorCheioCentavos, percentual))
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("situacao", situacao)
                .param("gerada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    /** Cobrança de avulso já gerada (UC-05), gravada direto. */
    long avulso(
            long jogadorId,
            long jogoId,
            long valorCheioCentavos,
            Integer percentual,
            String contribuicao,
            String situacao,
            LocalDate vencimento,
            long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual,
                            beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, :cheio, :percentual, :contribuicao, :valor, :vencimento,
                            :configuracao, :situacao, :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("cheio", valorCheioCentavos)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("valor", valorComBeneficio(valorCheioCentavos, percentual))
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("situacao", situacao)
                .param("gerada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    /** Pagamento em dinheiro (UC-09), gravado direto. */
    long pagamentoEmDinheiro(long cobrancaId, LocalDate data, long valorCentavos) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma)
                        values (:cobranca, :data, :valor, 'dinheiro') returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
    }

    /** Valor com benefício em inteiros, meio centavo para cima (RN-83, mesma conta do {@code check} do banco). */
    static long valorComBeneficio(long valorCheioCentavos, Integer percentual) {
        if (percentual == null) {
            return valorCheioCentavos;
        }
        return valorCheioCentavos - (valorCheioCentavos * percentual + 50) / 100;
    }

    // ---------------------------------------------------------------- leitura

    /** Linhas de {@code jogador_beneficio} do jogador (zero ou uma, INV-51). */
    List<Map<String, Object>> beneficios(long jogadorId) {
        return jdbc.sql("""
                        select jogador_id, percentual, contribuicao, desde, atualizado_em
                        from jogador_beneficio where jogador_id = :jogador
                        """).param("jogador", jogadorId).query().listOfRows();
    }

    /** Todas as colunas de todas as cobranças do jogador, por id. */
    List<Map<String, Object>> cobrancas(long jogadorId) {
        return jdbc.sql("select * from cobranca where jogador_id = :jogador order by id")
                .param("jogador", jogadorId)
                .query()
                .listOfRows();
    }

    /** Todas as colunas dos pagamentos das cobranças do jogador, por id. */
    List<Map<String, Object>> pagamentos(long jogadorId) {
        return jdbc.sql("""
                        select p.* from pagamento p join cobranca c on c.id = p.cobranca_id
                        where c.jogador_id = :jogador order by p.id
                        """).param("jogador", jogadorId).query().listOfRows();
    }

    Map<String, Object> cobranca(long cobrancaId) {
        return jdbc.sql("select * from cobranca where id = :id")
                .param("id", cobrancaId)
                .query()
                .singleRow();
    }

    long contarPagamentos(long cobrancaId) {
        return jdbc.sql("select count(*) from pagamento where cobranca_id = :cobranca")
                .param("cobranca", cobrancaId)
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- falha de gravação (RNF-08, E3)

    /** Gatilho {@code before insert on jogador_beneficio} que sempre falha (08, Gatilhos). */
    void criarFalhaAoGravarBeneficio() {
        jdbc.sql("""
                        create function teste_falha_beneficio() returns trigger language plpgsql as $$
                        begin
                            raise exception 'falha de gravação forçada pelo teste';
                        end;
                        $$
                        """).update();
        jdbc.sql("""
                        create trigger teste_falha_beneficio before insert on jogador_beneficio
                        for each row execute function teste_falha_beneficio()
                        """).update();
    }

    void removerFalhaAoGravarBeneficio() {
        jdbc.sql("drop trigger if exists teste_falha_beneficio on jogador_beneficio")
                .update();
        jdbc.sql("drop function if exists teste_falha_beneficio()").update();
    }
}
