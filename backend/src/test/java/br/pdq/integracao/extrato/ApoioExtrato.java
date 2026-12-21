package br.pdq.integracao.extrato;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração do extrato (UC-10). Os dados de outros casos de uso
 * (usuário, jogador, apelido, foto, contatos, local, jogo, configuração, cobrança, pagamento em dinheiro, pendência,
 * benefício) são gravados direto nas tabelas, para que esta fatia não dependa das outras. Os dados do próprio UC-10
 * (extrato, leitura, entradas) nascem pela API, salvo onde o CT pede inserção direta.
 */
final class ApoioExtrato {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int QUINTA = 1 << 3;

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate DEZ_03 = LocalDate.of(2026, 12, 3);

    static final LocalDate DEZ_05 = LocalDate.of(2026, 12, 5);

    static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    static final LocalDate DEZ_15 = LocalDate.of(2026, 12, 15);

    static final LocalDate JAN_01 = LocalDate.of(2027, 1, 1);

    static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);

    private final JdbcClient jdbc;

    long fairPlay;

    long configuracaoAvulso;

    long configuracaoMensalidade;

    ApoioExtrato(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- chave de nome e identidade da entrada (ADR-06) ----------

    /**
     * Chave de nome de ADR-06: NFKD, sem acentos, sem emoji e símbolos (So, Sk, Cs, Co, Cf) e sem {@code * _ ~ `},
     * minúsculas, espaços das pontas fora e sequências de espaço trocadas por um só.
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

    /** Chave de nome sem pontuação: só letra, dígito e espaço, com os espaços juntados (ADR-06). */
    static String chaveSemPontuacao(String texto) {
        if (texto == null) {
            return "";
        }
        String semPontuacao = chave(texto).replaceAll("[^\\p{L}\\p{N} ]", "");
        return semPontuacao.strip().replaceAll(" +", " ");
    }

    /**
     * Identidade da entrada (RN-48, ADR-06): SHA-256 de {@code data ISO | valor em centavos | chave do pagador sem
     * pontuação | chave da descrição sem pontuação}, sempre do dado lido. Premissa do teste: hexadecimal minúsculo e
     * pagador nulo como texto vazio (ver Pendências do passo 9).
     */
    static String identidade(LocalDate data, long valorCentavos, String pagador, String descricao) {
        String texto =
                data + "|" + valorCentavos + "|" + chaveSemPontuacao(pagador) + "|" + chaveSemPontuacao(descricao);
        return sha256(texto.getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException(erro);
        }
    }

    // ---------- massa base ----------

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        String lista = tabelas().stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    /**
     * Massa base da integração (08, Dados e ambiente de teste): usuário "organizador", local "Fair Play", avulso 2500
     * e mensalidade 12000 desde 2026-12-01 (vencimento dia 10), dias de jogo "quinta-feira" desde 2026-12-01.
     */
    void massaBase() {
        jdbc.sql("insert into usuario (email, ativo) values ('organizador', true)")
                .update();
        fairPlay = local("Fair Play");
        configuracaoAvulso = configuracaoValor("avulso", 2500, null, DEZ_01);
        configuracaoMensalidade = configuracaoValor("mensalidade", 12000, 10, DEZ_01);
        jdbc.sql("insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias)")
                .param("desde", DEZ_01)
                .param("dias", (short) QUINTA)
                .update();
    }

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", chave(nome))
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

    // ---------- jogadores ----------

    long avulso(String nome) {
        return jogador(nome, "avulso", null);
    }

    long mensalista(String nome) {
        return jogador(nome, "mensalista", null);
    }

    long jogador(String nome, String tipo, Long convidanteId) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo)
                        values (:nome, :chave, :tipo, 'linha', :convidante, true) returning id
                        """)
                .param("nome", nome)
                .param("chave", chave(nome))
                .param("tipo", tipo)
                .param("convidante", convidanteId)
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

    /** Apelidos do jogador como "texto|origem", em ordem de texto. */
    List<String> apelidos(long jogadorId) {
        return jdbc.sql("select texto || '|' || origem from jogador_apelido where jogador_id = :id order by texto")
                .param("id", jogadorId)
                .query(String.class)
                .list();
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

    void fotoDoLocal(long localId, String legenda, byte[] exibicao, byte[] miniatura) {
        jdbc.sql("""
                        insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime,
                          largura, altura)
                        values (:local, :legenda, :exibicao, 'image/jpeg', :miniatura, 'image/jpeg', 40, 30)
                        """)
                .param("local", localId)
                .param("legenda", legenda)
                .param("exibicao", exibicao)
                .param("miniatura", miniatura)
                .update();
    }

    // ---------- jogos e cobranças ----------

    long jogoConferido(LocalDate data) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', 'conferido', true) returning id
                        """)
                .param("data", data)
                .param("local", fairPlay)
                .query(Long.class)
                .single();
    }

    /** Cobrança de avulso aberta, sem benefício, como o UC-05 gravaria. */
    long cobrancaAvulso(long jogadorId, long jogoId, long valorCentavos, LocalDate vencimento) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,
                          vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, :valor, :valor, :vencimento, :configuracao, 'aberta',
                          :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoAvulso)
                .param("gerada", OffsetDateTime.parse("2026-12-01T10:00:00-03:00"))
                .query(Long.class)
                .single();
    }

    /** Cobrança de avulso no dia do jogo, com um jogo conferido só para ela. */
    long cobrancaAvulsoNoJogo(long jogadorId, LocalDate dataDoJogo, long valorCentavos) {
        return cobrancaAvulso(jogadorId, jogoConferido(dataDoJogo), valorCentavos, dataDoJogo);
    }

    /** Mensalidade aberta, sem benefício, como o UC-08 gravaria. {@code mes} é o primeiro dia do mês. */
    long mensalidade(long jogadorId, LocalDate mes, long valorCentavos, LocalDate vencimento) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos,
                          vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :valor, :valor, :vencimento, :configuracao, 'aberta',
                          :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoMensalidade)
                .param("gerada", OffsetDateTime.parse("2026-12-01T10:00:00-03:00"))
                .query(Long.class)
                .single();
    }

    /** Cobrança de avulso isenta (benefício de 100%): valor 0, nasce paga e sem pagamento (INV-53). */
    long cobrancaIsenta(long jogadorId, LocalDate dataDoJogo) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual,
                          beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, 2500, 100, 'organiza a lista', 0, :vencimento,
                          :configuracao, 'paga', :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoConferido(dataDoJogo))
                .param("vencimento", dataDoJogo)
                .param("configuracao", configuracaoAvulso)
                .param("gerada", OffsetDateTime.parse("2026-12-01T10:00:00-03:00"))
                .query(Long.class)
                .single();
    }

    /**
     * Pagamento em dinheiro, como o UC-09 gravaria. Se quita a cobrança, ela passa a paga.
     *
     * @return id do pagamento
     */
    long pagamentoEmDinheiro(long cobrancaId, long valorCentavos, LocalDate data) {
        long id = jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma)
                        values (:cobranca, :data, :valor, 'dinheiro') returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
        jdbc.sql("""
                        update cobranca c set situacao = 'paga'
                        where c.id = :id and c.situacao = 'aberta'
                          and c.valor_centavos <= (select coalesce(sum(p.valor_centavos), 0) from pagamento p
                                                   where p.cobranca_id = c.id)
                        """).param("id", cobrancaId).update();
        return id;
    }

    /** Pendência aberta sobre a cobrança, como o UC-06 gravaria. */
    long pendenciaAberta(long jogoId, long jogadorId, long cobrancaId) {
        return jdbc.sql("""
                        insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)
                        values (:jogo, :jogador, :cobranca, 'saiu da lista', :criada, 'aberta') returning id
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("criada", OffsetDateTime.parse("2026-12-15T10:00:00-03:00"))
                .query(Long.class)
                .single();
    }

    String situacaoDaPendencia(long pendenciaId) {
        return jdbc.sql("select situacao from pendencia where id = :id")
                .param("id", pendenciaId)
                .query(String.class)
                .single();
    }

    long jogoDaCobranca(long cobrancaId) {
        return jdbc.sql("select jogo_id from cobranca where id = :id")
                .param("id", cobrancaId)
                .query(Long.class)
                .single();
    }

    String situacaoDaCobranca(long cobrancaId) {
        return jdbc.sql("select situacao from cobranca where id = :id")
                .param("id", cobrancaId)
                .query(String.class)
                .single();
    }

    /** Pagamentos da cobrança, em ordem de id: data, valor, forma e entrada ligada. */
    List<Map<String, Object>> pagamentosDaCobranca(long cobrancaId) {
        return jdbc.sql("""
                        select id, data, valor_centavos, forma, extrato_entrada_id
                        from pagamento where cobranca_id = :id order by id
                        """).param("id", cobrancaId).query().listOfRows();
    }

    // ---------- extratos, leituras e entradas ----------

    long quantidadeDeArquivos(String sha256) {
        return jdbc.sql("select count(*) from extrato_arquivo where lower(sha256) = lower(:sha)")
                .param("sha", sha256)
                .query(Long.class)
                .single();
    }

    Map<String, Object> arquivo(String sha256) {
        return jdbc.sql("select sha256, conteudo, tipo_mime, tamanho_bytes from extrato_arquivo"
                        + " where lower(sha256) = lower(:sha)")
                .param("sha", sha256)
                .query()
                .singleRow();
    }

    List<Map<String, Object>> extratosDoArquivo(String sha256) {
        return jdbc.sql("select id, nome_arquivo, enviado_em from extrato where lower(arquivo_sha256) = lower(:sha)"
                        + " order by id")
                .param("sha", sha256)
                .query()
                .listOfRows();
    }

    long quantidade(String tabela) {
        return jdbc.sql("select count(*) from \"" + tabela + "\"")
                .query(Long.class)
                .single();
    }

    /** Leituras do arquivo, em ordem de id: situação, versão e código de erro. */
    List<Map<String, Object>> leiturasDoArquivo(String sha256) {
        return jdbc.sql("""
                        select id, situacao, versao_leitura, erro_codigo, iniciada_em, concluida_em
                        from leitura_extrato where lower(arquivo_sha256) = lower(:sha) order by id
                        """).param("sha", sha256).query().listOfRows();
    }

    long leiturasEmAndamento() {
        return jdbc.sql("select count(*) from leitura_extrato where situacao = 'lendo'")
                .query(Long.class)
                .single();
    }

    /**
     * Guarda direto um arquivo e uma leitura concluída com a versão de prompt dada (ADR-05), para provar que leitura de
     * outra versão não é reaproveitada.
     */
    void leituraGuardadaDeOutraVersao(byte[] conteudo, String tipoMime, String versao, String resultadoJson) {
        String sha = sha256(conteudo);
        jdbc.sql("""
                        insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)
                        values (:sha, :conteudo, :tipo, :tamanho)
                        """)
                .param("sha", sha)
                .param("conteudo", conteudo)
                .param("tipo", tipoMime)
                .param("tamanho", (long) conteudo.length)
                .update();
        jdbc.sql("""
                        insert into leitura_extrato (arquivo_sha256, versao_leitura, situacao, resultado, iniciada_em,
                          concluida_em)
                        values (:sha, :versao, 'concluida', cast(:resultado as jsonb), :inicio, :fim)
                        """)
                .param("sha", sha)
                .param("versao", versao)
                .param("resultado", resultadoJson)
                .param("inicio", OffsetDateTime.parse("2026-11-30T10:00:00-03:00"))
                .param("fim", OffsetDateTime.parse("2026-11-30T10:01:00-03:00"))
                .update();
    }

    /** Entradas gravadas, em ordem de id. */
    List<Map<String, Object>> entradas() {
        return jdbc.sql("""
                        select id, extrato_id, indice_leitura, lida_data, lida_pagador, lida_valor_centavos,
                          lida_descricao, corrigida_data, corrigida_pagador, corrigida_valor_centavos,
                          identidade_chave, ocorrencia, situacao, jogador_pagador_id, motivo_ignorada
                        from extrato_entrada order by id
                        """).query().listOfRows();
    }

    /** Pagamentos ligados à entrada, em ordem de id. */
    List<Map<String, Object>> pagamentosDaEntrada(long entradaId) {
        return jdbc.sql("""
                        select id, cobranca_id, data, valor_centavos, forma
                        from pagamento where extrato_entrada_id = :id order by id
                        """).param("id", entradaId).query().listOfRows();
    }

    /** Pares (identidade, ocorrência) repetidos em {@code extrato_entrada}; deve ser sempre zero (INV-33). */
    long identidadesRepetidas() {
        return jdbc.sql("""
                        select count(*) from (select identidade_chave, ocorrencia from extrato_entrada
                          group by identidade_chave, ocorrencia having count(*) > 1) repetidas
                        """).query(Long.class).single();
    }

    /** Insere uma entrada direto no banco (CT-I081, CT-I097), fora da operação de confirmação. */
    void inserirEntrada(
            long extratoId,
            int indiceLeitura,
            LocalDate data,
            String pagador,
            long valorCentavos,
            String descricao,
            String identidadeChave,
            int ocorrencia) {
        jdbc.sql("""
                        insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador,
                          lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao, gravada_em)
                        values (:extrato, :indice, :data, :pagador, :valor, :descricao, :identidade, :ocorrencia,
                          'pendente', :gravada)
                        """)
                .param("extrato", extratoId)
                .param("indice", indiceLeitura)
                .param("data", data)
                .param("pagador", pagador)
                .param("valor", valorCentavos)
                .param("descricao", descricao)
                .param("identidade", identidadeChave)
                .param("ocorrencia", ocorrencia)
                .param("gravada", OffsetDateTime.parse("2026-12-16T10:00:00-03:00"))
                .update();
    }

    // ---------- "nada gravado" e falha forçada ----------

    /** Contagem de linhas de cada tabela do esquema (08, Convenções, "Nada gravado"). */
    Map<String, Long> contagens() {
        Map<String, Long> contagens = new TreeMap<>();
        for (String tabela : tabelas()) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagens.put(tabela, quantidade(tabela));
        }
        return contagens;
    }

    /**
     * Contagens das tabelas de negócio, sem as tabelas técnicas da leitura ({@code extrato_arquivo},
     * {@code extrato}, {@code leitura_extrato}), que podem mudar por envio ou leitura em segundo plano.
     */
    Map<String, Long> contagensDeNegocio() {
        Map<String, Long> contagens = contagens();
        contagens.remove("extrato_arquivo");
        contagens.remove("extrato");
        contagens.remove("leitura_extrato");
        return contagens;
    }

    /** Falha de gravação forçada (ADR-10): gatilho {@code before insert} que levanta erro na tabela. */
    void criarGatilhoDeFalha(String tabela) {
        jdbc.sql("""
                        create or replace function falha_forcada_teste() returns trigger language plpgsql as $$
                        begin
                          raise exception 'falha forçada pelo teste em %', tg_table_name;
                        end $$
                        """).update();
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
                        """).query(String.class).list();
    }
}
