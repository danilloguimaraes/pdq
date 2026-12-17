package br.pdq.jogos.dominio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Agregado Jogo, na parte do UC-04: data, local, origem, situação e a marcação "conta nas partidas da mensalidade"
 * (RN-13 a RN-17, RN-76, INV-11, INV-49). Data e local o descrevem, não o identificam: pode haver vários jogos na
 * mesma data (RN-13).
 */
public record Jogo(Long id, LocalDate data, long localId, Origem origem, Situacao situacao, Boolean contaNasPartidas) {

    public static final String DATA_VAZIA = "data_vazia";
    public static final String LOCAL_VAZIO = "local_vazio";

    public Jogo {
        if (origem == Origem.MIGRACAO && situacao != Situacao.CONFERIDO) {
            throw new IllegalArgumentException("Jogo migrado é sempre conferido (INV-11).");
        }
        if ((origem == Origem.SISTEMA) != (contaNasPartidas != null)) {
            throw new IllegalArgumentException("Só o jogo do sistema tem a marcação (INV-49).");
        }
    }

    /**
     * Jogo novo, aberto, de origem sistema (RN-15). A marcação ausente vale "conta" (RN-76).
     *
     * @throws DadosDoJogoInvalidos sem data ou sem local (E2)
     */
    public static Jogo abrir(LocalDate data, Long localId, Boolean contaNasPartidas) {
        exigirDataELocal(data, localId);
        return new Jogo(
                null,
                data,
                localId,
                Origem.SISTEMA,
                Situacao.ABERTO,
                contaNasPartidas == null ? Boolean.TRUE : contaNasPartidas);
    }

    /** Confere data e local informados (E2); com os dois faltando, as duas falhas vêm juntas. */
    public static void exigirDataELocal(LocalDate data, Long localId) {
        List<DadosDoJogoInvalidos.Falha> falhas = new ArrayList<>();
        if (data == null) {
            falhas.add(new DadosDoJogoInvalidos.Falha("data", DATA_VAZIA));
        }
        if (localId == null) {
            falhas.add(new DadosDoJogoInvalidos.Falha("localId", LOCAL_VAZIO));
        }
        if (!falhas.isEmpty()) {
            throw new DadosDoJogoInvalidos(falhas);
        }
    }

    public boolean doSistema() {
        return origem == Origem.SISTEMA;
    }

    public boolean aberto() {
        return situacao == Situacao.ABERTO;
    }

    /** Data e local só mudam com o jogo aberto (RN-15, E3); a marcação não muda (A2). */
    public Jogo comDataELocal(LocalDate novaData, long novoLocalId) {
        exigirAberto();
        return new Jogo(id, novaData, novoLocalId, origem, situacao, contaNasPartidas);
    }

    /** Marca ou desmarca "conta nas partidas", aberto ou conferido (A4, INV-49); migrado recusa. */
    public Jogo comMarcacao(boolean conta) {
        if (!doSistema()) {
            throw new JogoRecusado(JogoRecusado.MIGRADO, "Jogo migrado não tem a marcação.");
        }
        return new Jogo(id, data, localId, origem, situacao, conta);
    }

    /** Só jogo aberto pode ser excluído (RN-17, E3). */
    public void exigirExcluivel() {
        exigirAberto();
    }

    /** Recusa com {@code jogo_nao_aberto} o jogo conferido ou migrado (RN-15, RN-17). */
    public void exigirAberto() {
        if (!aberto()) {
            throw new JogoRecusado(JogoRecusado.NAO_ABERTO, "Só jogo aberto pode mudar ou ser excluído.");
        }
    }
}
