package br.pdq.pendencias.aplicacao;

import br.pdq.pendencias.adaptador.persistencia.RepositorioDePendencias;
import java.time.OffsetDateTime;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Pendências que a recolagem cria (C-07; UC-06, RN-29 c, INV-37): no máximo uma aberta por cobrança. Grava dentro da
 * transação de quem chama.
 */
@Service
public class PendenciasDaRecolagem {

    private final RepositorioDePendencias repositorio;

    public PendenciasDaRecolagem(RepositorioDePendencias repositorio) {
        this.repositorio = repositorio;
    }

    /** Cobranças do jogo que já têm pendência aberta e por isso não ganham outra. */
    public Set<Long> cobrancasComPendenciaAberta(long jogoId) {
        return repositorio.cobrancasComPendenciaAberta(jogoId);
    }

    public long abrir(long jogoId, long jogadorId, long cobrancaId, String motivo, OffsetDateTime agora) {
        return repositorio.abrir(jogoId, jogadorId, cobrancaId, motivo, agora);
    }
}
