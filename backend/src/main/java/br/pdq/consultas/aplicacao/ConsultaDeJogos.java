package br.pdq.consultas.aplicacao;

import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.calendario.dominio.CalendarioDeJogos;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.consultas.adaptador.persistencia.LeituraDeJogos;
import br.pdq.consultas.adaptador.persistencia.LeituraDeJogos.Filtro;
import br.pdq.consultas.adaptador.persistencia.LeituraDeJogos.Linha;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoCompleto;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoNaLista;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoResumo;
import br.pdq.consultas.aplicacao.VistasDeJogo.Totais;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas de jogos (C-10): listar (CT-API-13) e ver (CT-API-15). A indicação de partida avulsa é calculada a cada
 * consulta pelo calendário de jogos (C-17, INV-48), nunca lida de coluna.
 */
@Service
public class ConsultaDeJogos {

    private static final String SISTEMA = "sistema";
    private static final Set<String> ORIGENS = Set.of(SISTEMA, "migracao");
    private static final Set<String> SITUACOES = Set.of("aberto", "conferido");

    private final LeituraDeJogos leitura;
    private final ConsultaDeCalendario calendario;

    public ConsultaDeJogos(LeituraDeJogos leitura, ConsultaDeCalendario calendario) {
        this.leitura = leitura;
        this.calendario = calendario;
    }

    /** CT-API-13. Filtro fora do aceito: 400 {@code filtro_invalido}. */
    @Transactional(readOnly = true)
    public List<JogoNaLista> listar(String de, String ate, String origem, String situacao) {
        Filtro filtro = new Filtro(data(de), data(ate), opcao(origem, ORIGENS), opcao(situacao, SITUACOES));
        CalendarioDeJogos dias = calendario.calendario();
        return leitura.listar(filtro).stream()
                .map(linha -> new JogoNaLista(
                        linha.id(),
                        linha.data(),
                        linha.local(),
                        linha.origem(),
                        linha.situacao(),
                        linha.contaNasPartidas(),
                        partidaAvulsa(dias, linha),
                        linha.presentes(),
                        linha.faltas(),
                        linha.reservas()))
                .toList();
    }

    /** CT-API-15: dados, presenças, totais e versões da lista. */
    @Transactional(readOnly = true)
    public JogoCompleto ver(long id) {
        Linha linha = leitura.porId(id).orElseThrow(ConsultaDeJogos::naoEncontrado);
        return new JogoCompleto(
                linha.id(),
                linha.data(),
                linha.local(),
                linha.origem(),
                linha.situacao(),
                linha.contaNasPartidas(),
                partidaAvulsa(calendario.calendario(), linha),
                leitura.presencas(id),
                new Totais(linha.presentes(), linha.faltas(), linha.reservas()),
                leitura.versaoAtual(id).orElse(null),
                leitura.versoesAnteriores(id));
    }

    /** Jogo no formato de CT-API-14 (resposta de abrir, editar e marcar). */
    @Transactional(readOnly = true)
    public JogoResumo resumo(long id) {
        Linha linha = leitura.porId(id).orElseThrow(ConsultaDeJogos::naoEncontrado);
        return new JogoResumo(
                linha.id(),
                linha.data(),
                linha.local(),
                linha.origem(),
                linha.situacao(),
                linha.contaNasPartidas(),
                partidaAvulsa(calendario.calendario(), linha));
    }

    public static ErroDeNegocio naoEncontrado() {
        return new ErroDeNegocio(404, "nao_encontrado", "Jogo não encontrado.");
    }

    private static boolean partidaAvulsa(CalendarioDeJogos dias, Linha linha) {
        return dias.partidaAvulsa(linha.data(), SISTEMA.equals(linha.origem()));
    }

    private static LocalDate data(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.strip());
        } catch (DateTimeParseException e) {
            throw filtroInvalido();
        }
    }

    private static String opcao(String texto, Set<String> aceitas) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        if (!aceitas.contains(texto)) {
            throw filtroInvalido();
        }
        return texto;
    }

    private static ErroDeNegocio filtroInvalido() {
        return new ErroDeNegocio(400, "filtro_invalido", "Filtro inválido.");
    }
}
