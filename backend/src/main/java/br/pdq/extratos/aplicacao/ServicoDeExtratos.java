package br.pdq.extratos.aplicacao;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Arquivo;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Entrada;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Extrato;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Concluida;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Estado;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Lendo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Contagens;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ExtratoEnviado;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ExtratoNaLista;
import br.pdq.extratos.aplicacao.VistasDeExtrato.LeituraIniciada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Periodo;
import br.pdq.imagens.TipoDeImagem;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Extratos (C-08, UC-10): envio e guarda do arquivo antes da leitura (RN-45, INV-31), lista com a situação calculada
 * (ADR-05, P-15), arquivo guardado (RNF-15) e "Ler de novo" (UC-10 E2).
 */
@Service
public class ServicoDeExtratos {

    private static final Logger LOG = LoggerFactory.getLogger(ServicoDeExtratos.class);

    /** 10 MB, como o {@code max-file-size} do servidor (07, Segurança: arquivo enviado). */
    public static final long TAMANHO_MAXIMO = 10L * 1024 * 1024;

    static final String PDF = "application/pdf";
    private static final byte[] ASSINATURA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    static final String SITUACAO_LENDO = "lendo";
    static final String SITUACAO_FALHOU = "leitura_falhou";
    static final String SITUACAO_NAO_CONFERIDO = "nao_conferido";
    static final String SITUACAO_COM_PENDENTES = "com_pendentes";
    static final String SITUACAO_CONCILIADO = "conciliado";

    private final RepositorioDeExtratos repositorio;
    private final LeituraDeExtratos leitura;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ServicoDeExtratos(
            RepositorioDeExtratos repositorio,
            LeituraDeExtratos leitura,
            TransactionTemplate transacao,
            Clock relogio) {
        this.repositorio = repositorio;
        this.leitura = leitura;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** CT-API-34: guarda o arquivo e o extrato e dispara a leitura (ou reaproveita a guardada). */
    public ExtratoEnviado enviar(String nomeArquivo, byte[] conteudo) {
        if (conteudo.length == 0) {
            throw new ErroDeNegocio(422, "arquivo_vazio", "O arquivo está vazio.");
        }
        if (conteudo.length > TAMANHO_MAXIMO) {
            throw new ErroDeNegocio(413, "arquivo_grande", "Arquivo acima de 10 MB.");
        }
        String tipo = tipoPelosBytes(conteudo)
                .orElseThrow(() -> new ErroDeNegocio(415, "tipo_nao_aceito", "Tipo de arquivo não aceito."));
        String sha = sha256(conteudo);
        String nome = nomeArquivo == null || nomeArquivo.isBlank() ? "extrato" : nomeArquivo.strip();
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        record Envio(long id, Optional<Long> leituraNova) {}
        Envio envio = transacao.execute(status -> {
            repositorio.guardarArquivo(sha, conteudo, tipo, agora);
            repositorio.travarArquivo(sha);
            long id = repositorio.inserirExtrato(sha, nome, agora);
            return new Envio(id, leitura.prepararSePreciso(sha));
        });
        envio.leituraNova().ifPresent(leituraId -> leitura.disparar(leituraId, sha));
        LOG.info(
                "Extrato {} recebido: {} bytes, {}.",
                envio.id(),
                conteudo.length,
                envio.leituraNova().isPresent() ? "leitura iniciada" : "leitura reaproveitada ou em andamento");
        return new ExtratoEnviado(envio.id(), SITUACAO_LENDO);
    }

    /** CT-API-36: só vale sem leitura concluída na versão atual e sem leitura em andamento (ADR-05). */
    public LeituraIniciada lerDeNovo(long extratoId) {
        long leituraId = transacao.execute(status -> {
            Extrato extrato = extratoOuFalha(extratoId);
            repositorio.travarArquivo(extrato.sha256());
            Estado estado = leitura.estado(extrato.sha256());
            if (estado instanceof Lendo) {
                throw new ErroDeNegocio(409, "leitura_em_andamento", "A leitura deste extrato está em andamento.");
            }
            if (estado instanceof Concluida) {
                throw new ErroDeNegocio(409, "leitura_concluida", "Este extrato já foi lido. Abra a conferência.");
            }
            return leitura.preparar(extrato.sha256());
        });
        Extrato extrato = extratoOuFalha(extratoId);
        leitura.disparar(leituraId, extrato.sha256());
        return new LeituraIniciada(SITUACAO_LENDO);
    }

    /** CT-API-35: os mesmos bytes, com o tipo original. */
    public ArquivoDoExtrato arquivo(long extratoId) {
        Extrato extrato = extratoOuFalha(extratoId);
        Arquivo arquivo = repositorio.arquivo(extrato.sha256()).orElseThrow(ServicoDeExtratos::naoEncontrado);
        return new ArquivoDoExtrato(extrato.nomeArquivo(), arquivo.tipoMime(), arquivo.conteudo());
    }

    public record ArquivoDoExtrato(String nomeArquivo, String tipoMime, byte[] conteudo) {}

    /** CT-API-33: extratos do mais recente ao mais antigo, com a situação calculada nesta ordem (ADR-05). */
    public List<ExtratoNaLista> listar(String comPendentes) {
        boolean soComPendentes = booleano(comPendentes, "comPendentes");
        return transacao.execute(status -> {
            Map<String, Estado> estados = new HashMap<>();
            Map<String, AnaliseDoArquivo> analises = new HashMap<>();
            List<ExtratoNaLista> lista = new ArrayList<>();
            for (Extrato extrato : repositorio.extratos()) {
                Estado estado = estados.computeIfAbsent(extrato.sha256(), leitura::estado);
                List<Entrada> doExtrato = repositorio.entradasDoExtrato(extrato.id());
                long conciliadas = contar(doExtrato, "conciliada");
                long ignoradas = contar(doExtrato, "ignorada");
                long pendentes = contar(doExtrato, "pendente");
                long novas = 0;
                Periodo periodo = null;
                String situacao;
                if (estado instanceof Lendo) {
                    situacao = SITUACAO_LENDO;
                } else if (estado instanceof Concluida concluida) {
                    novas = analises.computeIfAbsent(
                                    extrato.sha256(), sha -> AnaliseDoArquivo.de(concluida.leitura(), repositorio))
                            .novas()
                            .size();
                    periodo = periodo(concluida.leitura());
                    situacao = novas > 0
                            ? SITUACAO_NAO_CONFERIDO
                            : pendentes > 0 ? SITUACAO_COM_PENDENTES : SITUACAO_CONCILIADO;
                } else {
                    situacao = SITUACAO_FALHOU;
                }
                if (soComPendentes && pendentes == 0) {
                    continue;
                }
                lista.add(new ExtratoNaLista(
                        extrato.id(),
                        extrato.nomeArquivo(),
                        extrato.enviadoEm(),
                        periodo,
                        situacao,
                        new Contagens(novas, conciliadas, ignoradas, pendentes)));
            }
            return lista;
        });
    }

    Extrato extratoOuFalha(long extratoId) {
        return repositorio.extrato(extratoId).orElseThrow(ServicoDeExtratos::naoEncontrado);
    }

    static ErroDeNegocio naoEncontrado() {
        return new ErroDeNegocio(404, "nao_encontrado", "Extrato não encontrado.");
    }

    static Periodo periodo(LeituraDeExtratos.LeituraGuardada leitura) {
        return leitura.periodo() == null
                ? null
                : new Periodo(leitura.periodo().de(), leitura.periodo().ate());
    }

    /** Parâmetro booleano estrito: ausente é falso; fora de {@code true} e {@code false} dá 400 (P-28). */
    static boolean booleano(String valor, String nome) {
        if (valor == null || "false".equals(valor)) {
            return false;
        }
        if ("true".equals(valor)) {
            return true;
        }
        throw new RequisicaoInvalida(nome);
    }

    private static long contar(List<Entrada> entradas, String situacao) {
        return entradas.stream().filter(e -> situacao.equals(e.situacao())).count();
    }

    /** Tipo conferido pelos bytes iniciais: PDF, PNG, JPEG ou WEBP (07, Segurança). Nome e tipo informado não contam. */
    static Optional<String> tipoPelosBytes(byte[] conteudo) {
        if (conteudo.length >= ASSINATURA_PDF.length) {
            boolean pdf = true;
            for (int i = 0; i < ASSINATURA_PDF.length; i++) {
                if (conteudo[i] != ASSINATURA_PDF[i]) {
                    pdf = false;
                    break;
                }
            }
            if (pdf) {
                return Optional.of(PDF);
            }
        }
        return TipoDeImagem.pelosBytes(conteudo).map(TipoDeImagem::mime);
    }

    private static String sha256(byte[] conteudo) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível.", erro);
        }
    }
}
