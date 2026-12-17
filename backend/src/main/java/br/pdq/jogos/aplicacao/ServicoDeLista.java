package br.pdq.jogos.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores;
import br.pdq.cadastro.dominio.Contatos;
import br.pdq.casamento.aplicacao.ServicoDeCasamento;
import br.pdq.casamento.aplicacao.ServicoDeCasamento.JogadorDoCasamento;
import br.pdq.casamento.dominio.CasamentoDeNomes;
import br.pdq.casamento.dominio.JogadorConhecido;
import br.pdq.casamento.dominio.NomeClassificado;
import br.pdq.comum.ChaveDeNome;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.consultas.aplicacao.ConsultaDeJogos;
import br.pdq.financeiro.aplicacao.CobrancasDeAvulso;
import br.pdq.financeiro.aplicacao.CobrancasDeAvulso.AvulsoDoJogo;
import br.pdq.financeiro.aplicacao.CobrancasDeAvulso.CobrancaCalculada;
import br.pdq.financeiro.aplicacao.CobrancasDeAvulso.Cobravel;
import br.pdq.jogos.adaptador.persistencia.RepositorioDeJogos;
import br.pdq.jogos.adaptador.persistencia.RepositorioDeListas;
import br.pdq.jogos.aplicacao.VistasDaLista.ApelidoNovo;
import br.pdq.jogos.aplicacao.VistasDaLista.Beneficio;
import br.pdq.jogos.aplicacao.VistasDaLista.CadastroSugerido;
import br.pdq.jogos.aplicacao.VistasDaLista.CobrancaACriar;
import br.pdq.jogos.aplicacao.VistasDaLista.CobrancaADispensar;
import br.pdq.jogos.aplicacao.VistasDaLista.ItemEstruturado;
import br.pdq.jogos.aplicacao.VistasDaLista.JogadorDaPrevia;
import br.pdq.jogos.aplicacao.VistasDaLista.JogadorNovo;
import br.pdq.jogos.aplicacao.VistasDaLista.JogoConferido;
import br.pdq.jogos.aplicacao.VistasDaLista.ListaConfirmada;
import br.pdq.jogos.aplicacao.VistasDaLista.ListaEstruturadaNaTela;
import br.pdq.jogos.aplicacao.VistasDaLista.MudancaDeSituacao;
import br.pdq.jogos.aplicacao.VistasDaLista.PendenciaACriar;
import br.pdq.jogos.aplicacao.VistasDaLista.PreviaDaLista;
import br.pdq.jogos.aplicacao.VistasDaLista.Referencia;
import br.pdq.jogos.aplicacao.VistasDaLista.Totais;
import br.pdq.jogos.dominio.ConferenciaDaLista;
import br.pdq.jogos.dominio.ConferenciaInvalida;
import br.pdq.jogos.dominio.ItemDaConferencia;
import br.pdq.jogos.dominio.Jogo;
import br.pdq.jogos.dominio.SubstituicaoDaLista;
import br.pdq.jogos.dominio.SubstituicaoDaLista.CobrancaDoJogo;
import br.pdq.jogos.dominio.SubstituicaoDaLista.PendenciaNova;
import br.pdq.llm.FalhaDoLlm;
import br.pdq.llm.ListaEstruturada;
import br.pdq.llm.ServicoLlm;
import br.pdq.pendencias.aplicacao.PendenciasDaRecolagem;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lista do jogo (C-05): estruturar (CT-API-18), prévia (CT-API-20) e confirmação (CT-API-21), no modo registro (UC-05)
 * e no modo substituição (UC-06), escolhido pela versão atual do jogo. Nada é gravado antes da confirmação; a
 * confirmação grava tudo numa transação (RN-26, RNF-08): versão da lista, presenças, jogadores e apelidos novos
 * (INV-42), cobranças de avulso com o benefício (INV-52) e a situação conferido. Na substituição, também guarda a versão
 * anterior com a data da troca, dispensa cobranças e abre pendências (RN-28, RN-29, INV-37).
 */
@Service
public class ServicoDeLista {

    private static final Logger LOG = LoggerFactory.getLogger(ServicoDeLista.class);

    public static final String REGISTRO = "registro";
    public static final String SUBSTITUICAO = "substituicao";
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String JOGO_NAO_ACEITA_LISTA = "jogo_nao_aceita_lista";
    private static final String LISTA_ALTERADA = "lista_alterada";
    private static final String AVULSO = "avulso";
    private static final String GOLEIRO = "goleiro";
    private static final String ORIGEM_LISTA = "lista";

    /** Pedido de prévia e de confirmação: {@code {texto, versaoAtualId, itens}} já no formato validado. */
    public record PedidoDeLista(String texto, Long versaoAtualId, List<ItemDaConferencia> itens) {}

    /** Tudo o que a confirmação vai gravar, calculado igual para a prévia e a confirmação. */
    private record Plano(
            Jogo jogo,
            List<ItemDaConferencia> itens,
            Map<Long, JogadorConhecido> existentes,
            List<ItemDaConferencia> novos,
            List<ApelidoPlanejado> apelidos,
            List<CobrancaPlanejada> cobrancas,
            Substituicao substituicao) {}

    /** Parte da substituição (UC-06): mudanças, dispensas e pendências, e a data da troca. */
    private record Substituicao(SubstituicaoDaLista.Resultado resultado, LocalDate dia) {

        String motivoDaDispensa() {
            return "lista substituída em " + DIA.format(dia);
        }

        /** "saiu da lista substituída em dd/mm/aaaa" ou "virou falta na lista substituída em dd/mm/aaaa". */
        String motivoDaPendencia(String saida) {
            String data = DIA.format(dia);
            return SubstituicaoDaLista.SAIU_DA_LISTA.equals(saida)
                    ? saida + " substituída em " + data
                    : saida + " na lista substituída em " + data;
        }
    }

    /** Apelido a criar: do jogador existente ({@code jogadorId}) ou do novo do item ({@code indiceDoNovo}). */
    private record ApelidoPlanejado(String texto, Long jogadorId, Integer indiceDoNovo, String nomeDoJogador) {}

    private record CobrancaPlanejada(ItemDaConferencia item, CobrancaCalculada calculada) {}

    private final RepositorioDeJogos jogos;
    private final RepositorioDeListas listas;
    private final RepositorioDeJogadores jogadores;
    private final ServicoDeCasamento casamento;
    private final CobrancasDeAvulso cobrancas;
    private final PendenciasDaRecolagem pendencias;
    private final ServicoLlm llm;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ServicoDeLista(
            RepositorioDeJogos jogos,
            RepositorioDeListas listas,
            RepositorioDeJogadores jogadores,
            ServicoDeCasamento casamento,
            CobrancasDeAvulso cobrancas,
            PendenciasDaRecolagem pendencias,
            ServicoLlm llm,
            TransactionTemplate transacao,
            Clock relogio) {
        this.jogos = jogos;
        this.listas = listas;
        this.jogadores = jogadores;
        this.casamento = casamento;
        this.cobrancas = cobrancas;
        this.pendencias = pendencias;
        this.llm = llm;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    // ---------- CT-API-18 ----------

    /**
     * Estrutura o texto pelo serviço de LLM e casa cada nome (RN-19 a RN-22, RN-24). Não grava nada. Texto vazio não
     * chama o serviço (E1).
     */
    public ListaEstruturadaNaTela estruturar(long jogoId, String texto) {
        Jogo jogo = jogos.porId(jogoId).orElseThrow(ConsultaDeJogos::naoEncontrado);
        exigirDoSistema(jogo);
        if (texto == null || texto.isBlank()) {
            throw new ErroDeNegocio(422, "texto_vazio", "Cole o texto da lista antes de estruturar.");
        }
        ListaEstruturada estruturada;
        try {
            estruturada = llm.estruturarLista(texto);
        } catch (FalhaDoLlm falha) {
            LOG.warn("Estruturação da lista do jogo {} falhou: {}.", jogoId, falha.codigo());
            throw new ErroDeNegocio(falha.status(), falha.codigo(), falha.getMessage());
        }
        if (estruturada.itens().isEmpty()) {
            throw new ErroDeNegocio(422, "nenhum_nome", "Nenhum nome de jogador encontrado no texto.");
        }
        CasamentoDeNomes casamentoDeNomes = casamento.casamento();
        List<ItemEstruturado> itens = new ArrayList<>();
        int indice = 0;
        for (ListaEstruturada.Item item : estruturada.itens()) {
            itens.add(itemEstruturado(indice++, item, casamentoDeNomes));
        }
        LOG.info("Lista do jogo {} estruturada com {} itens.", jogoId, itens.size());
        return new ListaEstruturadaNaTela(itens);
    }

    private static ItemEstruturado itemEstruturado(int indice, ListaEstruturada.Item item, CasamentoDeNomes casamento) {
        NomeClassificado classificado = casamento.classificar(item.nomeComoEscrito());
        Referencia convidante = item.anotacao() == null
                ? null
                : casamento
                        .convidanteSugerido(item.anotacao())
                        .map(j -> new Referencia(j.id(), j.nome()))
                        .orElse(null);
        String posicao = ListaEstruturada.GOLEIRO_FIXO.equals(item.secao()) ? GOLEIRO : ListaEstruturada.LINHA;
        String situacao =
                ListaEstruturada.RESERVA.equals(item.secao()) ? ItemDaConferencia.RESERVA : ItemDaConferencia.PRESENTE;
        return new ItemEstruturado(
                indice,
                item.secao(),
                item.numero(),
                item.nomeComoEscrito(),
                item.anotacao(),
                classificado.classificacao().codigo(),
                JogadorDoCasamento.de(classificado.jogador()),
                classificado.candidatos().stream().map(JogadorDoCasamento::de).toList(),
                situacao,
                new CadastroSugerido(item.nomeComoEscrito().strip(), AVULSO, posicao, convidante));
    }

    // ---------- CT-API-20 ----------

    /** Prévia do registro (UC-05 passo 9) ou da substituição (UC-06 passo 4, RN-30): não grava nada. */
    public PreviaDaLista previa(long jogoId, PedidoDeLista pedido) {
        return transacao.execute(status -> {
            status.setRollbackOnly();
            Jogo jogo = jogos.porId(jogoId).orElseThrow(ConsultaDeJogos::naoEncontrado);
            Plano plano = planejar(jogo, pedido, false);
            return previaDo(plano);
        });
    }

    private PreviaDaLista previaDo(Plano plano) {
        List<JogadorNovo> novos = plano.novos().stream()
                .map(item -> new JogadorNovo(
                        item.novo().nome().strip(),
                        tipoDoNovo(item),
                        item.novo().posicaoPadrao(),
                        convidante(item.novo().convidanteId(), plano.existentes()),
                        item.nomeComoEscrito()))
                .toList();
        List<JogadorConhecido> todos = List.copyOf(plano.existentes().values());
        List<ApelidoNovo> apelidos = plano.apelidos().stream()
                .map(apelido -> new ApelidoNovo(
                        apelido.texto(),
                        new JogadorDaPrevia(apelido.jogadorId(), apelido.nomeDoJogador(), apelido.jogadorId() == null),
                        outroDono(apelido, todos)))
                .toList();
        List<CobrancaACriar> cobrancasACriar = plano.cobrancas().stream()
                .map(cobranca -> {
                    CobrancaCalculada calculada = cobranca.calculada();
                    Integer percentual = calculada.valor().percentual();
                    return new CobrancaACriar(
                            new JogadorDaPrevia(
                                    calculada.jogador().id(),
                                    calculada.jogador().nome(),
                                    calculada.jogador().id() == null),
                            calculada.valor().valorCheioCentavos(),
                            percentual == null ? null : new Beneficio(percentual, calculada.contribuicao()),
                            calculada.valor().valorCentavos(),
                            calculada.isenta(),
                            calculada.vencimento());
                })
                .toList();
        Substituicao substituicao = plano.substituicao();
        if (substituicao == null) {
            return new PreviaDaLista(
                    REGISTRO,
                    totais(plano.itens()),
                    novos,
                    apelidos,
                    cobrancasACriar,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of());
        }
        SubstituicaoDaLista.Resultado resultado = substituicao.resultado();
        String motivo = substituicao.motivoDaDispensa();
        return new PreviaDaLista(
                SUBSTITUICAO,
                totais(plano.itens()),
                novos,
                apelidos,
                cobrancasACriar,
                resultado.entram().stream()
                        .map(item -> jogadorDoItem(item, plano.existentes()))
                        .toList(),
                resultado.saem().stream()
                        .map(p -> new JogadorDaPrevia(p.jogadorId(), p.nome(), false))
                        .toList(),
                resultado.mudam().stream()
                        .map(m -> new MudancaDeSituacao(
                                new JogadorDaPrevia(
                                        m.anterior().jogadorId(), m.anterior().nome(), false),
                                m.de(),
                                m.para()))
                        .toList(),
                resultado.aDispensar().stream()
                        .map(c -> new CobrancaADispensar(
                                c.id(),
                                new JogadorDaPrevia(c.jogadorId(), c.nomeDoJogador(), false),
                                c.valorCentavos(),
                                c.isenta(),
                                motivo))
                        .toList(),
                resultado.pendencias().stream()
                        .map(p -> new PendenciaACriar(
                                new JogadorDaPrevia(
                                        p.cobranca().jogadorId(), p.cobranca().nomeDoJogador(), false),
                                p.cobranca().id(),
                                p.cobranca().pagoCentavos()))
                        .toList());
    }

    private static JogadorDaPrevia jogadorDoItem(ItemDaConferencia item, Map<Long, JogadorConhecido> existentes) {
        if (item.jogadorId() != null) {
            return new JogadorDaPrevia(
                    item.jogadorId(), existentes.get(item.jogadorId()).nome(), false);
        }
        return new JogadorDaPrevia(null, item.novo().nome().strip(), true);
    }

    // ---------- CT-API-21 ----------

    /** Confirmação do registro (UC-05 passo 11) ou da substituição (UC-06 passo 6): tudo ou nada (RN-26, RNF-08). */
    public ListaConfirmada confirmar(long jogoId, PedidoDeLista pedido) {
        try {
            ListaConfirmada confirmada = transacao.execute(status -> gravar(jogoId, pedido));
            LOG.info(
                    "Lista do jogo {} confirmada: {} presenças, {} cobranças criadas, {} dispensadas, {} pendências,"
                            + " {} jogadores e {} apelidos novos.",
                    jogoId,
                    pedido.itens().size(),
                    confirmada.cobrancasCriadas(),
                    confirmada.cobrancasDispensadas(),
                    confirmada.pendenciasCriadas(),
                    confirmada.jogadoresCriados(),
                    confirmada.apelidosCriados());
            return confirmada;
        } catch (DuplicateKeyException conflito) {
            throw new ErroDeNegocio(409, LISTA_ALTERADA, "A lista do jogo mudou. Abra o jogo de novo.");
        }
    }

    private ListaConfirmada gravar(long jogoId, PedidoDeLista pedido) {
        Jogo jogo = jogos.porIdParaAlterar(jogoId).orElseThrow(ConsultaDeJogos::naoEncontrado);
        Plano plano = planejar(jogo, pedido, true);
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        Substituicao substituicao = plano.substituicao();

        Map<Integer, Long> idsDosNovos = new HashMap<>();
        for (ItemDaConferencia item : plano.novos()) {
            ItemDaConferencia.NovoJogador novo = item.novo();
            String nome = novo.nome().strip();
            long id = jogadores.inserir(
                    nome,
                    ChaveDeNome.de(nome),
                    tipoDoNovo(item),
                    novo.posicaoPadrao(),
                    novo.convidanteId(),
                    Contatos.NENHUM);
            idsDosNovos.put(item.indice(), id);
        }
        for (ApelidoPlanejado apelido : plano.apelidos()) {
            long dono = apelido.jogadorId() != null ? apelido.jogadorId() : idsDosNovos.get(apelido.indiceDoNovo());
            jogadores.inserirApelido(dono, apelido.texto(), ChaveDeNome.de(apelido.texto()), ORIGEM_LISTA);
        }
        if (substituicao != null) {
            listas.substituirVersaoAtual(jogo.id(), agora);
            listas.apagarPresencas(jogo.id());
        }
        listas.inserirVersao(jogo.id(), pedido.texto(), agora);
        for (ItemDaConferencia item : plano.itens()) {
            listas.inserirPresenca(jogo.id(), idDoJogador(item, idsDosNovos), item);
        }
        int dispensadas = 0;
        int pendenciasCriadas = 0;
        if (substituicao != null) {
            for (CobrancaDoJogo cobranca : substituicao.resultado().aDispensar()) {
                cobrancas.dispensarNaRecolagem(cobranca.id(), substituicao.motivoDaDispensa(), substituicao.dia());
                dispensadas++;
            }
        }
        int isentas = 0;
        for (CobrancaPlanejada cobranca : plano.cobrancas()) {
            cobrancas.gravar(cobranca.calculada(), idDoJogador(cobranca.item(), idsDosNovos), jogo.id(), agora);
            if (cobranca.calculada().isenta()) {
                isentas++;
            }
        }
        if (substituicao != null) {
            for (PendenciaNova pendencia : substituicao.resultado().pendencias()) {
                CobrancaDoJogo cobranca = pendencia.cobranca();
                pendencias.abrir(
                        jogo.id(),
                        cobranca.jogadorId(),
                        cobranca.id(),
                        substituicao.motivoDaPendencia(pendencia.saida()),
                        agora);
                pendenciasCriadas++;
            }
        }
        listas.marcarConferido(jogo.id());
        return new ListaConfirmada(
                new JogoConferido(jogo.id(), "conferido"),
                plano.cobrancas().size(),
                isentas,
                dispensadas,
                pendenciasCriadas,
                plano.novos().size(),
                plano.apelidos().size());
    }

    private static long idDoJogador(ItemDaConferencia item, Map<Integer, Long> idsDosNovos) {
        return item.jogadorId() != null ? item.jogadorId() : idsDosNovos.get(item.indice());
    }

    // ---------- regras comuns à prévia e à confirmação ----------

    /**
     * Calcula o que a confirmação grava. Sem versão atual, é o registro (UC-05); com versão atual, a substituição
     * (UC-06). {@code travar}: na confirmação, trava as cobranças do jogo até o fim da transação.
     */
    private Plano planejar(Jogo jogo, PedidoDeLista pedido, boolean travar) {
        exigirDoSistema(jogo);
        Long atual = listas.versaoAtual(jogo.id()).orElse(null);
        if (!Objects.equals(atual, pedido.versaoAtualId())) {
            throw new ErroDeNegocio(409, LISTA_ALTERADA, "A lista do jogo mudou. Abra o jogo de novo.");
        }
        if (pedido.texto() == null || pedido.texto().isBlank()) {
            throw new ErroDeNegocio(422, "texto_vazio", "Cole o texto da lista antes de estruturar.");
        }
        if (pedido.itens().isEmpty()) {
            throw new ErroDeNegocio(422, "nenhum_nome", "Nenhum nome de jogador na conferência.");
        }

        Map<Long, JogadorConhecido> existentes = casamento.jogadores().stream()
                .collect(Collectors.toMap(JogadorConhecido::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<ItemDaConferencia> itens = pedido.itens().stream()
                .map(item -> jogadorAusente(item, existentes) ? semJogador(item) : item)
                .toList();
        validar(itens, existentes);

        List<ItemDaConferencia> novos = itens.stream()
                .filter(item -> item.novo() != null && item.jogadorId() == null)
                .toList();
        List<ApelidoPlanejado> apelidos = apelidos(itens, existentes);
        Substituicao substituicao = atual == null ? null : substituicao(jogo, itens, travar);
        Set<Long> comCobranca =
                substituicao == null ? Set.of() : substituicao.resultado().jogadoresComCobranca();
        // RN-29 a e d: quem já tem cobrança de avulso não dispensada no jogo fica com ela; os outros avulsos
        // presentes na linha ganham cobrança nova (RN-25).
        List<ItemDaConferencia> cobraveis = itens.stream()
                .filter(ItemDaConferencia::presenteNaLinha)
                .filter(item -> AVULSO.equals(tipoDoItem(item, existentes)))
                .filter(item -> item.jogadorId() == null || !comCobranca.contains(item.jogadorId()))
                .toList();
        List<CobrancaCalculada> calculadas = cobrancas.calcular(
                jogo.data(),
                cobraveis.stream()
                        .map(item -> new Cobravel(item.jogadorId(), nomeDoItem(item, existentes)))
                        .toList());
        List<CobrancaPlanejada> planejadas = new ArrayList<>();
        for (int i = 0; i < cobraveis.size(); i++) {
            planejadas.add(new CobrancaPlanejada(cobraveis.get(i), calculadas.get(i)));
        }
        return new Plano(jogo, itens, existentes, novos, apelidos, planejadas, substituicao);
    }

    /** Compara a versão atual com a conferência e decide o destino das cobranças do jogo (RN-29, RN-30). */
    private Substituicao substituicao(Jogo jogo, List<ItemDaConferencia> itens, boolean travar) {
        Set<Long> comPendencia = pendencias.cobrancasComPendenciaAberta(jogo.id());
        List<CobrancaDoJogo> doJogo = new ArrayList<>();
        for (AvulsoDoJogo cobranca : cobrancas.doJogo(jogo.id(), travar)) {
            doJogo.add(new CobrancaDoJogo(
                    cobranca.id(),
                    cobranca.jogadorId(),
                    cobranca.nomeDoJogador(),
                    cobranca.valorCentavos(),
                    cobranca.isenta(),
                    cobranca.pagoCentavos(),
                    comPendencia.contains(cobranca.id())));
        }
        SubstituicaoDaLista.Resultado resultado =
                SubstituicaoDaLista.calcular(listas.presencas(jogo.id()), itens, doJogo);
        return new Substituicao(resultado, LocalDate.now(relogio));
    }

    private void validar(List<ItemDaConferencia> itens, Map<Long, JogadorConhecido> existentes) {
        List<Problema.Item> problemas = new ArrayList<>();
        try {
            ConferenciaDaLista.validar(itens);
        } catch (ConferenciaInvalida e) {
            e.falhas().forEach(f -> problemas.add(new Problema.Item(String.valueOf(f.indice()), f.codigo(), null)));
        }
        for (ItemDaConferencia item : itens) {
            if (item.novo() != null
                    && item.novo().convidanteId() != null
                    && !existentes.containsKey(item.novo().convidanteId())) {
                problemas.add(new Problema.Item(String.valueOf(item.indice()), "convidante_inexistente", null));
            }
        }
        if (!problemas.isEmpty()) {
            throw new ErroDeNegocio(
                    422,
                    ConferenciaInvalida.CODIGO,
                    "Resolva os itens apontados antes de confirmar.",
                    List.of(),
                    Map.of("itens", problemas));
        }
    }

    /** Apelidos de lista de INV-42, um por jogador e texto. */
    private static List<ApelidoPlanejado> apelidos(
            List<ItemDaConferencia> itens, Map<Long, JogadorConhecido> existentes) {
        List<ApelidoPlanejado> apelidos = new ArrayList<>();
        for (ItemDaConferencia item : itens) {
            if (item.jogadorId() != null) {
                JogadorConhecido jogador = existentes.get(item.jogadorId());
                if (ConferenciaDaLista.viraApelido(item.nomeComoEscrito(), jogador.nome(), jogador.apelidos())) {
                    apelidos.add(new ApelidoPlanejado(item.nomeComoEscrito(), jogador.id(), null, jogador.nome()));
                }
            } else if (item.novo() != null) {
                String nome = item.novo().nome().strip();
                if (ConferenciaDaLista.viraApelido(item.nomeComoEscrito(), nome, List.of())) {
                    apelidos.add(new ApelidoPlanejado(item.nomeComoEscrito(), null, item.indice(), nome));
                }
            }
        }
        return apelidos;
    }

    /** Outro jogador que já tem o texto no nome ou num apelido (aviso, como em CT-API-06). */
    private static Referencia outroDono(ApelidoPlanejado apelido, List<JogadorConhecido> todos) {
        Optional<JogadorConhecido> outro = todos.stream()
                .filter(j -> !Objects.equals(j.id(), apelido.jogadorId()))
                .filter(j -> j.temOTexto(apelido.texto()))
                .findFirst();
        return outro.map(j -> new Referencia(j.id(), j.nome())).orElse(null);
    }

    private static Referencia convidante(Long convidanteId, Map<Long, JogadorConhecido> existentes) {
        if (convidanteId == null) {
            return null;
        }
        JogadorConhecido jogador = existentes.get(convidanteId);
        return jogador == null ? null : new Referencia(jogador.id(), jogador.nome());
    }

    private static Totais totais(List<ItemDaConferencia> itens) {
        long presentes = itens.stream()
                .filter(i -> ItemDaConferencia.PRESENTE.equals(i.situacao()))
                .count();
        long faltas = itens.stream()
                .filter(i -> ItemDaConferencia.FALTA.equals(i.situacao()))
                .count();
        long reservas = itens.stream()
                .filter(i -> ItemDaConferencia.RESERVA.equals(i.situacao()))
                .count();
        return new Totais(presentes, faltas, reservas);
    }

    private static String tipoDoItem(ItemDaConferencia item, Map<Long, JogadorConhecido> existentes) {
        return item.jogadorId() != null ? existentes.get(item.jogadorId()).tipo() : tipoDoNovo(item);
    }

    private static String nomeDoItem(ItemDaConferencia item, Map<Long, JogadorConhecido> existentes) {
        return item.jogadorId() != null
                ? existentes.get(item.jogadorId()).nome()
                : item.novo().nome().strip();
    }

    private static String tipoDoNovo(ItemDaConferencia item) {
        String tipo = item.novo().tipo();
        return tipo == null ? AVULSO : tipo;
    }

    /** Jogador inexistente ou novo sem nome contam como item sem jogador (E4). */
    private static boolean jogadorAusente(ItemDaConferencia item, Map<Long, JogadorConhecido> existentes) {
        if (item.jogadorId() != null) {
            return !existentes.containsKey(item.jogadorId());
        }
        return item.novo() != null
                && (item.novo().nome() == null || item.novo().nome().isBlank());
    }

    private static ItemDaConferencia semJogador(ItemDaConferencia item) {
        return new ItemDaConferencia(
                item.indice(),
                item.secao(),
                item.numero(),
                item.nomeComoEscrito(),
                item.anotacao(),
                item.situacao(),
                null,
                null);
    }

    private static void exigirDoSistema(Jogo jogo) {
        if (!jogo.doSistema()) {
            throw new ErroDeNegocio(409, JOGO_NAO_ACEITA_LISTA, "Jogo migrado não aceita lista.");
        }
    }
}
