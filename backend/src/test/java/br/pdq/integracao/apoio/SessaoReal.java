package br.pdq.integracao.apoio;

import br.pdq.acesso.dominio.Papel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Sessão do organizador no servidor real (porta aleatória), obtida pelo login de CT-API-01. O usuário é gravado
 * direto no banco de teste e a sessão aberta pela rota de teste {@code /__teste/entrar}.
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
        jdbc.update("insert into usuario (email, ativo) values (?, true)", RequisicaoOrganizador.LOGIN);
        Long id =
                jdbc.queryForObject("select id from usuario where email = ?", Long.class, RequisicaoOrganizador.LOGIN);
        for (Papel papel : Papel.values()) {
            jdbc.update("insert into usuario_papel (usuario_id, papel) values (?, ?)", id, papel.codigo());
        }
        jdbc.update("insert into jogo_organizador select ?, id from jogo", id);
        jdbc.update("insert into local_administrador select ?, id from local", id);
        SessaoReal sessao = new SessaoReal(new ClienteHttpBruto(porta));
        ClienteHttpBruto.Resposta login =
                sessao.pedir("GET", "/__teste/entrar?email=" + RequisicaoOrganizador.LOGIN, Map.of(), null);
        if (login.status() != 204) {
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
}
