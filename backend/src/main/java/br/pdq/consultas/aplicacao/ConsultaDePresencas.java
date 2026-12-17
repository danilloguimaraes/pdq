package br.pdq.consultas.aplicacao;

import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.calendario.dominio.CalendarioDeJogos;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.consultas.adaptador.persistencia.LeituraDePresencas;
import br.pdq.consultas.aplicacao.VistasDePresencas.JogadorDaConsulta;
import br.pdq.consultas.aplicacao.VistasDePresencas.JogoDoJogador;
import br.pdq.consultas.aplicacao.VistasDePresencas.PresencasDoJogador;
import br.pdq.consultas.aplicacao.VistasDePresencas.TotaisDoJogador;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CT-API-40 Presenças do jogador (UC-14). Inclui jogos migrados e do sistema (RN-63). Os totais são contados das
 * presenças lidas, a cada consulta, e nunca gravados (RN-62).
 */
@Service
public class ConsultaDePresencas {

    private static final String SISTEMA = "sistema";

    private final LeituraDePresencas leitura;
    private final ConsultaDeCalendario calendario;

    public ConsultaDePresencas(LeituraDePresencas leitura, ConsultaDeCalendario calendario) {
        this.leitura = leitura;
        this.calendario = calendario;
    }

    /** Jogador inexistente: 404 {@code nao_encontrado}. Data fora de aaaa-mm-dd: 400 {@code filtro_invalido}. */
    @Transactional(readOnly = true)
    public PresencasDoJogador doJogador(long jogadorId, String de, String ate) {
        LocalDate inicio = data(de);
        LocalDate fim = data(ate);
        JogadorDaConsulta jogador = leitura.jogador(jogadorId)
                .orElseThrow(() -> new ErroDeNegocio(404, "nao_encontrado", "Jogador não encontrado."));
        CalendarioDeJogos dias = calendario.calendario();
        List<JogoDoJogador> jogos = leitura.jogosDoJogador(jogadorId, inicio, fim).stream()
                .map(linha -> new JogoDoJogador(
                        linha.jogoId(),
                        linha.data(),
                        linha.local(),
                        linha.origem(),
                        linha.situacao(),
                        dias.partidaAvulsa(linha.data(), SISTEMA.equals(linha.origem()))))
                .toList();
        return new PresencasDoJogador(jogador, jogos, totais(jogos));
    }

    private static TotaisDoJogador totais(List<JogoDoJogador> jogos) {
        return new TotaisDoJogador(contar(jogos, "presente"), contar(jogos, "falta"), contar(jogos, "reserva"));
    }

    private static long contar(List<JogoDoJogador> jogos, String situacao) {
        return jogos.stream().filter(jogo -> situacao.equals(jogo.situacao())).count();
    }

    private static LocalDate data(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.strip());
        } catch (DateTimeParseException e) {
            throw new ErroDeNegocio(400, "filtro_invalido", "Filtro inválido.");
        }
    }
}
