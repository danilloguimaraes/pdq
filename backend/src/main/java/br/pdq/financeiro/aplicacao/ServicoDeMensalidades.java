package br.pdq.financeiro.aplicacao;

import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.calendario.aplicacao.ConsultaDeCalendario.Partidas;
import br.pdq.comum.Vigencia;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.BeneficioAtivo;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.ConfiguracaoDeMensalidade;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.MensalidadeExistente;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.MensalistaAtivo;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.NovaMensalidade;
import br.pdq.financeiro.dominio.ValorComBeneficio;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Geração das mensalidades do mês (UC-08; C-06, CT-API-23 e CT-API-24). Recebem os mensalistas ativos (RN-36), uma
 * por jogador e mês (RN-37, INV-20), com o valor cheio e o vencimento da mensalidade vigente no dia 1 do mês (RN-38,
 * INV-21) e o benefício ativo de cada um no momento (RN-83, RN-84, INV-52, INV-53). A prévia traz N de partidas,
 * calculado na hora pelo calendário de jogos (RN-81, INV-50).
 */
@Service
public class ServicoDeMensalidades {

    public static final String MES_INVALIDO = "mes_invalido";
    public static final String SEM_MENSALIDADE_VIGENTE = "sem_mensalidade_vigente";
    public static final String SEM_MENSALISTAS = "sem_mensalistas";
    public static final String MENSALISTA_GOLEIRO = "mensalista_goleiro";
    public static final String SEM_DIAS_DE_JOGO = "sem_dias_de_jogo";

    private static final Pattern FORMATO_DO_MES = Pattern.compile("\\d{4}-\\d{2}");

    /** Jogador citado nas respostas. */
    public record JogadorCitado(long id, String nome) {}

    /** Configuração usada no mês. */
    public record ConfiguracaoUsada(long id, long valorCentavos, int diaVencimento) {}

    /** Benefício aplicado na linha. */
    public record BeneficioAplicado(int percentual, String contribuicao) {}

    /** Linha de "vão receber". */
    public record VaiReceber(
            JogadorCitado jogador,
            long valorCheioCentavos,
            BeneficioAplicado beneficio,
            long valorCentavos,
            boolean isenta,
            LocalDate vencimento) {}

    /** Linha de "já têm". */
    public record JaTem(JogadorCitado jogador, long cobrancaId, String situacao, boolean isenta) {}

    /** Alerta da prévia: {@code mensalista_goleiro} com o jogador, ou {@code sem_dias_de_jogo}. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Alerta(String codigo, JogadorCitado jogador) {}

    /** Resposta de CT-API-23. */
    public record Previa(
            String mes,
            ConfiguracaoUsada configuracao,
            Partidas partidas,
            List<VaiReceber> vaoReceber,
            long totalCentavos,
            List<JaTem> jaTem,
            List<Alerta> alertas) {}

    /** Resposta de CT-API-24. */
    public record Geracao(String mes, int geradas, int isentas) {}

    /** Mensalidades calculadas de um mês, ainda não gravadas. */
    private record Calculo(
            ConfiguracaoDeMensalidade configuracao,
            List<MensalistaAtivo> mensalistas,
            List<VaiReceber> vaoReceber,
            List<JaTem> jaTem) {}

    private final RepositorioDeCobrancas repositorio;
    private final ConsultaDeCalendario calendario;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ServicoDeMensalidades(
            RepositorioDeCobrancas repositorio,
            ConsultaDeCalendario calendario,
            TransactionTemplate transacao,
            Clock relogio) {
        this.repositorio = repositorio;
        this.calendario = calendario;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** {@code aaaa-mm} → mês; fora do formato, 400 {@code mes_invalido}. */
    public static YearMonth mes(String texto) {
        if (texto == null || !FORMATO_DO_MES.matcher(texto).matches()) {
            throw mesInvalido();
        }
        try {
            return YearMonth.parse(texto);
        } catch (DateTimeParseException e) {
            throw mesInvalido();
        }
    }

    /** CT-API-23: prévia sem gravar nada. */
    public Previa previa(YearMonth mes) {
        Calculo calculo = transacao.execute(status -> {
            status.setRollbackOnly();
            return calcular(mes);
        });
        Partidas partidas = calendario.partidasDoMes(mes);
        long total = calculo.vaoReceber().stream()
                .filter(v -> !v.isenta())
                .mapToLong(VaiReceber::valorCentavos)
                .sum();
        List<Alerta> alertas = new ArrayList<>();
        for (MensalistaAtivo mensalista : calculo.mensalistas()) {
            if ("goleiro".equals(mensalista.posicaoPadrao())) {
                alertas.add(new Alerta(MENSALISTA_GOLEIRO, citado(mensalista)));
            }
        }
        if (partidas.semDiasDeJogo()) {
            alertas.add(new Alerta(SEM_DIAS_DE_JOGO, null));
        }
        ConfiguracaoDeMensalidade configuracao = calculo.configuracao();
        return new Previa(
                mes.toString(),
                new ConfiguracaoUsada(configuracao.id(), configuracao.valorCentavos(), configuracao.diaVencimento()),
                partidas,
                calculo.vaoReceber(),
                total,
                calculo.jaTem(),
                alertas);
    }

    /**
     * CT-API-24: recalcula na hora e grava as que faltam numa transação. A isenta nasce paga, sem pagamento (RN-84).
     * Pedido concorrente não repete mensalidade (INV-20).
     */
    public Geracao gerar(YearMonth mes) {
        return transacao.execute(status -> {
            Calculo calculo = calcular(mes);
            OffsetDateTime agora = OffsetDateTime.now(relogio);
            int geradas = 0;
            int isentas = 0;
            for (VaiReceber linha : calculo.vaoReceber()) {
                boolean inserida = repositorio.inserirMensalidade(
                        new NovaMensalidade(
                                linha.jogador().id(),
                                mes.atDay(1),
                                linha.valorCheioCentavos(),
                                linha.beneficio() == null
                                        ? null
                                        : linha.beneficio().percentual(),
                                linha.beneficio() == null
                                        ? null
                                        : linha.beneficio().contribuicao(),
                                linha.valorCentavos(),
                                linha.vencimento(),
                                calculo.configuracao().id(),
                                linha.isenta() ? "paga" : "aberta"),
                        agora);
                if (inserida) {
                    geradas++;
                    if (linha.isenta()) {
                        isentas++;
                    }
                }
            }
            return new Geracao(mes.toString(), geradas, isentas);
        });
    }

    private Calculo calcular(YearMonth mes) {
        LocalDate primeiroDia = mes.atDay(1);
        ConfiguracaoDeMensalidade configuracao = Vigencia.naData(
                        repositorio.configuracoesDeMensalidade(), ConfiguracaoDeMensalidade::vigenteDesde, primeiroDia)
                .orElseThrow(() -> new ErroDeNegocio(
                        422,
                        SEM_MENSALIDADE_VIGENTE,
                        "Não há mensalidade vigente no primeiro dia do mês.",
                        List.of(),
                        Map.of("data", primeiroDia.toString())));
        List<MensalistaAtivo> mensalistas = repositorio.mensalistasAtivos();
        if (mensalistas.isEmpty()) {
            throw new ErroDeNegocio(422, SEM_MENSALISTAS, "Nenhum jogador ativo está marcado como mensalista.");
        }
        List<MensalidadeExistente> existentes = repositorio.mensalidadesDoMes(primeiroDia);
        Set<Long> comMensalidade =
                existentes.stream().map(MensalidadeExistente::jogadorId).collect(Collectors.toSet());
        List<MensalistaAtivo> semMensalidade = mensalistas.stream()
                .filter(m -> !comMensalidade.contains(m.id()))
                .toList();
        Map<Long, BeneficioAtivo> beneficios = repositorio.beneficios(
                semMensalidade.stream().map(MensalistaAtivo::id).toList());
        LocalDate vencimento = mes.atDay(Math.min(configuracao.diaVencimento(), mes.lengthOfMonth()));
        List<VaiReceber> vaoReceber = new ArrayList<>();
        for (MensalistaAtivo mensalista : semMensalidade) {
            BeneficioAtivo beneficio = beneficios.get(mensalista.id());
            ValorComBeneficio valor = ValorComBeneficio.de(
                    configuracao.valorCentavos(), beneficio == null ? null : beneficio.percentual());
            if (valor.zeradoSemIsencao()) {
                Map<String, Object> citado = new LinkedHashMap<>();
                citado.put("id", mensalista.id());
                citado.put("nome", mensalista.nome());
                throw new ErroDeNegocio(
                        422,
                        CobrancasDeAvulso.VALOR_COM_BENEFICIO_ZERADO,
                        "O benefício zera o valor da mensalidade sem ser isenção.",
                        List.of(),
                        Map.of("jogador", citado));
            }
            vaoReceber.add(new VaiReceber(
                    citado(mensalista),
                    valor.valorCheioCentavos(),
                    beneficio == null ? null : new BeneficioAplicado(beneficio.percentual(), beneficio.contribuicao()),
                    valor.valorCentavos(),
                    valor.isenta(),
                    vencimento));
        }
        List<JaTem> jaTem = existentes.stream()
                .map(e -> new JaTem(
                        new JogadorCitado(e.jogadorId(), e.nomeDoJogador()), e.id(), e.situacao(), e.isenta()))
                .toList();
        return new Calculo(configuracao, mensalistas, vaoReceber, jaTem);
    }

    private static JogadorCitado citado(MensalistaAtivo mensalista) {
        return new JogadorCitado(mensalista.id(), mensalista.nome());
    }

    private static ErroDeNegocio mesInvalido() {
        return new ErroDeNegocio(400, MES_INVALIDO, "Informe o mês no formato aaaa-mm.");
    }
}
