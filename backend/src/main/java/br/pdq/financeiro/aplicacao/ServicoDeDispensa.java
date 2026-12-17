package br.pdq.financeiro.aplicacao;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.SituacaoParaDispensa;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dispensa de uma cobrança pela tela (UC-12; C-06, CT-API-30). Só cobrança aberta é dispensada; a isenta, que nasce
 * paga, não (RN-58, RN-84). O motivo é obrigatório. A cobrança e seus pagamentos continuam gravados e a dispensa
 * não se desfaz (INV-30). Pendência aberta não impede a dispensa e continua aberta (RN-73, INV-37).
 */
@Service
public class ServicoDeDispensa {

    public static final String MOTIVO_VAZIO = "motivo_vazio";
    public static final String COBRANCA_NAO_ABERTA = "cobranca_nao_aberta";
    public static final String ORIGEM_TELA = "tela";

    /** Dispensa gravada. */
    public record Dispensa(String motivo, LocalDate data, String origem) {}

    /** Cobrança dispensada. */
    public record CobrancaDispensada(long id, String situacao, Dispensa dispensa) {}

    /** Resposta de CT-API-30. */
    public record Resultado(CobrancaDispensada cobranca) {}

    private final RepositorioDeCobrancas cobrancas;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ServicoDeDispensa(RepositorioDeCobrancas cobrancas, TransactionTemplate transacao, Clock relogio) {
        this.cobrancas = cobrancas;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public Resultado dispensar(long cobrancaId, String motivoInformado) {
        String motivo = motivoInformado == null ? "" : motivoInformado.strip();
        if (motivo.isEmpty()) {
            throw new ErroDeNegocio(422, MOTIVO_VAZIO, "Informe o motivo.");
        }
        return transacao.execute(status -> {
            SituacaoParaDispensa atual = cobrancas
                    .travarParaDispensa(cobrancaId)
                    .orElseThrow(() -> new ErroDeNegocio(404, "nao_encontrado", "Cobrança não encontrada."));
            if (!"aberta".equals(atual.situacao()) || atual.isenta()) {
                throw naoAberta();
            }
            LocalDate hoje = LocalDate.now(relogio);
            if (cobrancas.dispensarPelaTela(cobrancaId, motivo, hoje) != 1) {
                throw naoAberta();
            }
            return new Resultado(
                    new CobrancaDispensada(cobrancaId, "dispensada", new Dispensa(motivo, hoje, ORIGEM_TELA)));
        });
    }

    private static ErroDeNegocio naoAberta() {
        return new ErroDeNegocio(409, COBRANCA_NAO_ABERTA, "Só cobrança em aberto pode ser dispensada.");
    }
}
