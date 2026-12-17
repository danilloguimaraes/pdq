package br.pdq.integracao.apoio;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;

/**
 * Sessão do organizador no servidor real (porta aleatória), obtida pelo login de CT-API-01. O usuário é gravado
 * direto no banco de teste com hash Argon2id (ADR-07) e senha gerada na execução, nunca no repositório.
 *
 * <p>Premissa: alguma resposta anterior ao login ({@code GET /api/sessao} ou {@code GET /}) entrega o cookie
 * {@code XSRF-TOKEN}, como a SPA precisa para enviar {@code POST /api/sessao}.
 */
public final class SessaoReal {

    private final ClienteHttpBruto cliente;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    private SessaoReal(ClienteHttpBruto cliente) {
        this.cliente = cliente;
    }

    public static SessaoReal entrar(JdbcTemplate jdbc, int porta) {
        String senha = senhaGerada();
        jdbc.update(
                "insert into usuario (login, hash_senha, ativo) values (?, ?, true)",
                RequisicaoOrganizador.LOGIN,
                Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(senha));
        SessaoReal sessao = new SessaoReal(new ClienteHttpBruto(porta));
        sessao.pedir("GET", "/api/sessao", Map.of(), null);
        if (!sessao.cookies.containsKey("XSRF-TOKEN")) {
            sessao.pedir("GET", "/", Map.of(), null);
        }
        String corpo = "{\"login\":\"" + RequisicaoOrganizador.LOGIN + "\",\"senha\":\"" + senha + "\"}";
        ClienteHttpBruto.Resposta login = sessao.pedir(
                "POST",
                "/api/sessao",
                Map.of("Content-Type", "application/json"),
                corpo.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (login.status() != 200) {
            throw new IllegalStateException("Login de teste falhou com " + login.status() + ": " + login.corpoTexto());
        }
        if (!sessao.cookies.containsKey("XSRF-TOKEN")) {
            sessao.pedir("GET", "/api/sessao", Map.of(), null);
        }
        return sessao;
    }

    /** Pedido com o cookie da sessão e, quando houver, o cabeçalho {@code X-XSRF-TOKEN} igual ao cookie. */
    public ClienteHttpBruto.Resposta pedir(
            String metodo, String caminho, Map<String, String> cabecalhos, byte[] corpo) {
        Map<String, String> todos = new LinkedHashMap<>(cabecalhos);
        if (!cookies.isEmpty()) {
            todos.put(
                    "Cookie",
                    cookies.entrySet().stream()
                            .map(c -> c.getKey() + "=" + c.getValue())
                            .collect(Collectors.joining("; ")));
        }
        if (cookies.containsKey("XSRF-TOKEN")) {
            todos.put("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        ClienteHttpBruto.Resposta resposta = cliente.enviar(metodo, caminho, todos, corpo);
        guardarCookies(resposta.cabecalho("Set-Cookie"));
        return resposta;
    }

    private void guardarCookies(List<String> definicoes) {
        for (String definicao : definicoes) {
            String par = definicao.split(";", 2)[0];
            int igual = par.indexOf('=');
            if (igual > 0) {
                String nome = par.substring(0, igual).trim();
                String valor = par.substring(igual + 1).trim();
                if (valor.isEmpty()) {
                    cookies.remove(nome);
                } else {
                    cookies.put(nome, valor);
                }
            }
        }
    }

    private static String senhaGerada() {
        byte[] aleatorio = new byte[24];
        new SecureRandom().nextBytes(aleatorio);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(aleatorio);
    }
}
