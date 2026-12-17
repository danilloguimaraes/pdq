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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Cliente HTTP/1.1 mínimo sobre socket, para os casos que só o servidor real prova (limite do pedido
 * {@code multipart}, {@code multipart} malformado). Envia {@code Host: 127.0.0.1:8080}, que o filtro de
 * {@code Host} aceita (RNF-03), mesmo com o servidor de teste numa porta aleatória. Lê a resposta em paralelo com o
 * envio, porque o servidor pode responder e fechar a conexão antes de receber o corpo inteiro.
 */
public final class ClienteHttpBruto {

    public static final String HOST = "127.0.0.1:8080";

    private final int porta;

    public ClienteHttpBruto(int porta) {
        this.porta = porta;
    }

    public record Resposta(int status, Map<String, List<String>> cabecalhos, byte[] corpo) {

        public String corpoTexto() {
            return new String(corpo, StandardCharsets.UTF_8);
        }

        public List<String> cabecalho(String nome) {
            return cabecalhos.getOrDefault(nome.toLowerCase(Locale.ROOT), List.of());
        }
    }

    public Resposta enviar(String metodo, String caminho, Map<String, String> cabecalhos, byte[] corpo) {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), porta)) {
            socket.setSoTimeout(60_000);
            InputStream entrada = socket.getInputStream();
            CompletableFuture<byte[]> leitura = CompletableFuture.supplyAsync(() -> lerAteFechar(entrada));
            StringBuilder inicio = new StringBuilder();
            inicio.append(metodo).append(' ').append(caminho).append(" HTTP/1.1\r\n");
            inicio.append("Host: ").append(HOST).append("\r\n");
            inicio.append("Connection: close\r\n");
            cabecalhos.forEach((nome, valor) ->
                    inicio.append(nome).append(": ").append(valor).append("\r\n"));
            if (corpo != null) {
                inicio.append("Content-Length: ").append(corpo.length).append("\r\n");
            }
            inicio.append("\r\n");
            try {
                OutputStream saida = socket.getOutputStream();
                saida.write(inicio.toString().getBytes(StandardCharsets.UTF_8));
                if (corpo != null) {
                    for (int i = 0; i < corpo.length; i += 64 * 1024) {
                        saida.write(corpo, i, Math.min(64 * 1024, corpo.length - i));
                    }
                }
                saida.flush();
            } catch (IOException fechadaPeloServidor) {
                // O servidor pode recusar o pedido e fechar a conexão antes do fim do corpo; a resposta já veio.
            }
            byte[] bruto = leitura.get(90, TimeUnit.SECONDS);
            return interpretar(bruto);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (Exception e) {
            throw new IllegalStateException("Falha no pedido " + metodo + " " + caminho, e);
        }
    }

    private static byte[] lerAteFechar(InputStream entrada) {
        ByteArrayOutputStream lido = new ByteArrayOutputStream();
        byte[] bloco = new byte[16 * 1024];
        try {
            int n;
            while ((n = entrada.read(bloco)) != -1) {
                lido.write(bloco, 0, n);
            }
        } catch (IOException conexaoEncerrada) {
            // Conexão encerrada pelo servidor depois da resposta: fica o que já foi lido.
        }
        return lido.toByteArray();
    }

    private static Resposta interpretar(byte[] bruto) {
        int fimCabecalho = indice(bruto, "\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        if (fimCabecalho < 0) {
            throw new IllegalStateException("Resposta sem cabeçalho completo: " + bruto.length + " bytes");
        }
        String[] linhas = new String(bruto, 0, fimCabecalho, StandardCharsets.ISO_8859_1).split("\r\n");
        int status = Integer.parseInt(linhas[0].split(" ")[1]);
        Map<String, List<String>> cabecalhos = new LinkedHashMap<>();
        for (int i = 1; i < linhas.length; i++) {
            int dois = linhas[i].indexOf(':');
            if (dois > 0) {
                cabecalhos
                        .computeIfAbsent(
                                linhas[i].substring(0, dois).trim().toLowerCase(Locale.ROOT), k -> new ArrayList<>())
                        .add(linhas[i].substring(dois + 1).trim());
            }
        }
        byte[] corpo = java.util.Arrays.copyOfRange(bruto, fimCabecalho + 4, bruto.length);
        if (cabecalhos.getOrDefault("transfer-encoding", List.of()).stream().anyMatch(v -> v.contains("chunked"))) {
            corpo = desfazerPedacos(corpo);
        }
        return new Resposta(status, cabecalhos, corpo);
    }

    private static byte[] desfazerPedacos(byte[] corpo) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        int pos = 0;
        while (pos < corpo.length) {
            int fimLinha = indice(java.util.Arrays.copyOfRange(corpo, pos, corpo.length), new byte[] {'\r', '\n'});
            if (fimLinha < 0) {
                break;
            }
            String tamanhoHex = new String(corpo, pos, fimLinha, StandardCharsets.US_ASCII).split(";")[0].trim();
            int tamanho = Integer.parseInt(tamanhoHex, 16);
            pos += fimLinha + 2;
            if (tamanho == 0) {
                break;
            }
            saida.write(corpo, pos, Math.min(tamanho, corpo.length - pos));
            pos += tamanho + 2;
        }
        return saida.toByteArray();
    }

    private static int indice(byte[] dados, byte[] procurado) {
        for (int i = 0; i + procurado.length <= dados.length; i++) {
            boolean igual = true;
            for (int j = 0; j < procurado.length && igual; j++) {
                igual = dados[i + j] == procurado[j];
            }
            if (igual) {
                return i;
            }
        }
        return -1;
    }
}
