package br.pdq.migracao;

import br.pdq.PdqAplicacao;
import br.pdq.migracao.adaptador.persistencia.RepositorioDaMigracao.LocalComJogos;
import br.pdq.migracao.adaptador.persistencia.RepositorioDaMigracao.Resumo;
import br.pdq.migracao.aplicacao.ServicoDeMigracao;
import br.pdq.migracao.dominio.ArquivoDeRevisao;
import br.pdq.migracao.dominio.BancoNaoVazio;
import br.pdq.migracao.dominio.Conferencia;
import br.pdq.migracao.dominio.ExportacaoDoHistorico;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.Marca;
import br.pdq.migracao.dominio.LeitorDaExportacao;
import br.pdq.migracao.dominio.LinhaDaRevisao;
import br.pdq.migracao.dominio.SeparacaoDeNomes;
import br.pdq.migracao.dominio.ValidacaoDaRevisao;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * C-13: {@code pdq migracao preparar|carregar|conferir} (CT-CLI-02 a CT-CLI-04; UC-15, UC-16). A exportação é aberta só para leitura e o
 * SHA-256 é impresso antes e depois (RN-64, CA-103). Nada é gravado no banco pela preparação; a carga grava tudo ou
 * nada (RN-69) e termina com a conferência (UC-16, {@link #conferir}).
 *
 * <p>Saídas da preparação: 0 revisão gravada; 2 problemas na exportação (E2 a E4); 3 banco não vazio (E1); 4 arquivo
 * não encontrado ou ilegível. Saídas da carga: 0 carga feita; 2 exportação ou revisão inválida (E5); 3 banco não vazio;
 * 4 arquivo ilegível; 5 erro na gravação (E6). Saídas da conferência (CT-CLI-04, UC-16): 0 CONFERE; 1 DIVERGE; 4
 * arquivo não encontrado ou ilegível, sem relatório. Uso errado sai com 2; banco inacessível com 1.
 */
public final class LinhaDeComandoMigracao {

    public static final int SUCESSO = 0;
    public static final int ERRO_INESPERADO = 1;
    public static final int DADO_INVALIDO = 2;
    public static final int BANCO_NAO_VAZIO = 3;
    public static final int ARQUIVO_ILEGIVEL = 4;
    public static final int ERRO_NA_GRAVACAO = 5;
    /** Conferência: a migração diverge da aba (CT-CLI-04). */
    public static final int DIVERGE = 1;

    private static final String USO = "Uso: pdq migracao preparar --exportacao <arquivo.csv> [--saida <pasta>]\n"
            + "     pdq migracao carregar --exportacao <arquivo.csv> --revisao <revisao.csv> [--saida <pasta>]\n"
            + "     pdq migracao conferir --exportacao <arquivo.csv> [--saida <pasta>]";
    private static final String NADA_GRAVADO = "Nada foi gravado.";
    private static final String AVISO_SEM_RELATORIO =
            "Arquivo exportado não encontrado ou ilegível. Relatório não gerado.";
    private static final DateTimeFormatter CARIMBO = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss");

    /** Arquivo lido por inteiro, com o SHA-256 dos bytes. */
    record Arquivo(Path caminho, String texto, String sha256) {}

    /** Arquivo que não pôde ser lido (saída 4). */
    static final class ArquivoIlegivel extends Exception {
        ArquivoIlegivel(String mensagem) {
            super(mensagem);
        }
    }

    private final PrintStream saida;
    private final PrintStream erro;
    private final Supplier<ConfigurableApplicationContext> contexto;

    LinhaDeComandoMigracao(PrintStream saida, PrintStream erro, Supplier<ConfigurableApplicationContext> contexto) {
        this.saida = saida;
        this.erro = erro;
        this.contexto = contexto;
    }

    public static int executar(String[] argumentos) {
        PrintStream saida = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        PrintStream erro = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        return new LinhaDeComandoMigracao(saida, erro, LinhaDeComandoMigracao::iniciarContexto).rodar(argumentos);
    }

    private static ConfigurableApplicationContext iniciarContexto() {
        return new SpringApplicationBuilder(PdqAplicacao.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=WARN")
                .run();
    }

    int rodar(String[] argumentos) {
        if (argumentos.length == 0) {
            erro.println(USO);
            return DADO_INVALIDO;
        }
        String acao = argumentos[0];
        Opcoes opcoes = Opcoes.de(argumentos);
        return switch (acao) {
            case "preparar" -> preparar(opcoes);
            case "carregar" -> carregar(opcoes);
            case "conferir" -> conferir(opcoes);
            default -> {
                erro.println("Ação desconhecida: " + acao);
                erro.println(USO);
                yield DADO_INVALIDO;
            }
        };
    }

    // ------------------------------------------------------------------------------------------
    // preparar (CT-CLI-02)
    // ------------------------------------------------------------------------------------------

    int preparar(Opcoes opcoes) {
        if (opcoes.exportacao() == null) {
            erro.println("Informe a exportação com --exportacao <arquivo.csv>.");
            erro.println(USO);
            return DADO_INVALIDO;
        }
        Arquivo exportacao;
        try {
            exportacao = ler(opcoes.exportacao(), "Arquivo exportado");
        } catch (ArquivoIlegivel e) {
            erro.println(e.getMessage());
            return ARQUIVO_ILEGIVEL;
        }
        saida.println("Exportação: " + exportacao.caminho());
        saida.println("SHA-256 antes da leitura: " + exportacao.sha256());
        try (ConfigurableApplicationContext ctx = contexto.get()) {
            ServicoDeMigracao servico = ctx.getBean(ServicoDeMigracao.class);
            servico.exigirBancoVazio();

            LeitorDaExportacao.Leitura leitura = LeitorDaExportacao.ler(exportacao.texto());
            if (leitura.temProblema()) {
                leitura.problemas().forEach(erro::println);
                imprimirHashDepois(exportacao);
                return DADO_INVALIDO;
            }
            ExportacaoDoHistorico aba = leitura.exportacao();
            imprimirContagensDaAba(aba);

            List<LinhaDaRevisao> revisao = SeparacaoDeNomes.propor(aba);
            long sinalizadas =
                    revisao.stream().filter(l -> !l.sinalizacao().isEmpty()).count();
            Path pasta = pastaDeSaida(opcoes, ctx);
            Path arquivo = pasta.resolve("revisao-historico-" + carimbo(ctx) + ".csv");
            Files.writeString(arquivo, ArquivoDeRevisao.escrever(revisao), StandardCharsets.UTF_8);
            imprimirHashDepois(exportacao);
            saida.println("Arquivo de revisão gerado em " + arquivo + ". " + sinalizadas
                    + " linhas sinalizadas para revisar.");
            return SUCESSO;
        } catch (BancoNaoVazio e) {
            erro.println(e.getMessage());
            return BANCO_NAO_VAZIO;
        } catch (IOException e) {
            erro.println("Não foi possível gravar o arquivo de revisão (" + e.getMessage() + "). " + NADA_GRAVADO);
            return ERRO_INESPERADO;
        } catch (RuntimeException e) {
            return inesperado(e);
        }
    }

    // ------------------------------------------------------------------------------------------
    // carregar (CT-CLI-03)
    // ------------------------------------------------------------------------------------------

    int carregar(Opcoes opcoes) {
        if (opcoes.exportacao() == null || opcoes.revisao() == null) {
            erro.println("Informe a exportação com --exportacao e a revisão com --revisao.");
            erro.println(USO);
            return DADO_INVALIDO;
        }
        Arquivo exportacao;
        Arquivo revisao;
        try {
            exportacao = ler(opcoes.exportacao(), "Arquivo exportado");
            revisao = ler(opcoes.revisao(), "Arquivo de revisão");
        } catch (ArquivoIlegivel e) {
            erro.println(e.getMessage());
            return ARQUIVO_ILEGIVEL;
        }
        saida.println("Exportação: " + exportacao.caminho());
        saida.println("SHA-256 antes da leitura: " + exportacao.sha256());
        try (ConfigurableApplicationContext ctx = contexto.get()) {
            ServicoDeMigracao servico = ctx.getBean(ServicoDeMigracao.class);
            servico.exigirBancoVazio();

            LeitorDaExportacao.Leitura leitura = LeitorDaExportacao.ler(exportacao.texto());
            if (leitura.temProblema()) {
                leitura.problemas().forEach(erro::println);
                imprimirHashDepois(exportacao);
                return DADO_INVALIDO;
            }
            ExportacaoDoHistorico aba = leitura.exportacao();
            ArquivoDeRevisao.Leitura lidas = ArquivoDeRevisao.ler(revisao.texto());
            if (lidas.problema() != null) {
                erro.println(lidas.problema());
                imprimirHashDepois(exportacao);
                return DADO_INVALIDO;
            }
            ValidacaoDaRevisao.Resultado validacao = ValidacaoDaRevisao.validar(aba, lidas.linhas());
            if (!validacao.valida()) {
                validacao.erros().forEach(e -> erro.println(e.mensagem()));
                imprimirHashDepois(exportacao);
                return DADO_INVALIDO;
            }

            Resumo resumo;
            try {
                resumo = servico.carregar(aba, validacao.jogadores());
            } catch (BancoNaoVazio e) {
                throw e;
            } catch (RuntimeException e) {
                erro.println("Não foi possível gravar a carga (" + e.getClass().getSimpleName() + "). " + NADA_GRAVADO);
                imprimirHashDepois(exportacao);
                return ERRO_NA_GRAVACAO;
            }
            boolean intacto = imprimirHashDepois(exportacao);
            imprimirResumo(resumo, intacto);
            saida.println();
            conferir(opcoes.exportacao(), pastaDeSaida(opcoes, ctx), ctx);
            return SUCESSO;
        } catch (BancoNaoVazio e) {
            erro.println(e.getMessage());
            return BANCO_NAO_VAZIO;
        } catch (IOException e) {
            erro.println("Não foi possível gravar na pasta de saída (" + e.getMessage() + ").");
            return ERRO_INESPERADO;
        } catch (RuntimeException e) {
            return inesperado(e);
        }
    }

    private void imprimirResumo(Resumo r, boolean intacto) {
        String periodo = r.primeiro() == null
                ? ""
                : " (" + r.primeiro().format(ExportacaoDoHistorico.DATA) + " a "
                        + r.ultimo().format(ExportacaoDoHistorico.DATA) + ")";
        saida.println("Carga concluída: " + r.jogadores() + " jogadores, " + r.jogos() + " jogos" + periodo + ", "
                + r.presencas() + " presenças, " + r.faltas() + " faltas, "
                + r.locais().size() + " locais, "
                + r.cobrancas() + " cobranças, " + r.pagamentos() + " pagamentos.");
        saida.println("Locais: "
                + r.locais().stream().map(LinhaDeComandoMigracao::localComJogos).collect(Collectors.joining(", "))
                + ".");
        saida.println("Apelidos: " + r.apelidos() + ".");
        saida.println(
                intacto
                        ? "Arquivo exportado sem alteração."
                        : "Atenção: o arquivo exportado mudou durante a carga. Confira a exportação.");
        saida.println("Dias de jogo não são migrados: cadastre em Configurações › Valores e dias de jogo.");
    }

    private static String localComJogos(LocalComJogos local) {
        return local.nome() + " (" + local.jogos() + (local.jogos() == 1 ? " jogo)" : " jogos)");
    }

    // ------------------------------------------------------------------------------------------
    // conferência (CT-CLI-04, UC-16)
    // ------------------------------------------------------------------------------------------

    /**
     * {@code pdq migracao conferir --exportacao <arquivo.csv> [--saida <pasta>]} (UC-16). O arquivo é conferido antes
     * de abrir o banco: inexistente ou ilegível sai com 4 e não gera relatório (E1). Só lê (RN-72).
     */
    int conferir(Opcoes opcoes) {
        if (opcoes.exportacao() == null) {
            erro.println("Informe a exportação com --exportacao <arquivo.csv>.");
            erro.println(USO);
            return DADO_INVALIDO;
        }
        try {
            ler(opcoes.exportacao(), "Arquivo exportado");
        } catch (ArquivoIlegivel e) {
            erro.println(AVISO_SEM_RELATORIO);
            return ARQUIVO_ILEGIVEL;
        }
        try (ConfigurableApplicationContext ctx = contexto.get()) {
            return conferir(opcoes.exportacao(), pastaDeSaida(opcoes, ctx), ctx);
        } catch (IOException e) {
            erro.println("Não foi possível gravar o relatório na pasta de saída (" + e.getMessage() + ").");
            return ERRO_INESPERADO;
        } catch (RuntimeException e) {
            erro.println(
                    "Não foi possível concluir a conferência (" + e.getClass().getSimpleName() + ").");
            return ERRO_INESPERADO;
        }
    }

    /**
     * Confere a migração com a exportação e grava {@code conferencia-historico-<aaaammdd-hhmmss>.txt} na pasta. Saída
     * 0 CONFERE, 1 DIVERGE, 4 arquivo não encontrado ou ilegível (sem relatório). Só lê (RN-72). A carga chama este
     * método ao terminar; o subcomando {@code pdq migracao conferir} também.
     */
    int conferir(String caminhoDaExportacao, Path pasta, ConfigurableApplicationContext ctx) throws IOException {
        Arquivo exportacao;
        try {
            exportacao = ler(caminhoDaExportacao, "Arquivo exportado");
        } catch (ArquivoIlegivel e) {
            erro.println(AVISO_SEM_RELATORIO);
            return ARQUIVO_ILEGIVEL;
        }
        LeitorDaExportacao.Leitura leitura = LeitorDaExportacao.ler(exportacao.texto());
        if (leitura.temProblema()) {
            leitura.problemas().forEach(p -> erro.println(p.replace(" Nada foi gravado.", "")));
            erro.println(AVISO_SEM_RELATORIO);
            return ARQUIVO_ILEGIVEL;
        }
        Conferencia.Resultado resultado = ctx.getBean(ServicoDeMigracao.class).conferir(leitura.exportacao());
        String relatorio = Conferencia.relatorio(exportacao.caminho().toString(), exportacao.sha256(), resultado);
        Path arquivo = pasta.resolve("conferencia-historico-" + carimbo(ctx) + ".txt");
        Files.writeString(arquivo, relatorio, StandardCharsets.UTF_8);
        saida.print(relatorio);
        saida.println();
        saida.println("Relatório gravado em " + arquivo);
        return resultado.confere() ? SUCESSO : DIVERGE;
    }

    // ------------------------------------------------------------------------------------------
    // apoio
    // ------------------------------------------------------------------------------------------

    private void imprimirContagensDaAba(ExportacaoDoHistorico aba) {
        saida.println("Lidos da aba: " + aba.jogadores().size() + " jogadores, " + aba.colunasComMarca()
                + " colunas de data com marca, " + aba.contar(Marca.PRESENTE) + " X, " + aba.contar(Marca.FALTA)
                + " F.");
    }

    /** Lê de novo a exportação, imprime o SHA-256 e diz se é o mesmo de antes. */
    private boolean imprimirHashDepois(Arquivo exportacao) {
        String depois;
        try {
            depois = sha256(lerBytes(exportacao.caminho()));
        } catch (IOException e) {
            depois = "(não foi possível ler de novo)";
        }
        saida.println("SHA-256 depois da leitura: " + depois);
        return depois.equals(exportacao.sha256());
    }

    /** Abre o arquivo só para leitura (RN-64). */
    static Arquivo ler(String caminho, String rotulo) throws ArquivoIlegivel {
        Path arquivo = Path.of(caminho).toAbsolutePath();
        byte[] bytes;
        try {
            if (!Files.isRegularFile(arquivo)) {
                throw new ArquivoIlegivel(rotulo + " não encontrado: " + arquivo + ". " + NADA_GRAVADO);
            }
            bytes = lerBytes(arquivo);
        } catch (IOException e) {
            throw new ArquivoIlegivel(rotulo + " ilegível: " + arquivo + ". " + NADA_GRAVADO);
        }
        String texto;
        try {
            texto = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new ArquivoIlegivel(rotulo + " ilegível: " + arquivo + " não está em UTF-8. " + NADA_GRAVADO);
        }
        return new Arquivo(arquivo, texto, sha256(bytes));
    }

    private static byte[] lerBytes(Path arquivo) throws IOException {
        try (InputStream entrada = Files.newInputStream(arquivo, StandardOpenOption.READ)) {
            return entrada.readAllBytes();
        }
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path pastaDeSaida(Opcoes opcoes, ConfigurableApplicationContext ctx) throws IOException {
        Path pasta = opcoes.saida() != null
                ? Path.of(opcoes.saida())
                : Path.of(ctx.getEnvironment().getRequiredProperty("pdq.dados"), "migracao");
        return Files.createDirectories(pasta.toAbsolutePath());
    }

    private static String carimbo(ConfigurableApplicationContext ctx) {
        return LocalDateTime.now(ctx.getBean(Clock.class)).format(CARIMBO);
    }

    private int inesperado(RuntimeException e) {
        erro.println("Não foi possível concluir (" + e.getClass().getSimpleName() + "). " + NADA_GRAVADO);
        return ERRO_INESPERADO;
    }

    /** Opções {@code --exportacao}, {@code --revisao} e {@code --saida}, com espaço ou {@code =}. */
    record Opcoes(String exportacao, String revisao, String saida) {

        static Opcoes de(String[] argumentos) {
            return new Opcoes(
                    valor(argumentos, "--exportacao"), valor(argumentos, "--revisao"), valor(argumentos, "--saida"));
        }

        private static String valor(String[] argumentos, String nome) {
            for (int i = 1; i < argumentos.length; i++) {
                if (argumentos[i].equals(nome) && i + 1 < argumentos.length) {
                    return argumentos[i + 1];
                }
                if (argumentos[i].startsWith(nome + "=")) {
                    return argumentos[i].substring(nome.length() + 1);
                }
            }
            return null;
        }
    }
}
