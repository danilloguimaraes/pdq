package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ListaIntegracaoBase.conferirErro;
import static br.pdq.integracao.lista.ListaIntegracaoBase.corpo;
import static br.pdq.integracao.lista.ListaIntegracaoBase.corpoLista;
import static br.pdq.integracao.lista.ListaIntegracaoBase.itemDe;
import static br.pdq.integracao.lista.ListaIntegracaoBase.ler;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Recusas comuns a CT-API-20 e CT-API-21 (CT-I045 e CT-I048): 422 {@code conferencia_invalida},
 * {@code sem_valor_avulso}, 409 {@code jogo_nao_aceita_lista}, {@code lista_alterada} e 404. Cada recusa confere que
 * nada foi gravado.
 */
final class RecusasDaConferencia {

    @FunctionalInterface
    interface Chamada {
        MvcResult chamar(long jogoId, String corpo) throws Exception;
    }

    private static final String TEXTO = "01 - A\n02 - B";

    private final ApoioLista apoio;
    private final long localId;
    private final Chamada chamada;

    RecusasDaConferencia(ApoioLista apoio, long localId, Chamada chamada) {
        this.apoio = apoio;
        this.localId = localId;
        this.chamada = chamada;
    }

    void itemSemJogador() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemDe("linha", 2, "Zé Novo", null, "presente", null));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 422, "conferencia_invalida");
        conferirItem(resposta, 1, "item_sem_jogador");
        conferirNadaGravado(antes, jogo);
    }

    void jogadorRepetido() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemDe("linha", 2, "Naaldi", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 422, "conferencia_invalida");
        conferirItem(resposta, 1, "jogador_repetido");
        conferirNadaGravado(antes, jogo);
    }

    void secaoSituacaoIncoerente() throws Exception {
        long a = apoio.avulso("A");
        long r = apoio.avulso("R");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemDe("reserva", null, "R", null, "presente", r));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 422, "conferencia_invalida");
        conferirItem(resposta, 1, "secao_situacao_incoerente");
        conferirNadaGravado(antes, jogo);
    }

    /** Sem configuração de avulso ou com avulso só depois da data do jogo (limite de RN-32). */
    void semValorAvulso(LocalDate avulsoDesde) throws Exception {
        apoio.apagarConfiguracoesDeAvulso();
        if (avulsoDesde != null) {
            apoio.configuracaoValor("avulso", 2500, null, avulsoDesde);
        }
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 422, "sem_valor_avulso");
        assertThat(corpo(resposta)).contains("2026-12-10");
        conferirNadaGravado(antes, jogo);
    }

    void jogoMigrado() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoMigrado(LocalDate.of(2025, 8, 21), localId);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 409, "jogo_nao_aceita_lista");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    /** {@code versaoAtualId} antigo: a versão informada já foi substituída. */
    void listaAlterada() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
        OffsetDateTime antesDeOntem = ListaIntegracaoBase.AGORA.minusDays(2).toOffsetDateTime();
        OffsetDateTime ontem = ListaIntegracaoBase.AGORA.minusDays(1).toOffsetDateTime();
        long antiga = apoio.versaoLista(jogo, "01 - A", antesDeOntem, ontem);
        apoio.conferir(jogo, "01 - A\n02 - B", ontem);
        apoio.presenca(jogo, a, "linha", 1, "A", "presente");
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();
        List<Map<String, Object>> versoesAntes = apoio.versoes(jogo);

        MvcResult resposta = chamada.chamar(jogo, corpoLista(TEXTO, antiga, itens));

        conferirErro(resposta, 409, "lista_alterada");
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.versoes(jogo)).isEqualTo(versoesAntes);
    }

    void jogoInexistente() throws Exception {
        long a = apoio.avulso("A");
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = chamada.chamar(999_999L, corpoLista(TEXTO, null, itens));

        conferirErro(resposta, 404, "nao_encontrado");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    private void conferirNadaGravado(Map<String, Long> antes, long jogo) {
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDoJogo(jogo)).isEqualTo("aberto");
    }

    /** {@code itens} do problem+json aponta o índice do item com o código. */
    private static void conferirItem(MvcResult resposta, int indice, String codigo) throws Exception {
        List<Map<String, Object>> itens = ler(resposta, "$.itens");
        assertThat(itens)
                .as("itens de %s", corpo(resposta))
                .anySatisfy(item -> {
                    assertThat(String.valueOf(item.get("ref"))).isEqualTo(String.valueOf(indice));
                    assertThat(item.get("codigo")).isEqualTo(codigo);
                });
    }
}
