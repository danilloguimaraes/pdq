package br.pdq.integracao.apoio;

import java.security.SecureRandom;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

/**
 * Banco limpo e massa base dos testes de integração (08, Dados de teste). Grava direto por SQL, sem passar pelo
 * código de produção, para que o teste de um contrato não dependa dos outros.
 *
 * <p>Usuários: o plano prevê criá-los pelo serviço de CT-CLI-01. Esse serviço ainda não existe; aqui o hash é feito
 * com o mesmo {@link Argon2PasswordEncoder} de ADR-07. A criação pela linha de comando real é provada em CT-I010 e
 * CT-I099.
 */
public final class MassaBase {

    public static final String ORGANIZADOR = "organizador";
    public static final String ANTIGO = "antigo";
    public static final String NINGUEM = "ninguem";

    /** Textos da massa que nenhuma resposta sem sessão pode conter (CT-I002). */
    public static final String[] TEXTOS_SENSIVEIS = {
        "Naaldi",
        "Carlos",
        "Fair Play",
        "2500",
        "25,00",
        "2026-12-10",
        "11987654321",
        "carlos@exemplo.com",
        "carlos.exemplo",
        "Rua das Quadras"
    };

    /** Assinatura PNG: nenhum corpo de resposta sem sessão contém bytes de imagem. */
    public static final byte[] ASSINATURA_PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private static final Argon2PasswordEncoder CODIFICADOR = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private MassaBase() {}

    /** Senha de teste gerada na execução, com 24 caracteres (mínimo de CT-CLI-01: 15). Nunca no repositório. */
    public static String senhaDeTeste() {
        String letras = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        return ALEATORIO
                .ints(24, 0, letras.length())
                .mapToObj(i -> String.valueOf(letras.charAt(i)))
                .collect(Collectors.joining());
    }

    /** Apaga as linhas de todas as tabelas, menos o histórico do Flyway, e reinicia as sequências. */
    public static void limpar(JdbcClient jdbc) {
        String tabelas =
                ContagemTabelas.tabelas(jdbc).stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + tabelas + " restart identity cascade").update();
    }

    public static void criarUsuario(JdbcClient jdbc, String login, String senha, boolean ativo) {
        jdbc.sql("insert into usuario (login, hash_senha, ativo) values (:login, :hash, :ativo)")
                .param("login", login)
                .param("hash", CODIFICADOR.encode(senha))
                .param("ativo", ativo)
                .update();
    }

    /** "organizador" ativo e "antigo" inativo, os dois com a senha dada. */
    public static void criarUsuarios(JdbcClient jdbc, String senha) {
        criarUsuario(jdbc, ORGANIZADOR, senha, true);
        criarUsuario(jdbc, ANTIGO, senha, false);
    }

    /**
     * Massa base sem dados pessoais extras: local "Fair Play", valores vigentes desde 2026-12-01 (avulso 2500,
     * mensalidade 12000 com vencimento dia 10), "Naaldi" e "Carlos" avulsos, jogo de 2026-12-10 e uma cobrança aberta
     * de 2500 centavos de Naaldi.
     */
    public static void criar(JdbcClient jdbc) {
        long local = jdbc.sql("insert into local (nome, nome_chave) values ('Fair Play', 'fair play') returning id")
                .query(Long.class)
                .single();
        long avulso = jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)"
                        + " values ('avulso', 2500, null, date '2026-12-01') returning id")
                .query(Long.class)
                .single();
        jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)"
                        + " values ('mensalidade', 12000, 10, date '2026-12-01')")
                .update();
        long naaldi = jdbc.sql("insert into jogador (nome, nome_chave, tipo) values ('Naaldi', 'naaldi', 'avulso')"
                        + " returning id")
                .query(Long.class)
                .single();
        jdbc.sql("insert into jogador (nome, nome_chave, tipo) values ('Carlos', 'carlos', 'avulso')")
                .update();
        long jogo = jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (date '2026-12-10', :local, 'sistema', 'aberto', true) returning id")
                .param("local", local)
                .query(Long.class)
                .single();
        jdbc.sql(
                        "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos, vencimento,"
                                + " configuracao_id, situacao, gerada_em)"
                                + " values (:jogador, 'avulso', :jogo, 2500, 2500, date '2026-12-10', :config, 'aberta', now())")
                .param("jogador", naaldi)
                .param("jogo", jogo)
                .param("config", avulso)
                .update();
    }

    /** Acrescenta a CT-I002: "Carlos" com foto e contatos; "Fair Play" com endereço e uma foto. */
    public static void acrescentarFotosEContatos(JdbcClient jdbc) {
        byte[] imagem = CatalogoRotas.recurso("imagens/exemplo.png");
        jdbc.sql("update jogador set contato_telefone = '11987654321', contato_whatsapp = '11987654321',"
                        + " contato_email = 'carlos@exemplo.com', contato_instagram = 'carlos.exemplo'"
                        + " where nome = 'Carlos'")
                .update();
        jdbc.sql("insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime, largura,"
                        + " altura) select id, :img, 'image/png', :img, 'image/png', 1, 1 from jogador"
                        + " where nome = 'Carlos'")
                .param("img", imagem)
                .update();
        jdbc.sql("update local set endereco = 'Rua das Quadras, 100' where nome = 'Fair Play'")
                .update();
        jdbc.sql("insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime,"
                        + " largura, altura) select id, null, :img, 'image/png', :img, 'image/png', 1, 1 from local"
                        + " where nome = 'Fair Play'")
                .param("img", imagem)
                .update();
    }
}
