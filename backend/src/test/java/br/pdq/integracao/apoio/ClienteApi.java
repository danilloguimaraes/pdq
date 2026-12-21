package br.pdq.integracao.apoio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Cliente HTTP/1.1 dos testes de integração, sobre socket, para controlar o cabeçalho {@code Host} (o filtro de
 * C-02 só aceita {@code localhost:8080} e {@code 127.0.0.1:8080}, e o servidor de teste roda em porta aleatória) e
 * os cookies enviados.
 *
 * <p>Guarda os cookies recebidos. O token CSRF segue o contrato de 07: cabeçalho {@code X-XSRF-TOKEN} igual ao cookie
 * {@code XSRF-TOKEN}. Sem cookie emitido pelo servidor, o cliente cria um valor e manda os dois iguais.
 */
public class ClienteApi {

    public static final String HOST_PADRAO = "127.0.0.1:8080";
    public static final String COOKIE_SESSAO = "PDQSESSAO";
    public static final String COOKIE_CSRF = "XSRF-TOKEN";
    public static final String CABECALHO_CSRF = "X-XSRF-TOKEN";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final int porta;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private String host = HOST_PADRAO;

    public ClienteApi(int porta) {
        this.porta = porta;
    }

    public ClienteApi comHost(String novoHost) {
        this.host = novoHost;
        return this;
    }

    public Map<String, String> cookies() {
        return cookies;
    }

    public Optional<String> cookie(String nome) {
        return Optional.ofNullable(cookies.get(nome));
    }

    public void definirCookie(String nome, String valor) {
        cookies.put(nome, valor);
    }

    public void esquecerCookie(String nome) {
        cookies.remove(nome);
    }

    public void esquecerSessao() {
        cookies.remove(COOKIE_SESSAO);
    }

    /** Valor do token CSRF: o do cookie {@code XSRF-TOKEN}, criado no cliente se o servidor ainda não emitiu. */
    public String tokenCsrf() {
        return cookies.computeIfAbsent(COOKIE_CSRF, n -> UUID.randomUUID().toString());
    }

    // ---- atalhos -------------------------------------------------------------------------------------------------

    public Resposta get(String caminho) {
        return pedido("GET", caminho).enviar();
    }

    public Resposta postJson(String caminho, Object corpo) {
        return pedido("POST", caminho).json(corpo).comCsrf().enviar();
    }

    public Resposta putJson(String caminho, Object corpo) {
        return pedido("PUT", caminho).json(corpo).comCsrf().enviar();
    }

    public Resposta delete(String caminho) {
        return pedido("DELETE", caminho).comCsrf().enviar();
    }

    /**
     * Abre a sessão do usuário cadastrado pela rota de teste {@code GET /__teste/entrar} (só no perfil de integração):
     * o resto do caminho do "Entrar com Google" é provado em {@code EntrarComGoogleIT} e {@code LoginComGoogleTest}.
     */
    public Resposta entrar(String email) {
        return pedido("GET", "/__teste/entrar?email=" + email).enviar();
    }

    /** {@code DELETE /api/sessao} (CT-API-03) com o token CSRF. */
    public Resposta sair() {
        return delete("/api/sessao");
    }

    public static ObjectNode objeto() {
        return JSON.createObjectNode();
    }

    public static JsonNode lerJson(String texto) {
        return JSON.readTree(texto);
    }

    public Pedido pedido(String metodo, String caminho) {
        return new Pedido(metodo, caminho);
    }

    /** Pedido em construção. */
    public final class Pedido {
        private final String metodo;
        private final String caminho;
        private final Map<String, String> cabecalhos = new LinkedHashMap<>();
        private byte[] corpo = new byte[0];
        private boolean comCsrf;
        private String csrfDiferente;
        private Map<String, String> cookiesDoPedido;

        private Pedido(String metodo, String caminho) {
            this.metodo = metodo;
            this.caminho = caminho;
        }

        public Pedido json(Object valor) {
            String texto = valor instanceof String s ? s : JSON.writeValueAsString(valor);
            return corpoCru("application/json", texto.getBytes(StandardCharsets.UTF_8));
        }

        public Pedido corpoCru(String tipo, byte[] bytes) {
            cabecalhos.put("Content-Type", tipo);
            this.corpo = bytes;
            return this;
        }

        public Pedido multipart(List<ParteMultipart> partes) {
            String fronteira = "----pdq" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            for (ParteMultipart parte : partes) {
                escrever(saida, "--" + fronteira + "\r\n");
                String disposicao = "Content-Disposition: form-data; name=\"" + parte.nome() + "\"";
                if (parte.nomeDoArquivo() != null) {
                    disposicao += "; filename=\"" + parte.nomeDoArquivo() + "\"";
                }
                escrever(saida, disposicao + "\r\n");
                escrever(saida, "Content-Type: " + parte.tipo() + "\r\n\r\n");
                saida.writeBytes(parte.conteudo());
                escrever(saida, "\r\n");
            }
            escrever(saida, "--" + fronteira + "--\r\n");
            return corpoCru("multipart/form-data; boundary=" + fronteira, saida.toByteArray());
        }

        public Pedido cabecalho(String nome, String valor) {
            cabecalhos.put(nome, valor);
            return this;
        }

        /** Manda {@code X-XSRF-TOKEN} igual ao cookie {@code XSRF-TOKEN}. */
        public Pedido comCsrf() {
            this.comCsrf = true;
            return this;
        }

        /** Manda o cookie {@code XSRF-TOKEN} e um {@code X-XSRF-TOKEN} com outro valor. */
        public Pedido comCsrfDiferente() {
            this.comCsrf = true;
            this.csrfDiferente = "diferente-" + UUID.randomUUID();
            return this;
        }

        /** Usa estes cookies neste pedido, no lugar dos guardados no cliente. */
        public Pedido comCookies(Map<String, String> cookiesFixos) {
            this.cookiesDoPedido = cookiesFixos;
            return this;
        }

        public Resposta enviar() {
            Map<String, String> enviados = new LinkedHashMap<>(cookiesDoPedido != null ? cookiesDoPedido : cookies);
            if (comCsrf) {
                String token = cookiesDoPedido != null && enviados.containsKey(COOKIE_CSRF)
                        ? enviados.get(COOKIE_CSRF)
                        : tokenCsrf();
                enviados.put(COOKIE_CSRF, token);
                cabecalhos.put(CABECALHO_CSRF, csrfDiferente != null ? csrfDiferente : token);
            }
            if (!enviados.isEmpty()) {
                List<String> pares = new ArrayList<>();
                enviados.forEach((n, v) -> pares.add(n + "=" + v));
                cabecalhos.put("Cookie", String.join("; ", pares));
            }
            Resposta resposta = trocar(metodo, caminho, cabecalhos, corpo);
            if (cookiesDoPedido == null) {
                guardarCookies(resposta);
            }
            return resposta;
        }
    }

    public record ParteMultipart(String nome, String nomeDoArquivo, String tipo, byte[] conteudo) {}

    // ---- transporte ----------------------------------------------------------------------------------------------

    private void guardarCookies(Resposta resposta) {
        for (String setCookie : resposta.todos("Set-Cookie")) {
            String[] atributos = setCookie.split(";");
            String[] par = atributos[0].split("=", 2);
            String nome = par[0].trim();
            String valor = par.length > 1 ? par[1].trim() : "";
            boolean expirado = valor.isEmpty()
                    || Arrays.stream(atributos)
                            .map(String::trim)
                            .anyMatch(a -> a.equalsIgnoreCase("Max-Age=0")
                                    || a.toLowerCase().startsWith("expires=thu, 01 jan 1970"));
            if (expirado) {
                cookies.remove(nome);
            } else {
                cookies.put(nome, valor);
            }
        }
    }

    private Resposta trocar(String metodo, String caminho, Map<String, String> cabecalhos, byte[] corpo) {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), porta)) {
            socket.setSoTimeout(60_000);
            StringBuilder cabeca = new StringBuilder();
            cabeca.append(metodo).append(' ').append(caminho).append(" HTTP/1.1\r\n");
            cabeca.append("Host: ").append(host).append("\r\n");
            cabeca.append("Connection: close\r\n");
            cabeca.append("Accept: application/json, application/problem+json, */*\r\n");
            cabecalhos.forEach((n, v) -> cabeca.append(n).append(": ").append(v).append("\r\n"));
            if (corpo.length > 0 || !metodo.equals("GET")) {
                cabeca.append("Content-Length: ").append(corpo.length).append("\r\n");
            }
            cabeca.append("\r\n");
            OutputStream saida = socket.getOutputStream();
            saida.write(cabeca.toString().getBytes(StandardCharsets.UTF_8));
            saida.write(corpo);
            saida.flush();
            byte[] bruto = lerTudo(socket.getInputStream());
            return interpretar(bruto);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha no pedido " + metodo + " " + caminho, e);
        }
    }

    private static byte[] lerTudo(InputStream entrada) throws IOException {
        return entrada.readAllBytes();
    }

    private static Resposta interpretar(byte[] bruto) {
        int fim = Resposta.indice(bruto, "\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        if (fim < 0) {
            throw new IllegalStateException(
                    "Resposta HTTP sem cabeçalho completo: " + new String(bruto, StandardCharsets.ISO_8859_1));
        }
        String[] linhas = new String(bruto, 0, fim, StandardCharsets.ISO_8859_1).split("\r\n");
        int status = Integer.parseInt(linhas[0].split(" ")[1]);
        Map<String, List<String>> cabecalhos = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 1; i < linhas.length; i++) {
            int doisPontos = linhas[i].indexOf(':');
            if (doisPontos > 0) {
                cabecalhos
                        .computeIfAbsent(linhas[i].substring(0, doisPontos).trim(), k -> new ArrayList<>())
                        .add(linhas[i].substring(doisPontos + 1).trim());
            }
        }
        byte[] resto = Arrays.copyOfRange(bruto, fim + 4, bruto.length);
        boolean emPedacos = cabecalhos.getOrDefault("Transfer-Encoding", List.of()).stream()
                .anyMatch(v -> v.toLowerCase().contains("chunked"));
        byte[] corpo = emPedacos ? juntarPedacos(resto) : resto;
        List<String> tamanho = cabecalhos.get("Content-Length");
        if (!emPedacos && tamanho != null && !tamanho.isEmpty()) {
            int n = Integer.parseInt(tamanho.get(0));
            if (n < corpo.length) {
                corpo = Arrays.copyOf(corpo, n);
            }
        }
        return new Resposta(status, cabecalhos, corpo);
    }

    private static byte[] juntarPedacos(byte[] dados) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        int pos = 0;
        while (pos < dados.length) {
            int fimLinha = pos;
            while (fimLinha + 1 < dados.length && !(dados[fimLinha] == '\r' && dados[fimLinha + 1] == '\n')) {
                fimLinha++;
            }
            String linha = new String(dados, pos, fimLinha - pos, StandardCharsets.US_ASCII);
            int ponto = linha.indexOf(';');
            int tamanho = Integer.parseInt((ponto >= 0 ? linha.substring(0, ponto) : linha).trim(), 16);
            pos = fimLinha + 2;
            if (tamanho == 0) {
                break;
            }
            saida.write(dados, pos, tamanho);
            pos += tamanho + 2;
        }
        return saida.toByteArray();
    }

    private static void escrever(ByteArrayOutputStream saida, String texto) {
        saida.writeBytes(texto.getBytes(StandardCharsets.UTF_8));
    }
}
