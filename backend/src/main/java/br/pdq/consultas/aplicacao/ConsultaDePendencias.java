package br.pdq.consultas.aplicacao;

import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.consultas.adaptador.persistencia.LeituraDePendencias;
import br.pdq.consultas.adaptador.persistencia.LeituraDePendencias.Linha;
import br.pdq.consultas.adaptador.persistencia.LeituraDePendencias.LinhaDePagamento;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta das pendências (C-10, UC-13 passos 1 e 2, A1, A2; CT-API-31). A cobrança e os pagamentos vêm no estado
 * atual (RN-73), com a dispensa quando houver (RN-74, P-35). Sem efeito.
 */
@Service
public class ConsultaDePendencias {

    /** {@code local:{id, nome}}. */
    public record Local(long id, String nome) {}

    /** {@code jogo:{id, data, local}}. */
    public record Jogo(long id, LocalDate data, Local local) {}

    /** {@code jogador:{id, nome}}. */
    public record Jogador(long id, String nome) {}

    /** {@code dispensa:{motivo, data, origem}}. */
    public record Dispensa(String motivo, LocalDate data, String origem) {}

    /** Cobrança no estado atual. */
    public record Cobranca(long id, long valorCentavos, long pagoCentavos, String situacao, Dispensa dispensa) {}

    /** Pagamento atual; o {@code id} é o {@code pagamentoId} de "mover". */
    public record Pagamento(long id, LocalDate data, long valorCentavos, String forma) {}

    /** Item de CT-API-31. */
    public record Pendencia(
            long id,
            Jogo jogo,
            Jogador jogador,
            Cobranca cobranca,
            List<Pagamento> pagamentos,
            String motivo,
            OffsetDateTime criadaEm,
            String situacao,
            String resolucao,
            OffsetDateTime resolvidaEm) {}

    /** {@code {abertas}}. */
    public record Contagem(long abertas) {}

    private final LeituraDePendencias leitura;

    public ConsultaDePendencias(LeituraDePendencias leitura) {
        this.leitura = leitura;
    }

    /** {@code incluirResolvidas} vazio ou {@code false}: só abertas. Fora de {@code true} e {@code false}: 400. */
    @Transactional(readOnly = true)
    public List<Pendencia> listar(String incluirResolvidas) {
        boolean todas = incluir(incluirResolvidas);
        List<Linha> linhas = leitura.listar(todas);
        Map<Long, List<LinhaDePagamento>> pagamentos = leitura.pagamentos(
                linhas.stream().map(Linha::cobrancaId).distinct().toList());
        return linhas.stream()
                .map(l -> new Pendencia(
                        l.id(),
                        new Jogo(l.jogoId(), l.jogoData(), new Local(l.localId(), l.localNome())),
                        new Jogador(l.jogadorId(), l.jogadorNome()),
                        new Cobranca(
                                l.cobrancaId(),
                                l.valorCentavos(),
                                l.pagoCentavos(),
                                l.cobrancaSituacao(),
                                l.dispensaMotivo() == null
                                        ? null
                                        : new Dispensa(l.dispensaMotivo(), l.dispensadaEm(), l.dispensaOrigem())),
                        pagamentos.getOrDefault(l.cobrancaId(), List.of()).stream()
                                .map(p -> new Pagamento(p.id(), p.data(), p.valorCentavos(), p.forma()))
                                .toList(),
                        l.motivo(),
                        l.criadaEm(),
                        l.situacao(),
                        l.resolucao(),
                        l.resolvidaEm()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Contagem contagem() {
        return new Contagem(leitura.abertas());
    }

    private static boolean incluir(String texto) {
        if (texto == null || texto.isBlank() || texto.equals("false")) {
            return false;
        }
        if (texto.equals("true")) {
            return true;
        }
        throw new RequisicaoInvalida("incluirResolvidas");
    }
}
