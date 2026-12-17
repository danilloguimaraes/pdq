package br.pdq.extratos.aplicacao;

import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Arquivo;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Leitura;
import br.pdq.extratos.dominio.CreditoDoArquivo;
import br.pdq.llm.ExtratoLido;
import br.pdq.llm.FalhaDoLlm;
import br.pdq.llm.ServicoLlm;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Leitura assíncrona e guardada do extrato (ADR-05, RNF-07, RNF-12). A leitura roda numa thread virtual, grava
 * {@code lendo} e depois {@code concluida} com o resultado, ou {@code falhou} com o código. Leitura concluída do mesmo
 * conteúdo e da mesma versão de prompt é reaproveitada, sem chamar o serviço. A guarda é técnica: não cria entrada,
 * pagamento nem apelido (INV-39). Na subida, leitura {@code lendo} mais antiga que o limite vira {@code falhou}.
 */
@Service
public class LeituraDeExtratos implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(LeituraDeExtratos.class);

    public static final String VERSAO = ServicoLlm.VERSAO_EXTRATO;

    static final String LENDO = "lendo";
    static final String CONCLUIDA = "concluida";
    static final String FALHOU = "falhou";
    static final String INDISPONIVEL = "llm_indisponivel";

    /** Resultado guardado em {@code leitura_extrato.resultado}: período e créditos, já em centavos. */
    public record LeituraGuardada(Periodo periodo, List<Credito> creditos) {

        public record Periodo(LocalDate de, LocalDate ate) {}

        public record Credito(LocalDate data, String pagador, long valorCentavos, String descricao) {}

        /** Créditos numerados com identidade e ocorrência (RN-48). */
        public List<CreditoDoArquivo> numerados() {
            return CreditoDoArquivo.numerar(creditos.stream()
                    .map(c -> new CreditoDoArquivo.Lido(c.data(), c.pagador(), c.valorCentavos(), c.descricao()))
                    .toList());
        }
    }

    /** Estado da leitura de um arquivo (ADR-05). */
    public sealed interface Estado permits Lendo, Falhou, Concluida {}

    public record Lendo(OffsetDateTime iniciadaEm) implements Estado {}

    public record Falhou(String erro) implements Estado {}

    public record Concluida(LeituraGuardada leitura) implements Estado {}

    private final RepositorioDeExtratos repositorio;
    private final ServicoLlm llm;
    private final JsonMapper json;
    private final Clock relogio;
    private final Duration limite;

    public LeituraDeExtratos(
            RepositorioDeExtratos repositorio,
            ServicoLlm llm,
            JsonMapper json,
            Clock relogio,
            @Value("${pdq.llm.limite-extrato}") Duration limite) {
        this.repositorio = repositorio;
        this.llm = llm;
        this.json = json;
        this.relogio = relogio;
        this.limite = limite;
    }

    /** Leitura {@code lendo} deixada por uma parada do servidor vira {@code falhou} (ADR-05). */
    @Override
    public void run(ApplicationArguments argumentos) {
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        int interrompidas = repositorio.falharInterrompidas(agora.minus(limite), INDISPONIVEL, agora);
        if (interrompidas > 0) {
            LOG.warn("{} leitura(s) de extrato interrompida(s) marcada(s) como falha.", interrompidas);
        }
    }

    /** Estado da leitura do arquivo: lendo; concluída na versão atual; ou falhou (inclui nenhuma tentativa). */
    public Estado estado(String sha256) {
        List<Leitura> leituras = repositorio.leituras(sha256);
        Optional<Leitura> lendo =
                leituras.stream().filter(l -> LENDO.equals(l.situacao())).findFirst();
        if (lendo.isPresent()) {
            return new Lendo(lendo.get().iniciadaEm());
        }
        Optional<Leitura> concluida = leituras.stream()
                .filter(l -> CONCLUIDA.equals(l.situacao()) && VERSAO.equals(l.versao()))
                .findFirst();
        if (concluida.isPresent()) {
            return new Concluida(json.readValue(concluida.get().resultado(), LeituraGuardada.class));
        }
        String erro =
                leituras.isEmpty() ? null : leituras.get(leituras.size() - 1).erroCodigo();
        return new Falhou(erro == null ? INDISPONIVEL : erro);
    }

    /**
     * Começa uma leitura se o arquivo não tem leitura concluída na versão atual nem leitura em andamento. Chamar na
     * transação que travou o arquivo; disparar com {@link #disparar} depois do commit.
     *
     * @return id da leitura nova
     */
    public Optional<Long> prepararSePreciso(String sha256) {
        Estado atual = estado(sha256);
        if (atual instanceof Lendo || atual instanceof Concluida) {
            return Optional.empty();
        }
        return Optional.of(repositorio.iniciarLeitura(sha256, VERSAO, OffsetDateTime.now(relogio)));
    }

    /** Começa uma leitura nova, sem conferir o estado (o chamador já conferiu com o arquivo travado). */
    public long preparar(String sha256) {
        return repositorio.iniciarLeitura(sha256, VERSAO, OffsetDateTime.now(relogio));
    }

    /** Dispara a leitura numa thread virtual. A leitura continua mesmo se o organizador sair de T-17. */
    public void disparar(long leituraId, String sha256) {
        Thread.ofVirtual().name("leitura-extrato-" + leituraId).start(() -> executar(leituraId, sha256));
    }

    private void executar(long leituraId, String sha256) {
        long inicio = System.nanoTime();
        try {
            Arquivo arquivo = repositorio
                    .arquivo(sha256)
                    .orElseThrow(() -> new IllegalStateException("Arquivo do extrato ausente."));
            ExtratoLido lido = llm.lerExtrato(arquivo.conteudo(), arquivo.tipoMime());
            LeituraGuardada guardada = new LeituraGuardada(
                    lido.periodo() == null
                            ? null
                            : new LeituraGuardada.Periodo(
                                    lido.periodo().de(), lido.periodo().ate()),
                    lido.creditos().stream()
                            .map(c -> new LeituraGuardada.Credito(
                                    c.data(), c.pagador(), c.valorCentavos(), c.descricao()))
                            .toList());
            repositorio.concluirLeitura(
                    leituraId, sha256, json.writeValueAsString(guardada), OffsetDateTime.now(relogio));
            LOG.info(
                    "Leitura {} do extrato concluída em {} ms com {} crédito(s).",
                    leituraId,
                    decorridoMs(inicio),
                    guardada.creditos().size());
        } catch (FalhaDoLlm erro) {
            falhar(leituraId, sha256, erro.codigo(), inicio);
        } catch (RuntimeException erro) {
            LOG.error(
                    "Falha inesperada na leitura {} do extrato: {}.",
                    leituraId,
                    erro.getClass().getSimpleName());
            falhar(leituraId, sha256, INDISPONIVEL, inicio);
        }
    }

    private void falhar(long leituraId, String sha256, String codigo, long inicio) {
        try {
            repositorio.falharLeitura(leituraId, sha256, codigo, OffsetDateTime.now(relogio));
        } catch (RuntimeException erro) {
            LOG.error(
                    "Não foi possível registrar a falha da leitura {}: {}.",
                    leituraId,
                    erro.getClass().getSimpleName());
        }
        LOG.warn("Leitura {} do extrato falhou em {} ms: {}.", leituraId, decorridoMs(inicio), codigo);
    }

    private static long decorridoMs(long inicio) {
        return Duration.ofNanos(System.nanoTime() - inicio).toMillis();
    }
}
