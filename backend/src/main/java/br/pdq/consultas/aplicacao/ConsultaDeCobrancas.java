package br.pdq.consultas.aplicacao;

import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.consultas.adaptador.persistencia.LeituraDeCobrancas;
import br.pdq.consultas.adaptador.persistencia.LeituraDeCobrancas.Linha;
import br.pdq.consultas.adaptador.persistencia.LeituraDeCobrancas.LinhaDePagamento;
import br.pdq.consultas.adaptador.persistencia.LeituraDeCobrancas.Resumo;
import br.pdq.consultas.aplicacao.VistasDeCobranca.Beneficio;
import br.pdq.consultas.aplicacao.VistasDeCobranca.CobrancaDoJogador;
import br.pdq.consultas.aplicacao.VistasDeCobranca.CobrancaEmAberto;
import br.pdq.consultas.aplicacao.VistasDeCobranca.CobrancasEmAberto;
import br.pdq.consultas.aplicacao.VistasDeCobranca.Dispensa;
import br.pdq.consultas.aplicacao.VistasDeCobranca.EntradaDoPagamento;
import br.pdq.consultas.aplicacao.VistasDeCobranca.GrupoDoJogador;
import br.pdq.consultas.aplicacao.VistasDeCobranca.JogadorDaCobranca;
import br.pdq.consultas.aplicacao.VistasDeCobranca.JogoDaReferencia;
import br.pdq.consultas.aplicacao.VistasDeCobranca.LocalDaReferencia;
import br.pdq.consultas.aplicacao.VistasDeCobranca.Pagamento;
import br.pdq.consultas.aplicacao.VistasDeCobranca.Partidas;
import br.pdq.consultas.aplicacao.VistasDeCobranca.Referencia;
import br.pdq.consultas.aplicacao.VistasDeCobranca.ReferenciaDeJogo;
import br.pdq.consultas.aplicacao.VistasDeCobranca.ReferenciaDeMes;
import br.pdq.consultas.aplicacao.VistasDeCobranca.ResumoDeCobrancas;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas de cobranças (C-10, UC-11): em aberto (CT-API-25), resumo do início (CT-API-26) e cobranças do jogador
 * (CT-API-27). Pago, saldo, vencida e totais são calculados na consulta (RN-57, RN-62); o N de partidas da mensalidade
 * vem do calendário de jogos (C-17) a cada consulta e nunca é gravado (RN-81, INV-50).
 */
@Service
public class ConsultaDeCobrancas {

    private static final String MENSALIDADE = "mensalidade";
    private static final Set<String> TIPOS = Set.of(MENSALIDADE, "avulso");
    private static final Set<String> SITUACOES = Set.of("aberta", "paga", "dispensada");

    private final LeituraDeCobrancas leitura;
    private final ConsultaDeCalendario calendario;
    private final Clock relogio;

    public ConsultaDeCobrancas(LeituraDeCobrancas leitura, ConsultaDeCalendario calendario, Clock relogio) {
        this.leitura = leitura;
        this.calendario = calendario;
        this.relogio = relogio;
    }

    /** CT-API-25. Tipo fora da lista ou jogador não numérico: 400 {@code requisicao_invalida}. */
    @Transactional(readOnly = true)
    public CobrancasEmAberto emAberto(String tipo, String jogadorId) {
        String filtroTipo = opcao(tipo, TIPOS, "tipo");
        Long filtroJogador = numero(jogadorId, "jogadorId");
        LocalDate hoje = LocalDate.now(relogio);
        List<Linha> linhas = leitura.emAberto(filtroTipo, filtroJogador);
        Map<YearMonth, Integer> partidas = partidas(linhas);

        Map<Long, List<Linha>> porJogador = new LinkedHashMap<>();
        for (Linha linha : linhas) {
            porJogador
                    .computeIfAbsent(linha.jogadorId(), id -> new ArrayList<>())
                    .add(linha);
        }
        List<GrupoDoJogador> grupos = new ArrayList<>();
        long totalGeral = 0;
        long vencidas = 0;
        for (List<Linha> doJogador : porJogador.values()) {
            List<CobrancaEmAberto> cobrancas = new ArrayList<>();
            long totalDoJogador = 0;
            for (Linha linha : doJogador) {
                long saldo = saldo(linha);
                boolean vencida = linha.vencimento().isBefore(hoje);
                cobrancas.add(new CobrancaEmAberto(
                        linha.id(),
                        linha.tipo(),
                        referencia(linha),
                        linha.valorCheioCentavos(),
                        beneficio(linha),
                        linha.valorCentavos(),
                        linha.pagoCentavos(),
                        saldo,
                        linha.vencimento(),
                        vencida,
                        partidasDa(linha, partidas)));
                totalDoJogador += saldo;
                if (vencida) {
                    vencidas++;
                }
            }
            Linha primeira = doJogador.getFirst();
            grupos.add(new GrupoDoJogador(
                    new JogadorDaCobranca(primeira.jogadorId(), primeira.jogadorNome()), cobrancas, totalDoJogador));
            totalGeral += totalDoJogador;
        }
        return new CobrancasEmAberto(grupos, totalGeral, vencidas);
    }

    /** CT-API-26: os mesmos totais de CT-API-25 sem filtro, numa consulta só. */
    @Transactional(readOnly = true)
    public ResumoDeCobrancas resumo() {
        Resumo resumo = leitura.resumo(LocalDate.now(relogio));
        return new ResumoDeCobrancas(resumo.totalCentavos(), resumo.quantidade(), resumo.vencidas());
    }

    /** CT-API-27. Situação fora da lista: 400 {@code requisicao_invalida}. Jogador inexistente: 404. */
    @Transactional(readOnly = true)
    public List<CobrancaDoJogador> doJogador(long jogadorId, String situacao) {
        String filtro = opcao(situacao, SITUACOES, "situacao");
        if (!leitura.jogadorExiste(jogadorId)) {
            throw new ErroDeNegocio(404, "nao_encontrado", "Jogador não encontrado.");
        }
        List<Linha> linhas = leitura.doJogador(jogadorId, filtro);
        Map<YearMonth, Integer> partidas = partidas(linhas);
        Map<Long, List<LinhaDePagamento>> pagamentos =
                leitura.pagamentos(linhas.stream().map(Linha::id).toList());
        return linhas.stream()
                .map(linha -> new CobrancaDoJogador(
                        linha.id(),
                        linha.tipo(),
                        referencia(linha),
                        linha.valorCheioCentavos(),
                        beneficio(linha),
                        linha.valorCentavos(),
                        linha.isenta(),
                        linha.pagoCentavos(),
                        saldo(linha),
                        linha.vencimento(),
                        linha.situacao(),
                        partidasDa(linha, partidas),
                        pagamentos.getOrDefault(linha.id(), List.of()).stream()
                                .map(ConsultaDeCobrancas::pagamento)
                                .toList(),
                        dispensa(linha)))
                .toList();
    }

    /** Saldo calculado (RN-62): valor menos o pago, nunca negativo. */
    private static long saldo(Linha linha) {
        return Math.max(0, linha.valorCentavos() - linha.pagoCentavos());
    }

    private Map<YearMonth, Integer> partidas(List<Linha> linhas) {
        return calendario.nDosMeses(linhas.stream()
                .filter(l -> MENSALIDADE.equals(l.tipo()))
                .map(l -> YearMonth.from(l.mesReferencia()))
                .collect(Collectors.toSet()));
    }

    private static Partidas partidasDa(Linha linha, Map<YearMonth, Integer> partidas) {
        if (!MENSALIDADE.equals(linha.tipo())) {
            return null;
        }
        return new Partidas(partidas.getOrDefault(YearMonth.from(linha.mesReferencia()), 0));
    }

    private static Referencia referencia(Linha linha) {
        if (MENSALIDADE.equals(linha.tipo())) {
            return new ReferenciaDeMes(YearMonth.from(linha.mesReferencia()).toString());
        }
        return new ReferenciaDeJogo(new JogoDaReferencia(
                linha.jogoId(), linha.jogoData(), new LocalDaReferencia(linha.localId(), linha.localNome())));
    }

    private static Beneficio beneficio(Linha linha) {
        return linha.beneficioPercentual() == null
                ? null
                : new Beneficio(linha.beneficioPercentual(), linha.beneficioContribuicao());
    }

    private static Dispensa dispensa(Linha linha) {
        return linha.dispensaMotivo() == null
                ? null
                : new Dispensa(linha.dispensaMotivo(), linha.dispensadaEm(), linha.dispensaOrigem());
    }

    private static Pagamento pagamento(LinhaDePagamento p) {
        EntradaDoPagamento entrada = p.entradaId() == null
                ? null
                : new EntradaDoPagamento(p.entradaId(), p.entradaData(), p.entradaPagador());
        return new Pagamento(p.id(), p.data(), p.valorCentavos(), p.forma(), entrada, p.observacao());
    }

    private static String opcao(String texto, Set<String> aceitas, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        if (!aceitas.contains(texto)) {
            throw new RequisicaoInvalida(campo);
        }
        return texto;
    }

    private static Long numero(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(texto.strip());
        } catch (NumberFormatException e) {
            throw new RequisicaoInvalida(campo);
        }
    }
}
