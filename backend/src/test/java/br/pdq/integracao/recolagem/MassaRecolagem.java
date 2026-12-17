package br.pdq.integracao.recolagem;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa dos testes de recolagem (UC-06), gravada direto no banco. O que vem de outros casos de uso (jogadores,
 * configurações, jogo conferido pela primeira lista, pagamentos, pendências, benefícios) entra por SQL, sem passar
 * pelos serviços.
 */
final class MassaRecolagem {

    static final LocalDate DATA_JOGO = LocalDate.of(2026, 12, 10);
    static final LocalDate INICIO_VIGENCIA = LocalDate.of(2026, 12, 1);
    static final OffsetDateTime CONFIRMADA_EM = OffsetDateTime.parse("2026-12-10T22:00:00-03:00");
    static final long AVULSO_CENTAVOS = 2500;

    /** Quinta-feira no conjunto de bits de {@code configuracao_dias_jogo} (bit 0 = segunda). */
    private static final int BIT_QUINTA = 1 << 3;

    private final JdbcClient jdbc;

    MassaRecolagem(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway. */
    void limpar() {
        List<String> tabelas = jdbc.sql("select table_name from information_schema.tables"
                        + " where table_schema = 'public' and table_type = 'BASE TABLE'"
                        + " and table_name <> 'flyway_schema_history'")
                .query(String.class)
                .list();
        jdbc.sql("truncate table " + String.join(", ", tabelas) + " restart identity cascade")
                .update();
    }

    /** Massa base do plano: local "Fair Play", avulso 2500 e mensalidade 12000 desde 01/12/2026, quintas-feiras. */
    Base base() {
        long localId = jdbc.sql("insert into local (nome, nome_chave) values ('Fair Play', 'fair play') returning id")
                .query(Long.class)
                .single();
        long avulsoId = jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)"
                        + " values ('avulso', :valor, null, :desde) returning id")
                .param("valor", AVULSO_CENTAVOS)
                .param("desde", INICIO_VIGENCIA)
                .query(Long.class)
                .single();
        jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)"
                        + " values ('mensalidade', 12000, 10, :desde)")
                .param("desde", INICIO_VIGENCIA)
                .update();
        jdbc.sql("insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias)")
                .param("desde", INICIO_VIGENCIA)
                .param("dias", BIT_QUINTA)
                .update();
        return new Base(localId, avulsoId);
    }

    long avulso(String nome) {
        return jdbc.sql("insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)"
                        + " values (:nome, :chave, 'avulso', 'linha', true) returning id")
                .param("nome", nome)
                .param("chave", chave(nome))
                .query(Long.class)
                .single();
    }

    void beneficio(long jogadorId, int percentual, String contribuicao) {
        jdbc.sql("insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)"
                        + " values (:jogador, :percentual, :contribuicao, :desde)")
                .param("jogador", jogadorId)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("desde", LocalDate.of(2026, 12, 15))
                .update();
    }

    long jogoConferido(long localId) {
        return jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (:data, :local, 'sistema', 'conferido', true) returning id")
                .param("data", DATA_JOGO)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    long jogoMigrado(long localId) {
        return jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (:data, :local, 'migracao', 'conferido', null) returning id")
                .param("data", DATA_JOGO)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    long versaoAtual(long jogoId, String texto) {
        return jdbc.sql("insert into versao_lista (jogo_id, texto, confirmada_em, substituida_em)"
                        + " values (:jogo, :texto, :confirmada, null) returning id")
                .param("jogo", jogoId)
                .param("texto", texto)
                .param("confirmada", CONFIRMADA_EM)
                .query(Long.class)
                .single();
    }

    long versaoSubstituida(long jogoId, String texto) {
        return jdbc.sql("insert into versao_lista (jogo_id, texto, confirmada_em, substituida_em)"
                        + " values (:jogo, :texto, :confirmada, :substituida) returning id")
                .param("jogo", jogoId)
                .param("texto", texto)
                .param("confirmada", CONFIRMADA_EM.minusHours(2))
                .param("substituida", CONFIRMADA_EM)
                .query(Long.class)
                .single();
    }

    void presencaNaLinha(long jogoId, long jogadorId, int numero, String nomeComoEscrito) {
        jdbc.sql("insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao, anotacao)"
                        + " values (:jogo, :jogador, 'linha', :numero, :nome, 'presente', null)")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("numero", numero)
                .param("nome", nomeComoEscrito)
                .update();
    }

    void presencaMigrada(long jogoId, long jogadorId) {
        jdbc.sql("insert into presenca (jogo_id, jogador_id, situacao) values (:jogo, :jogador, 'presente')")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .update();
    }

    /** Cobrança de avulso aberta, sem benefício, de 2500 com vencimento na data do jogo. */
    long cobrancaAvulsoAberta(long jogadorId, long jogoId, long configuracaoId) {
        return cobrancaAvulso(jogadorId, jogoId, configuracaoId, null, null, "aberta");
    }

    /** Cobrança isenta (percentual 100): valor 0, paga, sem pagamento (INV-53). */
    long cobrancaAvulsoIsenta(long jogadorId, long jogoId, long configuracaoId, String contribuicao) {
        return cobrancaAvulso(jogadorId, jogoId, configuracaoId, 100, contribuicao, "paga");
    }

    private long cobrancaAvulso(
            long jogadorId,
            long jogoId,
            long configuracaoId,
            Integer percentual,
            String contribuicao,
            String situacao) {
        long valor = percentual == null ? AVULSO_CENTAVOS : AVULSO_CENTAVOS - (AVULSO_CENTAVOS * percentual + 50) / 100;
        return jdbc.sql("insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual,"
                        + " beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em)"
                        + " values (:jogador, 'avulso', :jogo, :cheio, :percentual, :contribuicao, :valor,"
                        + " :vencimento, :configuracao, :situacao, :gerada) returning id")
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("cheio", AVULSO_CENTAVOS)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("valor", valor)
                .param("vencimento", DATA_JOGO)
                .param("configuracao", configuracaoId)
                .param("situacao", situacao)
                .param("gerada", CONFIRMADA_EM)
                .query(Long.class)
                .single();
    }

    /** Pagamento em dinheiro com data 10/12/2026. Ajusta a situação da cobrança para paga quando quita. */
    long pagamentoEmDinheiro(long cobrancaId, long valorCentavos) {
        long id = jdbc.sql("insert into pagamento (cobranca_id, data, valor_centavos, forma)"
                        + " values (:cobranca, :data, :valor, 'dinheiro') returning id")
                .param("cobranca", cobrancaId)
                .param("data", DATA_JOGO)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
        jdbc.sql("update cobranca set situacao = 'paga' where id = :id and valor_centavos ="
                        + " (select sum(valor_centavos) from pagamento where cobranca_id = :id)")
                .param("id", cobrancaId)
                .update();
        return id;
    }

    long pendenciaAberta(long jogoId, long jogadorId, long cobrancaId) {
        return jdbc.sql("insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)"
                        + " values (:jogo, :jogador, :cobranca, 'saiu da lista', :criada, 'aberta') returning id")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("criada", CONFIRMADA_EM)
                .query(Long.class)
                .single();
    }

    /** Resolve a pendência com "manter", como o UC-13 faria. */
    void resolverComManter(long pendenciaId) {
        jdbc.sql("update pendencia set situacao = 'resolvida', resolucao = 'manter', resolvida_em = :quando"
                        + " where id = :id")
                .param("id", pendenciaId)
                .param("quando", OffsetDateTime.parse("2026-12-16T09:00:00-03:00"))
                .update();
    }

    /** Chave de nome de ADR-06, suficiente para os nomes simples desta massa. */
    static String chave(String nome) {
        String semAcento = Normalizer.normalize(nome, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        return semAcento
                .replaceAll("[*_~`]", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
    }

    record Base(long localId, long avulsoId) {}
}
