package br.pdq.extratos.aplicacao;

import br.pdq.casamento.adaptador.persistencia.LeituraDeNomes;
import br.pdq.casamento.dominio.CasamentoDeNomes;
import br.pdq.casamento.dominio.JogadorConhecido;
import br.pdq.comum.ChaveDeNome;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Entrada;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Extrato;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.PagamentoDaEntrada;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Concluida;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Estado;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Falhou;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Lendo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Conferencia;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConferenciaFalhou;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConferenciaLendo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConferenciaPronta;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Corrigida;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Finalizada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.JaImportada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Jogador;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Lida;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Nova;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Parte;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Pendente;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Sugestao;
import br.pdq.extratos.dominio.CreditoDoArquivo;
import br.pdq.extratos.dominio.PossivelRepeticao;
import br.pdq.extratos.dominio.SugestaoDeCobranca;
import br.pdq.extratos.dominio.SugestaoDeCobranca.CobrancaAberta;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDePagamentosDoExtrato;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDePagamentosDoExtrato.CobrancaDaConciliacao;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CT-API-37 Conferência do extrato (UC-10 passos 3 a 6, ADR-05): lendo, leitura falhou ou pronta. Pronta traz as
 * entradas novas com sugestão de jogador (RN-49) e de cobrança (RN-50), as já importadas (RN-48), as pendentes e as já
 * decididas deste extrato. Não grava nada (RN-55).
 */
@Service
public class ConferenciaDeExtrato {

    private final RepositorioDeExtratos repositorio;
    private final RepositorioDePagamentosDoExtrato cobrancas;
    private final LeituraDeNomes nomes;
    private final LeituraDeExtratos leitura;

    public ConferenciaDeExtrato(
            RepositorioDeExtratos repositorio,
            RepositorioDePagamentosDoExtrato cobrancas,
            LeituraDeNomes nomes,
            LeituraDeExtratos leitura) {
        this.repositorio = repositorio;
        this.cobrancas = cobrancas;
        this.nomes = nomes;
        this.leitura = leitura;
    }

    @Transactional(readOnly = true)
    public Conferencia conferencia(long extratoId, String somentePendentes) {
        boolean soPendentes = ServicoDeExtratos.booleano(somentePendentes, "somentePendentes");
        Extrato extrato = repositorio.extrato(extratoId).orElseThrow(ServicoDeExtratos::naoEncontrado);
        Estado estado = leitura.estado(extrato.sha256());
        if (estado instanceof Lendo lendo) {
            return new ConferenciaLendo(ServicoDeExtratos.SITUACAO_LENDO, lendo.iniciadaEm());
        }
        if (estado instanceof Falhou falhou) {
            return new ConferenciaFalhou(ServicoDeExtratos.SITUACAO_FALHOU, falhou.erro());
        }
        LeituraDeExtratos.LeituraGuardada guardada = ((Concluida) estado).leitura();
        AnaliseDoArquivo analise = AnaliseDoArquivo.de(guardada, repositorio);
        Sugestoes sugestoes = new Sugestoes(nomes.jogadores(), cobrancas.abertas());

        List<Nova> novas = new ArrayList<>();
        List<JaImportada> jaImportadas = new ArrayList<>();
        if (!soPendentes) {
            List<CreditoDoArquivo> novosCreditos = analise.novas();
            List<PossivelRepeticao.EntradaGravada> nasDatas =
                    repositorio
                            .entradasNasDatas(novosCreditos.stream()
                                    .map(CreditoDoArquivo::data)
                                    .distinct()
                                    .toList())
                            .stream()
                            .map(e -> new PossivelRepeticao.EntradaGravada(
                                    e.lidaData(), e.lidaValorCentavos(), e.lidaPagador()))
                            .toList();
            for (CreditoDoArquivo credito : analise.creditos()) {
                Optional<Entrada> gravada = analise.gravada(credito);
                if (gravada.isEmpty()) {
                    novas.add(new Nova(
                            credito.chave(),
                            lida(credito),
                            PossivelRepeticao.ha(credito.data(), credito.valorCentavos(), credito.pagador(), nasDatas),
                            sugestoes.para(credito.pagador(), credito.data(), credito.valorCentavos())));
                } else if (gravada.get().extratoId() != extratoId) {
                    jaImportadas.add(
                            new JaImportada(lida(credito), gravada.get().situacao()));
                }
            }
        }

        List<Entrada> doExtrato = repositorio.entradasDoExtrato(extratoId);
        List<Pendente> pendentes = new ArrayList<>();
        List<Entrada> decididas = new ArrayList<>();
        for (Entrada entrada : doExtrato) {
            if ("pendente".equals(entrada.situacao())) {
                pendentes.add(new Pendente(
                        entrada.id(),
                        lida(entrada),
                        corrigida(entrada),
                        sugestoes.para(pagadorAtual(entrada), dataAtual(entrada), valorAtual(entrada))));
            } else {
                decididas.add(entrada);
            }
        }
        List<Finalizada> finalizadas = soPendentes ? List.of() : finalizadas(decididas);
        return new ConferenciaPronta(
                "pronta",
                ServicoDeExtratos.periodo(guardada),
                novas,
                jaImportadas,
                pendentes,
                finalizadas,
                guardada.creditos().isEmpty());
    }

    private List<Finalizada> finalizadas(List<Entrada> decididas) {
        List<PagamentoDaEntrada> pagamentos = repositorio.pagamentosDasEntradas(
                decididas.stream().map(Entrada::id).toList());
        Map<Long, CobrancaDaConciliacao> porId =
                cobrancas
                        .cobrancas(
                                pagamentos.stream()
                                        .map(PagamentoDaEntrada::cobrancaId)
                                        .distinct()
                                        .toList(),
                                false)
                        .stream()
                        .collect(Collectors.toMap(CobrancaDaConciliacao::id, Function.identity()));
        List<Finalizada> finalizadas = new ArrayList<>();
        for (Entrada entrada : decididas) {
            List<Parte> partes = pagamentos.stream()
                    .filter(p -> p.entradaId() == entrada.id())
                    .map(p -> new Parte(Cobrancas.vista(porId.get(p.cobrancaId())), p.valorCentavos()))
                    .toList();
            finalizadas.add(new Finalizada(
                    entrada.id(),
                    lida(entrada),
                    corrigida(entrada),
                    entrada.situacao(),
                    entrada.jogadorPagadorId() == null
                            ? null
                            : new Jogador(entrada.jogadorPagadorId(), entrada.nomeDoJogadorPagador()),
                    entrada.motivoIgnorada(),
                    partes));
        }
        return finalizadas;
    }

    static Lida lida(CreditoDoArquivo credito) {
        return new Lida(credito.data(), credito.pagador(), credito.valorCentavos(), credito.descricao());
    }

    static Lida lida(Entrada entrada) {
        return new Lida(
                entrada.lidaData(), entrada.lidaPagador(), entrada.lidaValorCentavos(), entrada.lidaDescricao());
    }

    static Corrigida corrigida(Entrada entrada) {
        if (entrada.corrigidaData() == null
                && entrada.corrigidaPagador() == null
                && entrada.corrigidaValorCentavos() == null) {
            return null;
        }
        return new Corrigida(dataAtual(entrada), pagadorAtual(entrada), valorAtual(entrada));
    }

    static LocalDate dataAtual(Entrada entrada) {
        return entrada.corrigidaData() != null ? entrada.corrigidaData() : entrada.lidaData();
    }

    static long valorAtual(Entrada entrada) {
        return entrada.corrigidaValorCentavos() != null
                ? entrada.corrigidaValorCentavos()
                : entrada.lidaValorCentavos();
    }

    static String pagadorAtual(Entrada entrada) {
        return entrada.corrigidaData() != null || entrada.corrigidaValorCentavos() != null
                ? entrada.corrigidaPagador()
                : entrada.lidaPagador();
    }

    /** Sugestões de jogador (RN-49) e de cobrança (RN-50) sobre o cadastro e as cobranças abertas de agora. */
    static final class Sugestoes {

        private final CasamentoDeNomes casamento;
        private final List<JogadorConhecido> jogadores;
        private final List<CobrancaDaConciliacao> abertas;
        private final List<CobrancaAberta> paraSugestao;
        private final Map<Long, CobrancaDaConciliacao> porId;

        Sugestoes(List<JogadorConhecido> jogadores, Collection<CobrancaDaConciliacao> abertas) {
            this.casamento = new CasamentoDeNomes(jogadores);
            this.jogadores = List.copyOf(jogadores);
            this.abertas = List.copyOf(abertas);
            this.paraSugestao = this.abertas.stream()
                    .map(c -> new CobrancaAberta(c.id(), c.jogadorId(), c.saldoCentavos(), c.vencimento()))
                    .toList();
            this.porId =
                    this.abertas.stream().collect(Collectors.toMap(CobrancaDaConciliacao::id, Function.identity()));
        }

        Sugestao para(String pagador, LocalDate data, long valorCentavos) {
            String chave = ChaveDeNome.de(pagador);
            List<JogadorConhecido> iguais = chave.isEmpty()
                    ? List.of()
                    : jogadores.stream().filter(j -> j.chaves().contains(chave)).toList();
            Optional<JogadorConhecido> sugerido = casamento.pagador(pagador);
            if (sugerido.isPresent()) {
                JogadorConhecido jogador = sugerido.get();
                List<Parte> partes = SugestaoDeCobranca.doJogador(jogador.id(), data, valorCentavos, paraSugestao)
                        .map(c -> List.of(parte(c, valorCentavos)))
                        .orElse(List.of());
                return new Sugestao(vista(jogador), List.of(vista(jogador)), partes);
            }
            if (iguais.size() > 1) {
                return new Sugestao(null, iguais.stream().map(Sugestoes::vista).toList(), List.of());
            }
            Optional<CobrancaAberta> semJogador = SugestaoDeCobranca.semJogador(data, valorCentavos, paraSugestao);
            if (semJogador.isPresent()) {
                CobrancaDaConciliacao cobranca = porId.get(semJogador.get().id());
                Jogador dono = new Jogador(cobranca.jogadorId(), cobranca.nomeDoJogador());
                return new Sugestao(dono, List.of(dono), List.of(parte(semJogador.get(), valorCentavos)));
            }
            return new Sugestao(null, List.of(), List.of());
        }

        private Parte parte(CobrancaAberta cobranca, long valorCentavos) {
            return new Parte(Cobrancas.vista(porId.get(cobranca.id())), valorCentavos);
        }

        private static Jogador vista(JogadorConhecido jogador) {
            return new Jogador(jogador.id(), jogador.nome());
        }
    }
}
