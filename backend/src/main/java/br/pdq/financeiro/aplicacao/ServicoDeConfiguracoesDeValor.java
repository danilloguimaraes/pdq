package br.pdq.financeiro.aplicacao;

import br.pdq.comum.Vigencia;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeConfiguracoesDeValor;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeConfiguracoesDeValor.Gravada;
import br.pdq.financeiro.dominio.ConfiguracaoDeValor;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Configurações de valor do UC-07 (C-06, CT-API-22): listar, criar, corrigir e excluir mensalidade e avulso (RN-31 a
 * RN-34). Configuração usada por cobrança não muda nem sai (RN-34); mesmo tipo e mesma data não se repetem (RN-33).
 */
@Service
public class ServicoDeConfiguracoesDeValor {

    public static final String VIGENCIA_REPETIDA = "vigencia_repetida";
    public static final String CONFIGURACAO_EM_USO = "configuracao_em_uso";

    /** Item da lista de CT-API-22. {@code diaVencimento} só na mensalidade; {@code vigente} = vigente hoje. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            long id,
            LocalDate vigenteDesde,
            long valorCentavos,
            Integer diaVencimento,
            boolean vigente,
            boolean emUso) {}

    /** Resposta de {@code GET /api/configuracoes-valor}. */
    public record Configuracoes(List<Item> mensalidade, List<Item> avulso) {}

    private final RepositorioDeConfiguracoesDeValor repositorio;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ServicoDeConfiguracoesDeValor(
            RepositorioDeConfiguracoesDeValor repositorio, TransactionTemplate transacao, Clock relogio) {
        this.repositorio = repositorio;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** CT-API-22 GET: por tipo e por "vigente desde", com a vigente hoje (RN-32) e o uso por cobrança (RN-34). */
    public Configuracoes listar() {
        List<Gravada> todas = repositorio.todas();
        return new Configuracoes(
                itens(todas, ConfiguracaoDeValor.MENSALIDADE), itens(todas, ConfiguracaoDeValor.AVULSO));
    }

    /** CT-API-22 POST (UC-07 passos 3 e 4). */
    public Item criar(String tipo, LocalDate vigenteDesde, Long valorCentavos, Integer diaVencimento) {
        ConfiguracaoDeValor configuracao = valida(tipo, vigenteDesde, valorCentavos, diaVencimento);
        long id = gravar(() -> repositorio.inserir(configuracao));
        return item(id);
    }

    /** CT-API-22 PUT (UC-07 A1): só configuração sem cobrança (RN-34, E3). */
    public Item alterar(long id, String tipo, LocalDate vigenteDesde, Long valorCentavos, Integer diaVencimento) {
        ConfiguracaoDeValor configuracao = valida(tipo, vigenteDesde, valorCentavos, diaVencimento);
        gravar(() -> {
            exigirLivre(id);
            return repositorio.alterar(id, configuracao);
        });
        return item(id);
    }

    /** CT-API-22 DELETE (UC-07 A1): só configuração sem cobrança (RN-34, E3). */
    public void excluir(long id) {
        try {
            gravar(() -> {
                exigirLivre(id);
                return repositorio.excluir(id);
            });
        } catch (DataIntegrityViolationException e) {
            throw emUso();
        }
    }

    private void exigirLivre(long id) {
        Gravada gravada = repositorio.travar(id).orElseThrow(ServicoDeConfiguracoesDeValor::naoEncontrada);
        if (gravada.emUso()) {
            throw emUso();
        }
    }

    private <T> T gravar(Supplier<T> gravacao) {
        try {
            return transacao.execute(status -> gravacao.get());
        } catch (DuplicateKeyException e) {
            throw new ErroDeNegocio(
                    409, VIGENCIA_REPETIDA, "Já existe configuração deste tipo com a mesma data de vigência.");
        }
    }

    private Item item(long id) {
        Configuracoes configuracoes = listar();
        return Stream.concat(configuracoes.mensalidade().stream(), configuracoes.avulso().stream())
                .filter(i -> i.id() == id)
                .findFirst()
                .orElseThrow(ServicoDeConfiguracoesDeValor::naoEncontrada);
    }

    private List<Item> itens(List<Gravada> todas, String tipo) {
        List<Gravada> doTipo = todas.stream().filter(c -> c.tipo().equals(tipo)).toList();
        Optional<Gravada> vigente = Vigencia.naData(doTipo, Gravada::vigenteDesde, LocalDate.now(relogio));
        return doTipo.stream()
                .map(c -> new Item(
                        c.id(),
                        c.vigenteDesde(),
                        c.valorCentavos(),
                        c.diaVencimento(),
                        vigente.map(v -> v.id() == c.id()).orElse(false),
                        c.emUso()))
                .toList();
    }

    private static ConfiguracaoDeValor valida(
            String tipo, LocalDate vigenteDesde, Long valorCentavos, Integer diaVencimento) {
        try {
            return ConfiguracaoDeValor.dosDados(tipo, vigenteDesde, valorCentavos, diaVencimento);
        } catch (ConfiguracaoDeValor.Invalida e) {
            throw new ErroDeNegocio(
                    422,
                    e.codigo(),
                    "Corrija os campos marcados. Nada foi salvo.",
                    e.falhas().stream()
                            .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                            .toList(),
                    Map.of());
        }
    }

    private static ErroDeNegocio emUso() {
        return new ErroDeNegocio(
                409, CONFIGURACAO_EM_USO, "Já usada em cobranças. Para mudar o valor, crie uma nova vigência.");
    }

    private static ErroDeNegocio naoEncontrada() {
        return new ErroDeNegocio(404, "nao_encontrado", "Configuração não encontrada.");
    }
}
