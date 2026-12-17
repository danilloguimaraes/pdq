package br.pdq.calendario.dominio;

import br.pdq.comum.Vigencia;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Dia de jogo e partida avulsa (INV-47, INV-48), calculados a cada consulta a partir das configurações de dias de jogo.
 * Nada daqui é gravado.
 */
public final class CalendarioDeJogos {

    private final List<DiasDeJogo> configuracoes;

    public CalendarioDeJogos(List<DiasDeJogo> configuracoes) {
        this.configuracoes = List.copyOf(configuracoes);
    }

    /** Configuração vigente na data (RN-32), se houver. */
    public Optional<DiasDeJogo> vigenteEm(LocalDate data) {
        return Vigencia.naData(configuracoes, DiasDeJogo::vigenteDesde, data);
    }

    /** A data cai num dia de jogo da configuração vigente nela (INV-47). */
    public boolean diaDeJogo(LocalDate data) {
        return vigenteEm(data).map(c -> c.incluiODiaDe(data)).orElse(false);
    }

    /**
     * Partida avulsa (RN-14, INV-48): jogo de origem sistema fora do dia de jogo vigente; sem configuração vigente,
     * todo jogo do sistema é partida avulsa. Jogo migrado nunca é.
     */
    public boolean partidaAvulsa(LocalDate data, boolean doSistema) {
        return doSistema && !diaDeJogo(data);
    }
}
