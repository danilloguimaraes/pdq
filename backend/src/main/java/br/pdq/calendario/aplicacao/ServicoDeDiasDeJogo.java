package br.pdq.calendario.aplicacao;

import br.pdq.calendario.adaptador.persistencia.RepositorioDeDiasDeJogo;
import br.pdq.calendario.aplicacao.ConsultaDeCalendario.DiasDeJogoNaLista;
import br.pdq.calendario.dominio.DiasDeJogo;
import br.pdq.calendario.dominio.DiasDeJogoInvalidos;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cadastro, correção e exclusão de dias de jogo (UC-07 passo 3, A2; CT-API-52). Correção e exclusão são livres, com
 * efeito imediato no N de partidas e na partida avulsa, porque nada calculado é gravado (RN-75, INV-24). Mesma data
 * não se repete (INV-23).
 */
@Service
public class ServicoDeDiasDeJogo {

    public static final String VIGENCIA_REPETIDA = "vigencia_repetida";

    private final RepositorioDeDiasDeJogo repositorio;
    private final ConsultaDeCalendario consulta;
    private final TransactionTemplate transacao;

    public ServicoDeDiasDeJogo(
            RepositorioDeDiasDeJogo repositorio, ConsultaDeCalendario consulta, TransactionTemplate transacao) {
        this.repositorio = repositorio;
        this.consulta = consulta;
        this.transacao = transacao;
    }

    /** CT-API-52 POST. */
    public DiasDeJogoNaLista criar(LocalDate vigenteDesde, List<String> dias) {
        DiasDeJogo configuracao = valida(0, vigenteDesde, dias);
        long id = gravar(() -> repositorio.inserir(configuracao));
        return naLista(id);
    }

    /** CT-API-52 PUT (A2): livre, mesmo com mensalidades geradas no período. */
    public DiasDeJogoNaLista alterar(long id, LocalDate vigenteDesde, List<String> dias) {
        DiasDeJogo configuracao = valida(id, vigenteDesde, dias);
        if (gravar(() -> repositorio.alterar(configuracao)) == 0) {
            throw naoEncontrada();
        }
        return naLista(id);
    }

    /** CT-API-52 DELETE (A2): as datas passam a seguir a configuração anterior, se houver. */
    public void excluir(long id) {
        if (gravar(() -> repositorio.excluir(id)) == 0) {
            throw naoEncontrada();
        }
    }

    private DiasDeJogoNaLista naLista(long id) {
        return consulta.listar().stream()
                .filter(c -> c.id() == id)
                .findFirst()
                .orElseThrow(ServicoDeDiasDeJogo::naoEncontrada);
    }

    private <T> T gravar(Supplier<T> gravacao) {
        try {
            return transacao.execute(status -> gravacao.get());
        } catch (DuplicateKeyException e) {
            throw new ErroDeNegocio(409, VIGENCIA_REPETIDA, "Já existem dias de jogo com a mesma data de vigência.");
        }
    }

    private static DiasDeJogo valida(long id, LocalDate vigenteDesde, List<String> dias) {
        try {
            return DiasDeJogo.dosNomes(id, vigenteDesde, dias);
        } catch (DiasDeJogoInvalidos e) {
            throw new ErroDeNegocio(
                    422,
                    e.codigo(),
                    "Corrija os campos marcados. Nada foi salvo.",
                    List.of(new Problema.Campo(e.campo(), e.codigo())),
                    Map.of());
        }
    }

    private static ErroDeNegocio naoEncontrada() {
        return new ErroDeNegocio(404, "nao_encontrado", "Configuração de dias de jogo não encontrada.");
    }
}
