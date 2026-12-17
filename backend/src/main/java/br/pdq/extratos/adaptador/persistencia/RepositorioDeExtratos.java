package br.pdq.extratos.adaptador.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code extrato_arquivo}, {@code extrato}, {@code leitura_extrato} e {@code extrato_entrada} (C-08, ADR-03,
 * ADR-05). O arquivo nunca é apagado (RNF-15); as colunas {@code lida_*} nunca mudam depois de gravadas (INV-34).
 */
@Repository
public class RepositorioDeExtratos {

    public record Extrato(long id, String sha256, String nomeArquivo, OffsetDateTime enviadoEm) {}

    public record Arquivo(byte[] conteudo, String tipoMime) {}

    /** Tentativa de leitura de um arquivo (ADR-05). */
    public record Leitura(
            long id, String versao, String situacao, String resultado, String erroCodigo, OffsetDateTime iniciadaEm) {}

    /** Entrada gravada, com o dado lido e o corrigido (INV-34). */
    public record Entrada(
            long id,
            long extratoId,
            int indiceLeitura,
            LocalDate lidaData,
            String lidaPagador,
            long lidaValorCentavos,
            String lidaDescricao,
            LocalDate corrigidaData,
            String corrigidaPagador,
            Long corrigidaValorCentavos,
            String identidadeChave,
            int ocorrencia,
            String situacao,
            Long jogadorPagadorId,
            String nomeDoJogadorPagador,
            String motivoIgnorada) {}

    /** Entrada nova a gravar na confirmação. */
    public record NovaEntrada(
            long extratoId,
            int indiceLeitura,
            LocalDate lidaData,
            String lidaPagador,
            long lidaValorCentavos,
            String lidaDescricao,
            LocalDate corrigidaData,
            String corrigidaPagador,
            Long corrigidaValorCentavos,
            String identidadeChave,
            int ocorrencia,
            String situacao,
            Long jogadorPagadorId,
            String motivoIgnorada) {}

    /** Pagamento ligado a uma entrada, para mostrar as entradas já decididas. */
    public record PagamentoDaEntrada(long entradaId, long cobrancaId, long valorCentavos) {}

    private static final String ENTRADAS = """
            select e.id, e.extrato_id, e.indice_leitura, e.lida_data, e.lida_pagador, e.lida_valor_centavos,
                   e.lida_descricao, e.corrigida_data, e.corrigida_pagador, e.corrigida_valor_centavos,
                   e.identidade_chave, e.ocorrencia, e.situacao, e.jogador_pagador_id, j.nome as nome_do_pagador,
                   e.motivo_ignorada
              from extrato_entrada e
              left join jogador j on j.id = e.jogador_pagador_id
            """;

    private final JdbcClient jdbc;

    public RepositorioDeExtratos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- arquivo e extrato ----------

    /** Guarda o conteúdo uma vez só por SHA-256 (ADR-03). */
    public void guardarArquivo(String sha256, byte[] conteudo, String tipoMime, OffsetDateTime recebidoEm) {
        jdbc.sql("""
                        insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes, recebido_em)
                        values (:sha, :conteudo, :tipo, :tamanho, :recebido)
                        on conflict (sha256) do nothing
                        """)
                .param("sha", sha256)
                .param("conteudo", conteudo)
                .param("tipo", tipoMime)
                .param("tamanho", (long) conteudo.length)
                .param("recebido", recebidoEm)
                .update();
    }

    /** Trava a linha do arquivo, para que duas leituras do mesmo conteúdo não comecem juntas. */
    public void travarArquivo(String sha256) {
        jdbc.sql("select sha256 from extrato_arquivo where sha256 = :sha for update")
                .param("sha", sha256)
                .query(String.class)
                .optional();
    }

    public Optional<Arquivo> arquivo(String sha256) {
        return jdbc.sql("select conteudo, tipo_mime from extrato_arquivo where sha256 = :sha")
                .param("sha", sha256)
                .query((rs, n) -> new Arquivo(rs.getBytes("conteudo"), rs.getString("tipo_mime")))
                .optional();
    }

    public long inserirExtrato(String sha256, String nomeArquivo, OffsetDateTime enviadoEm) {
        return jdbc.sql("""
                        insert into extrato (arquivo_sha256, nome_arquivo, enviado_em)
                        values (:sha, :nome, :enviado) returning id
                        """)
                .param("sha", sha256)
                .param("nome", nomeArquivo)
                .param("enviado", enviadoEm)
                .query(Long.class)
                .single();
    }

    public Optional<Extrato> extrato(long id) {
        return jdbc.sql("select id, arquivo_sha256, nome_arquivo, enviado_em from extrato where id = :id")
                .param("id", id)
                .query(RepositorioDeExtratos::extrato)
                .optional();
    }

    /** Trava a linha do extrato no início da confirmação (CT-API-39, P-28). */
    public Optional<Extrato> travarExtrato(long id) {
        return jdbc.sql("select id, arquivo_sha256, nome_arquivo, enviado_em from extrato where id = :id for update")
                .param("id", id)
                .query(RepositorioDeExtratos::extrato)
                .optional();
    }

    /** Extratos do mais recente ao mais antigo. */
    public List<Extrato> extratos() {
        return jdbc.sql(
                        "select id, arquivo_sha256, nome_arquivo, enviado_em from extrato order by enviado_em desc, id desc")
                .query(RepositorioDeExtratos::extrato)
                .list();
    }

    // ---------- leitura (ADR-05) ----------

    /** Tentativas de leitura do arquivo, em ordem de id. */
    public List<Leitura> leituras(String sha256) {
        return jdbc.sql("""
                        select id, versao_leitura, situacao, resultado::text as resultado, erro_codigo, iniciada_em
                          from leitura_extrato where arquivo_sha256 = :sha order by id
                        """)
                .param("sha", sha256)
                .query((rs, n) -> new Leitura(
                        rs.getLong("id"),
                        rs.getString("versao_leitura"),
                        rs.getString("situacao"),
                        rs.getString("resultado"),
                        rs.getString("erro_codigo"),
                        rs.getObject("iniciada_em", OffsetDateTime.class)))
                .list();
    }

    public long iniciarLeitura(String sha256, String versao, OffsetDateTime iniciadaEm) {
        return jdbc.sql("""
                        insert into leitura_extrato (arquivo_sha256, versao_leitura, situacao, iniciada_em)
                        values (:sha, :versao, 'lendo', :inicio) returning id
                        """)
                .param("sha", sha256)
                .param("versao", versao)
                .param("inicio", iniciadaEm)
                .query(Long.class)
                .single();
    }

    /** Guarda o resultado. Só muda a leitura ainda {@code lendo} daquele arquivo. */
    public int concluirLeitura(long id, String sha256, String resultadoJson, OffsetDateTime concluidaEm) {
        return jdbc.sql("""
                        update leitura_extrato
                           set situacao = 'concluida', resultado = cast(:resultado as jsonb), concluida_em = :fim
                         where id = :id and arquivo_sha256 = :sha and situacao = 'lendo'
                        """)
                .param("id", id)
                .param("sha", sha256)
                .param("resultado", resultadoJson)
                .param("fim", concluidaEm)
                .update();
    }

    public int falharLeitura(long id, String sha256, String erroCodigo, OffsetDateTime concluidaEm) {
        return jdbc.sql("""
                        update leitura_extrato set situacao = 'falhou', erro_codigo = :erro, concluida_em = :fim
                         where id = :id and arquivo_sha256 = :sha and situacao = 'lendo'
                        """)
                .param("id", id)
                .param("sha", sha256)
                .param("erro", erroCodigo)
                .param("fim", concluidaEm)
                .update();
    }

    /** Leituras {@code lendo} começadas antes do instante dado viram {@code falhou} (subida do servidor, ADR-05). */
    public int falharInterrompidas(OffsetDateTime iniciadasAntes, String erroCodigo, OffsetDateTime agora) {
        return jdbc.sql("""
                        update leitura_extrato set situacao = 'falhou', erro_codigo = :erro, concluida_em = :agora
                         where situacao = 'lendo' and iniciada_em < :limite
                        """)
                .param("erro", erroCodigo)
                .param("agora", agora)
                .param("limite", iniciadasAntes)
                .update();
    }

    // ---------- entradas ----------

    /** Entradas gravadas com as identidades pedidas, de qualquer extrato (RN-48). */
    public List<Entrada> entradasComIdentidades(Collection<String> identidades) {
        if (identidades.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(ENTRADAS + " where e.identidade_chave in (:identidades) order by e.id")
                .param("identidades", identidades)
                .query(RepositorioDeExtratos::entrada)
                .list();
    }

    /** Entradas gravadas nas datas pedidas, de qualquer extrato (possível repetição, ADR-06). */
    public List<Entrada> entradasNasDatas(Collection<LocalDate> datas) {
        if (datas.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(ENTRADAS + " where e.lida_data in (:datas) order by e.id")
                .param("datas", datas)
                .query(RepositorioDeExtratos::entrada)
                .list();
    }

    /** Entradas gravadas deste extrato, na ordem da leitura. */
    public List<Entrada> entradasDoExtrato(long extratoId) {
        return jdbc.sql(ENTRADAS + " where e.extrato_id = :extrato order by e.indice_leitura, e.id")
                .param("extrato", extratoId)
                .query(RepositorioDeExtratos::entrada)
                .list();
    }

    public List<PagamentoDaEntrada> pagamentosDasEntradas(Collection<Long> entradas) {
        if (entradas.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        select extrato_entrada_id, cobranca_id, valor_centavos from pagamento
                         where extrato_entrada_id in (:entradas) order by id
                        """)
                .param("entradas", entradas)
                .query((rs, n) -> new PagamentoDaEntrada(
                        rs.getLong("extrato_entrada_id"), rs.getLong("cobranca_id"), rs.getLong("valor_centavos")))
                .list();
    }

    public long inserirEntrada(NovaEntrada entrada, OffsetDateTime gravadaEm) {
        return jdbc.sql("""
                        insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador,
                          lida_valor_centavos, lida_descricao, corrigida_data, corrigida_pagador,
                          corrigida_valor_centavos, identidade_chave, ocorrencia, situacao, jogador_pagador_id,
                          motivo_ignorada, gravada_em)
                        values (:extrato, :indice, :data, :pagador, :valor, :descricao, :corrigidaData,
                          :corrigidoPagador, :corrigidoValor, :identidade, :ocorrencia, :situacao, :jogador,
                          :motivo, :gravada)
                        returning id
                        """)
                .param("extrato", entrada.extratoId())
                .param("indice", entrada.indiceLeitura())
                .param("data", entrada.lidaData())
                .param("pagador", entrada.lidaPagador())
                .param("valor", entrada.lidaValorCentavos())
                .param("descricao", entrada.lidaDescricao())
                .param("corrigidaData", entrada.corrigidaData())
                .param("corrigidoPagador", entrada.corrigidaPagador())
                .param("corrigidoValor", entrada.corrigidaValorCentavos())
                .param("identidade", entrada.identidadeChave())
                .param("ocorrencia", entrada.ocorrencia())
                .param("situacao", entrada.situacao())
                .param("jogador", entrada.jogadorPagadorId())
                .param("motivo", entrada.motivoIgnorada())
                .param("gravada", gravadaEm)
                .query(Long.class)
                .single();
    }

    /** Decide uma entrada pendente (UC-10 A3). O dado lido não muda (INV-34). */
    public int decidirPendente(
            long entradaId,
            String situacao,
            LocalDate corrigidaData,
            String corrigidaPagador,
            Long corrigidaValorCentavos,
            Long jogadorPagadorId,
            String motivoIgnorada) {
        return jdbc.sql("""
                        update extrato_entrada
                           set situacao = :situacao, corrigida_data = :data, corrigida_pagador = :pagador,
                               corrigida_valor_centavos = :valor, jogador_pagador_id = :jogador,
                               motivo_ignorada = :motivo
                         where id = :id and situacao = 'pendente'
                        """)
                .param("id", entradaId)
                .param("situacao", situacao)
                .param("data", corrigidaData)
                .param("pagador", corrigidaPagador)
                .param("valor", corrigidaValorCentavos)
                .param("jogador", jogadorPagadorId)
                .param("motivo", motivoIgnorada)
                .update();
    }

    private static Extrato extrato(ResultSet rs, int n) throws SQLException {
        return new Extrato(
                rs.getLong("id"),
                rs.getString("arquivo_sha256"),
                rs.getString("nome_arquivo"),
                rs.getObject("enviado_em", OffsetDateTime.class));
    }

    private static Entrada entrada(ResultSet rs, int n) throws SQLException {
        return new Entrada(
                rs.getLong("id"),
                rs.getLong("extrato_id"),
                rs.getInt("indice_leitura"),
                rs.getObject("lida_data", LocalDate.class),
                rs.getString("lida_pagador"),
                rs.getLong("lida_valor_centavos"),
                rs.getString("lida_descricao"),
                rs.getObject("corrigida_data", LocalDate.class),
                rs.getString("corrigida_pagador"),
                rs.getObject("corrigida_valor_centavos", Long.class),
                rs.getString("identidade_chave"),
                rs.getInt("ocorrencia"),
                rs.getString("situacao"),
                rs.getObject("jogador_pagador_id", Long.class),
                rs.getString("nome_do_pagador"),
                rs.getString("motivo_ignorada"));
    }
}
