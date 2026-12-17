package br.pdq.extratos.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores;
import br.pdq.casamento.adaptador.persistencia.LeituraDeNomes;
import br.pdq.casamento.dominio.JogadorConhecido;
import br.pdq.comum.ChaveDeNome;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Entrada;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Extrato;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.NovaEntrada;
import br.pdq.extratos.aplicacao.LeituraDeExtratos.Concluida;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ApelidoNovo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Cobranca;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConciliacaoConfirmada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.CorrigidaDoPedido;
import br.pdq.extratos.aplicacao.VistasDeExtrato.EntradaDoPedido;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Jogador;
import br.pdq.extratos.aplicacao.VistasDeExtrato.NaoDistribuido;
import br.pdq.extratos.aplicacao.VistasDeExtrato.PagamentoPrevisto;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ParteDoPedido;
import br.pdq.extratos.aplicacao.VistasDeExtrato.PedidoDeConciliacao;
import br.pdq.extratos.aplicacao.VistasDeExtrato.PreviaDaConciliacao;
import br.pdq.extratos.dominio.CreditoDoArquivo;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDePagamentosDoExtrato;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDePagamentosDoExtrato.CobrancaDaConciliacao;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prévia (CT-API-38) e confirmação (CT-API-39) da conciliação (UC-10 passos 6 a 10, RN-47 a RN-55, INV-33 a INV-35).
 * O dado lido vem sempre da leitura guardada ou da entrada gravada, nunca do cliente (INV-34). A confirmação trava o
 * extrato e as cobranças, revalida tudo e grava entradas, pagamentos, quitações e apelidos numa transação (RN-55).
 */
@Service
public class ServicoDeConciliacao {

    private static final Logger LOG = LoggerFactory.getLogger(ServicoDeConciliacao.class);

    static final String CONCILIAR = "conciliar";
    static final String IGNORAR = "ignorar";
    static final String PENDENTE = "pendente";
    private static final Set<String> DECISOES = Set.of(CONCILIAR, IGNORAR, PENDENTE);
    private static final Map<String, String> SITUACAO_DA_DECISAO =
            Map.of(CONCILIAR, "conciliada", IGNORAR, "ignorada", PENDENTE, "pendente");

    static final String CONCILIACAO_INVALIDA = "conciliacao_invalida";
    static final String CONCILIACAO_ALTERADA = "conciliacao_alterada";

    private final RepositorioDeExtratos repositorio;
    private final RepositorioDePagamentosDoExtrato cobrancas;
    private final RepositorioDeJogadores jogadores;
    private final LeituraDeNomes nomes;
    private final LeituraDeExtratos leitura;
    private final Clock relogio;

    public ServicoDeConciliacao(
            RepositorioDeExtratos repositorio,
            RepositorioDePagamentosDoExtrato cobrancas,
            RepositorioDeJogadores jogadores,
            LeituraDeNomes nomes,
            LeituraDeExtratos leitura,
            Clock relogio) {
        this.repositorio = repositorio;
        this.cobrancas = cobrancas;
        this.jogadores = jogadores;
        this.nomes = nomes;
        this.leitura = leitura;
        this.relogio = relogio;
    }

    /** CT-API-38: calcula o resultado da confirmação sem gravar. */
    @Transactional(readOnly = true)
    public PreviaDaConciliacao previa(long extratoId, PedidoDeConciliacao pedido) {
        Extrato extrato = repositorio.extrato(extratoId).orElseThrow(ServicoDeExtratos::naoEncontrado);
        return planejar(extrato, pedido, false).previa();
    }

    /** CT-API-39: grava tudo ou nada (RN-55, RNF-08). Conflito de identidade vira 409, nunca 500 (P-28). */
    @Transactional
    public ConciliacaoConfirmada confirmar(long extratoId, PedidoDeConciliacao pedido) {
        Extrato extrato = repositorio.travarExtrato(extratoId).orElseThrow(ServicoDeExtratos::naoEncontrado);
        Plano plano = planejar(extrato, pedido, true);
        try {
            ConciliacaoConfirmada confirmada = gravar(extrato, plano);
            LOG.info(
                    "Conciliação do extrato {} gravada: {} entrada(s), {} pagamento(s), {} apelido(s).",
                    extratoId,
                    plano.decisoes().size(),
                    confirmada.pagamentosRegistrados(),
                    confirmada.apelidosCriados());
            return confirmada;
        } catch (DuplicateKeyException erro) {
            LOG.warn("Conciliação do extrato {} recusada: entrada já gravada por outra confirmação.", extratoId);
            throw alterada(List.of());
        }
    }

    // ---------- plano ----------

    /** Uma entrada decidida: nova (crédito da leitura) ou pendente já gravada. */
    private record Decisao(
            String ref,
            CreditoDoArquivo nova,
            Entrada gravada,
            String decisao,
            CorrigidaDoPedido corrigida,
            JogadorConhecido jogador,
            List<ParteValida> partes,
            String motivo) {

        LocalDate data() {
            if (corrigida != null) {
                return corrigida.data();
            }
            return nova != null ? nova.data() : ConferenciaDeExtrato.dataAtual(gravada);
        }

        long valorCentavos() {
            if (corrigida != null) {
                return corrigida.valorCentavos();
            }
            return nova != null ? nova.valorCentavos() : ConferenciaDeExtrato.valorAtual(gravada);
        }

        String pagador() {
            if (corrigida != null) {
                return corrigida.pagador();
            }
            return nova != null ? nova.pagador() : ConferenciaDeExtrato.pagadorAtual(gravada);
        }

        String chave() {
            return nova != null ? nova.chave() : null;
        }

        Long entradaId() {
            return gravada != null ? gravada.id() : null;
        }

        long distribuido() {
            return partes.stream().mapToLong(ParteValida::valorCentavos).sum();
        }
    }

    private record ParteValida(CobrancaDaConciliacao cobranca, long valorCentavos) {}

    private record ApelidoPlanejado(long jogadorId, String nomeDoJogador, String texto) {}

    private record Plano(
            List<Decisao> decisoes,
            Map<Long, CobrancaDaConciliacao> cobrancas,
            Map<Long, Long> pagoDepois,
            List<ApelidoPlanejado> apelidos) {

        long contar(String decisao) {
            return decisoes.stream().filter(d -> d.decisao().equals(decisao)).count();
        }

        PreviaDaConciliacao previa() {
            List<PagamentoPrevisto> pagamentos = new ArrayList<>();
            for (Decisao decisao : decisoes) {
                for (ParteValida parte : decisao.partes()) {
                    CobrancaDaConciliacao cobranca = parte.cobranca();
                    pagamentos.add(new PagamentoPrevisto(
                            decisao.chave(),
                            decisao.entradaId(),
                            Cobrancas.vista(cobranca),
                            parte.valorCentavos(),
                            decisao.data(),
                            saldoDepois(cobranca) == 0 ? "paga" : "aberta"));
                }
            }
            List<Cobranca> pagas = new ArrayList<>();
            List<Cobranca> comSaldo = new ArrayList<>();
            for (CobrancaDaConciliacao cobranca : cobrancas.values()) {
                long saldo = saldoDepois(cobranca);
                if (saldo == 0) {
                    pagas.add(Cobrancas.vista(cobranca, 0));
                } else {
                    comSaldo.add(Cobrancas.vista(cobranca, saldo));
                }
            }
            List<NaoDistribuido> naoDistribuidos = decisoes.stream()
                    .filter(d -> d.decisao().equals(CONCILIAR) && d.valorCentavos() > d.distribuido())
                    .map(d -> new NaoDistribuido(d.chave(), d.entradaId(), d.valorCentavos() - d.distribuido()))
                    .toList();
            return new PreviaDaConciliacao(
                    contar(CONCILIAR),
                    contar(IGNORAR),
                    contar(PENDENTE),
                    pagamentos,
                    pagas,
                    comSaldo,
                    apelidos.stream()
                            .map(a -> new ApelidoNovo(a.texto(), new Jogador(a.jogadorId(), a.nomeDoJogador())))
                            .toList(),
                    naoDistribuidos);
        }

        long saldoDepois(CobrancaDaConciliacao cobranca) {
            return cobranca.valorCentavos() - pagoDepois.get(cobranca.id());
        }
    }

    private Plano planejar(Extrato extrato, PedidoDeConciliacao pedido, boolean travar) {
        if (pedido == null || pedido.entradas() == null) {
            throw new RequisicaoInvalida("entradas");
        }
        if (!(leitura.estado(extrato.sha256()) instanceof Concluida concluida)) {
            throw new ErroDeNegocio(409, "leitura_ausente", "O extrato ainda não tem leitura para conciliar.");
        }
        AnaliseDoArquivo analise = AnaliseDoArquivo.de(concluida.leitura(), repositorio);
        Map<Long, Entrada> doExtrato = repositorio.entradasDoExtrato(extrato.id()).stream()
                .collect(Collectors.toMap(Entrada::id, Function.identity()));
        for (int i = 0; i < pedido.entradas().size(); i++) {
            conferirFormato(pedido.entradas().get(i), i);
        }

        // Entradas: chave nova ou pendente gravada. Já gravada vira 409 antes de qualquer 422 (P-28).
        List<Problema.Item> alteradas = new ArrayList<>();
        List<Problema.Item> invalidas = new ArrayList<>();
        List<Object> origens = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        for (int i = 0; i < pedido.entradas().size(); i++) {
            EntradaDoPedido entrada = pedido.entradas().get(i);
            if (entrada.chave() != null) {
                CreditoDoArquivo credito = analise.credito(entrada.chave()).orElse(null);
                if (credito == null || !vistas.add(entrada.chave())) {
                    invalidas.add(item(entrada.chave(), "chave_desconhecida", null));
                } else if (analise.gravada(credito).isPresent()) {
                    alteradas.add(item(entrada.chave(), "entrada_ja_gravada", null));
                }
                origens.add(credito);
            } else {
                String ref = String.valueOf(entrada.entradaId());
                Entrada gravada = doExtrato.get(entrada.entradaId());
                if (gravada == null || !vistas.add("entrada:" + ref)) {
                    invalidas.add(item(ref, "chave_desconhecida", null));
                } else if (!PENDENTE.equals(gravada.situacao())) {
                    alteradas.add(item(ref, "entrada_ja_gravada", null));
                }
                origens.add(gravada);
            }
        }
        if (!alteradas.isEmpty()) {
            throw alterada(alteradas);
        }

        // Cobranças e jogadores citados.
        Set<Long> idsDeCobranca = new LinkedHashSet<>();
        for (EntradaDoPedido entrada : pedido.entradas()) {
            if (CONCILIAR.equals(entrada.decisao()) && entrada.partes() != null) {
                entrada.partes().stream()
                        .map(ParteDoPedido::cobrancaId)
                        .filter(Objects::nonNull)
                        .forEach(idsDeCobranca::add);
            }
        }
        Map<Long, CobrancaDaConciliacao> porId = new LinkedHashMap<>();
        for (CobrancaDaConciliacao cobranca : cobrancas.cobrancas(idsDeCobranca, travar)) {
            porId.put(cobranca.id(), cobranca);
        }
        Map<Long, JogadorConhecido> conhecidos =
                nomes.jogadores().stream().collect(Collectors.toMap(JogadorConhecido::id, Function.identity()));

        // Regras de cada entrada (RN-51, RN-52, UC-10 E4, E5).
        Map<Long, Long> usado = new HashMap<>();
        List<Decisao> decisoes = new ArrayList<>();
        for (int i = 0; i < pedido.entradas().size(); i++) {
            EntradaDoPedido entrada = pedido.entradas().get(i);
            Object origem = origens.get(i);
            if (origem == null) {
                continue;
            }
            CreditoDoArquivo nova = origem instanceof CreditoDoArquivo c ? c : null;
            Entrada gravada = origem instanceof Entrada e ? e : null;
            String ref = nova != null ? nova.chave() : String.valueOf(gravada.id());
            List<ParteValida> partes = new ArrayList<>();
            JogadorConhecido jogador = null;
            if (CONCILIAR.equals(entrada.decisao())) {
                jogador = entrada.jogadorPagadorId() == null ? null : conhecidos.get(entrada.jogadorPagadorId());
                if (jogador == null) {
                    invalidas.add(item(ref, "sem_jogador_pagador", null));
                }
                List<ParteDoPedido> pedidas = entrada.partes() == null ? List.of() : entrada.partes();
                if (pedidas.isEmpty()) {
                    invalidas.add(item(ref, "sem_partes", null));
                }
                for (ParteDoPedido parte : pedidas) {
                    if (parte == null
                            || parte.cobrancaId() == null
                            || parte.valorCentavos() == null
                            || parte.valorCentavos() <= 0) {
                        invalidas.add(item(ref, "parte_invalida", null));
                        continue;
                    }
                    CobrancaDaConciliacao cobranca = porId.get(parte.cobrancaId());
                    if (cobranca == null || !cobranca.aberta()) {
                        invalidas.add(item(ref, "cobranca_nao_aberta", Map.of("cobrancaId", parte.cobrancaId())));
                        continue;
                    }
                    long restante = cobranca.saldoCentavos() - usado.getOrDefault(cobranca.id(), 0L);
                    if (parte.valorCentavos() > restante) {
                        invalidas.add(item(
                                ref,
                                "parte_acima_do_saldo",
                                Map.of("cobrancaId", cobranca.id(), "saldoCentavos", restante)));
                        continue;
                    }
                    usado.merge(cobranca.id(), parte.valorCentavos(), Long::sum);
                    partes.add(new ParteValida(cobranca, parte.valorCentavos()));
                }
                Decisao provisoria =
                        new Decisao(ref, nova, gravada, entrada.decisao(), entrada.corrigida(), jogador, partes, null);
                long somaPedida = pedidas.stream()
                        .filter(p -> p != null && p.valorCentavos() != null && p.valorCentavos() > 0)
                        .mapToLong(ParteDoPedido::valorCentavos)
                        .sum();
                if (somaPedida > provisoria.valorCentavos()) {
                    invalidas.add(item(
                            ref,
                            "soma_acima_da_entrada",
                            Map.of("somaCentavos", somaPedida, "valorCentavos", provisoria.valorCentavos())));
                }
            }
            String motivo = IGNORAR.equals(entrada.decisao()) ? textoOuNulo(entrada.motivoIgnorada()) : null;
            decisoes.add(new Decisao(
                    ref, nova, gravada, entrada.decisao(), entrada.corrigida(), jogador, List.copyOf(partes), motivo));
        }
        if (!invalidas.isEmpty()) {
            throw new ErroDeNegocio(
                    422,
                    CONCILIACAO_INVALIDA,
                    "Corrija as entradas apontadas antes de confirmar.",
                    List.of(),
                    Map.of("itens", invalidas));
        }

        Map<Long, Long> pagoDepois = new LinkedHashMap<>();
        for (CobrancaDaConciliacao cobranca : porId.values()) {
            pagoDepois.put(cobranca.id(), cobranca.pagoCentavos() + usado.getOrDefault(cobranca.id(), 0L));
        }
        return new Plano(decisoes, porId, pagoDepois, apelidos(decisoes));
    }

    /** RN-53: pagador com chave diferente do nome e dos apelidos do jogador pagador vira apelido de origem extrato. */
    private static List<ApelidoPlanejado> apelidos(List<Decisao> decisoes) {
        Map<String, ApelidoPlanejado> apelidos = new LinkedHashMap<>();
        for (Decisao decisao : decisoes) {
            if (!CONCILIAR.equals(decisao.decisao()) || decisao.jogador() == null) {
                continue;
            }
            String texto = textoOuNulo(decisao.pagador());
            if (texto == null || decisao.jogador().temOTexto(texto)) {
                continue;
            }
            String chave = decisao.jogador().id() + "|" + ChaveDeNome.de(texto);
            apelidos.putIfAbsent(
                    chave,
                    new ApelidoPlanejado(
                            decisao.jogador().id(), decisao.jogador().nome(), texto.strip()));
        }
        return List.copyOf(apelidos.values());
    }

    private static void conferirFormato(EntradaDoPedido entrada, int indice) {
        String prefixo = "entradas[" + indice + "]";
        if (entrada == null) {
            throw new RequisicaoInvalida(prefixo);
        }
        if ((entrada.chave() == null) == (entrada.entradaId() == null)) {
            throw new RequisicaoInvalida(prefixo + ".chave");
        }
        if (entrada.decisao() == null || !DECISOES.contains(entrada.decisao())) {
            throw new RequisicaoInvalida(prefixo + ".decisao");
        }
        CorrigidaDoPedido corrigida = entrada.corrigida();
        if (corrigida != null
                && (corrigida.data() == null || corrigida.valorCentavos() == null || corrigida.valorCentavos() <= 0)) {
            throw new RequisicaoInvalida(prefixo + ".corrigida");
        }
    }

    // ---------- gravação ----------

    private ConciliacaoConfirmada gravar(Extrato extrato, Plano plano) {
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        long pagamentos = 0;
        for (Decisao decisao : plano.decisoes()) {
            String situacao = SITUACAO_DA_DECISAO.get(decisao.decisao());
            CorrigidaDoPedido corrigida = decisao.corrigida();
            Long jogadorId =
                    decisao.jogador() == null ? null : decisao.jogador().id();
            long entradaId;
            if (decisao.nova() != null) {
                CreditoDoArquivo credito = decisao.nova();
                entradaId = repositorio.inserirEntrada(
                        new NovaEntrada(
                                extrato.id(),
                                credito.indice(),
                                credito.data(),
                                credito.pagador(),
                                credito.valorCentavos(),
                                credito.descricao(),
                                corrigida == null ? null : corrigida.data(),
                                corrigida == null ? null : textoOuNulo(corrigida.pagador()),
                                corrigida == null ? null : corrigida.valorCentavos(),
                                credito.identidade(),
                                credito.ocorrencia(),
                                situacao,
                                jogadorId,
                                decisao.motivo()),
                        agora);
            } else {
                Entrada gravada = decisao.gravada();
                entradaId = gravada.id();
                LocalDate data = corrigida == null ? gravada.corrigidaData() : corrigida.data();
                String pagador = corrigida == null ? gravada.corrigidaPagador() : textoOuNulo(corrigida.pagador());
                Long valor = corrigida == null ? gravada.corrigidaValorCentavos() : corrigida.valorCentavos();
                if (repositorio.decidirPendente(entradaId, situacao, data, pagador, valor, jogadorId, decisao.motivo())
                        != 1) {
                    throw alterada(List.of(item(String.valueOf(entradaId), "entrada_ja_gravada", null)));
                }
            }
            for (ParteValida parte : decisao.partes()) {
                cobrancas.inserirPagamento(parte.cobranca().id(), decisao.data(), parte.valorCentavos(), entradaId);
                pagamentos++;
            }
        }
        for (CobrancaDaConciliacao cobranca : plano.cobrancas().values()) {
            if (plano.saldoDepois(cobranca) == 0) {
                cobrancas.marcarPaga(cobranca.id());
            }
        }
        for (ApelidoPlanejado apelido : plano.apelidos()) {
            jogadores.inserirApelido(apelido.jogadorId(), apelido.texto(), ChaveDeNome.de(apelido.texto()), "extrato");
        }
        return new ConciliacaoConfirmada(
                pagamentos,
                plano.contar(CONCILIAR),
                plano.contar(IGNORAR),
                plano.contar(PENDENTE),
                plano.apelidos().size());
    }

    private static ErroDeNegocio alterada(List<Problema.Item> itens) {
        return new ErroDeNegocio(
                409,
                CONCILIACAO_ALTERADA,
                "Entradas deste extrato já foram gravadas por outra confirmação. Abra a conferência de novo.",
                List.of(),
                Map.of("itens", itens));
    }

    private static Problema.Item item(String ref, String codigo, Map<String, Object> dados) {
        return new Problema.Item(ref, codigo, dados);
    }

    private static String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
