package br.pdq.calendario.aplicacao;

import br.pdq.calendario.adaptador.persistencia.RepositorioDeDiasDeJogo;
import br.pdq.calendario.dominio.CalendarioDeJogos;
import br.pdq.calendario.dominio.DiasDeJogo;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leituras do calendário de jogos (C-17): o calendário para o cálculo de partida avulsa e a lista de CT-API-52. */
@Service
public class ConsultaDeCalendario {

    /** Item de {@code GET /api/dias-de-jogo} (CT-API-52); {@code vigente} = vigente hoje. */
    public record DiasDeJogoNaLista(long id, LocalDate vigenteDesde, List<String> dias, boolean vigente) {}

    private final RepositorioDeDiasDeJogo repositorio;
    private final Clock relogio;

    public ConsultaDeCalendario(RepositorioDeDiasDeJogo repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    /** Calendário com todas as configurações, lido na hora (RN-75: correção vale na hora). */
    @Transactional(readOnly = true)
    public CalendarioDeJogos calendario() {
        return new CalendarioDeJogos(repositorio.todas());
    }

    /** CT-API-52 GET: configurações por "vigente desde", com a vigente hoje marcada. */
    @Transactional(readOnly = true)
    public List<DiasDeJogoNaLista> listar() {
        List<DiasDeJogo> todas = repositorio.todas();
        Optional<DiasDeJogo> vigente = new CalendarioDeJogos(todas).vigenteEm(LocalDate.now(relogio));
        return todas.stream()
                .map(c -> new DiasDeJogoNaLista(
                        c.id(),
                        c.vigenteDesde(),
                        c.nomes(),
                        vigente.map(v -> v.id() == c.id()).orElse(false)))
                .toList();
    }
}
