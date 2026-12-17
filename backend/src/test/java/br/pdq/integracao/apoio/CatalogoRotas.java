package br.pdq.integracao.apoio;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Leitura de {@code contratos/catalogo-rotas.json}, fonte única de CT-I001 a CT-I004 (08, Catálogo). */
public final class CatalogoRotas {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public record Tela(String tela, String rota, String exemplo) {}

    public record Parte(String nome, String tipoMime, JsonNode exemplo, String arquivo) {}

    public record Corpo(String tipo, JsonNode exemplo, List<Parte> partes) {

        public boolean multipart() {
            return "multipart".equals(tipo);
        }
    }

    public record Operacao(
            String contrato,
            String metodo,
            String rota,
            String exemplo,
            Integer respostaSemSessao,
            List<Corpo> corpos) {

        public boolean mudaEstado() {
            return !metodo.equals("GET");
        }

        /** Chave de comparação com as rotas registradas: método e padrão, sem o nome das variáveis. */
        public String chave() {
            return CatalogoRotas.chave(metodo, rota);
        }

        @Override
        public String toString() {
            return contrato + " " + metodo + " " + exemplo;
        }
    }

    private final List<Tela> telas;
    private final List<Operacao> operacoes;

    private CatalogoRotas(List<Tela> telas, List<Operacao> operacoes) {
        this.telas = telas;
        this.operacoes = operacoes;
    }

    public static CatalogoRotas ler() {
        try {
            String texto =
                    Files.readString(Repositorio.arquivo("contratos/catalogo-rotas.json"), StandardCharsets.UTF_8);
            JsonNode raiz = JSON.readTree(texto);
            List<Tela> telas = new ArrayList<>();
            for (JsonNode t : raiz.path("telas")) {
                telas.add(new Tela(
                        t.path("tela").asString(),
                        t.path("rota").asString(),
                        t.path("exemplo").asString()));
            }
            List<Operacao> operacoes = new ArrayList<>();
            for (JsonNode o : raiz.path("operacoes")) {
                List<Corpo> corpos = new ArrayList<>();
                for (JsonNode c : o.path("corpos")) {
                    List<Parte> partes = new ArrayList<>();
                    for (JsonNode p : c.path("partes")) {
                        partes.add(new Parte(
                                p.path("nome").asString(),
                                p.path("tipoMime").asString(),
                                p.get("exemplo"),
                                p.hasNonNull("arquivo") ? p.get("arquivo").asString() : null));
                    }
                    corpos.add(new Corpo(c.path("tipo").asString(), c.get("exemplo"), partes));
                }
                JsonNode semSessao = o.get("respostaSemSessao");
                operacoes.add(new Operacao(
                        o.path("contrato").asString(),
                        o.path("metodo").asString(),
                        o.path("rota").asString(),
                        o.path("exemplo").asString(),
                        semSessao == null || semSessao.isNull() ? null : semSessao.asInt(),
                        corpos));
            }
            return new CatalogoRotas(List.copyOf(telas), List.copyOf(operacoes));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<Tela> telas() {
        return telas;
    }

    public List<Operacao> operacoes() {
        return operacoes;
    }

    public List<Operacao> get() {
        return operacoes.stream().filter(o -> o.metodo().equals("GET")).toList();
    }

    public List<Operacao> queMudamEstado() {
        return operacoes.stream().filter(Operacao::mudaEstado).toList();
    }

    public static String chave(String metodo, String padrao) {
        return metodo + " " + padrao.replaceAll("\\{[^}]*}", "{}");
    }

    /**
     * Um pedido por corpo de exemplo da operação (JSON ou multipart). Sem corpo de exemplo, um pedido sem corpo. O
     * pedido sai sem cabeçalho CSRF; quem chama acrescenta conforme o cenário.
     */
    public static List<ClienteApi.Pedido> pedidos(ClienteApi cliente, Operacao operacao) {
        List<ClienteApi.Pedido> pedidos = new ArrayList<>();
        if (operacao.corpos().isEmpty()) {
            pedidos.add(cliente.pedido(operacao.metodo(), operacao.exemplo()));
            return pedidos;
        }
        for (Corpo corpo : operacao.corpos()) {
            ClienteApi.Pedido pedido = cliente.pedido(operacao.metodo(), operacao.exemplo());
            if (corpo.multipart()) {
                List<ClienteApi.ParteMultipart> partes = new ArrayList<>();
                for (Parte parte : corpo.partes()) {
                    if (parte.arquivo() != null) {
                        String nomeArquivo =
                                parte.arquivo().substring(parte.arquivo().lastIndexOf('/') + 1);
                        partes.add(new ClienteApi.ParteMultipart(
                                parte.nome(), nomeArquivo, parte.tipoMime(), recurso(parte.arquivo())));
                    } else {
                        String texto = parte.exemplo() == null
                                ? ""
                                : parte.exemplo().isString()
                                        ? parte.exemplo().asString()
                                        : parte.exemplo().toString();
                        partes.add(new ClienteApi.ParteMultipart(
                                parte.nome(), null, parte.tipoMime(), texto.getBytes(StandardCharsets.UTF_8)));
                    }
                }
                pedido.multipart(partes);
            } else {
                pedido.json(corpo.exemplo() == null ? "{}" : corpo.exemplo().toString());
            }
            pedidos.add(pedido);
        }
        return pedidos;
    }

    /** Arquivo de exemplo do catálogo, lido de {@code backend/src/test/resources}. */
    public static byte[] recurso(String caminho) {
        try (InputStream entrada = CatalogoRotas.class.getClassLoader().getResourceAsStream(caminho)) {
            if (entrada == null) {
                throw new IllegalStateException("Arquivo de exemplo do catálogo não encontrado: " + caminho);
            }
            return entrada.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
