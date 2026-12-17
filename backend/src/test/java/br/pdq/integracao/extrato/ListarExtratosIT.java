package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-33 Listar extratos (ADR-05, P-28): situação calculada e contagens de cada arquivo. */
class ListarExtratosIT extends ExtratoIntegracaoBase {

    @Test
    @SuppressWarnings("unchecked")
    void ctI069_situacaoEContagensDeCadaExtrato() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);

        // Leitura falhou.
        llm.falhar(500);
        long falhou = enviarPdf("ct-i069-falhou");
        conferirLeituraFalhou(falhou, "llm_indisponivel");

        // Lido e não confirmado.
        long naoConferido = enviarELer(
                "ct-i069-nao-conferido",
                Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_10, "Neto", "40.00", "PIX RECEBIDO NETO"));

        // Confirmado com uma entrada pendente.
        Leitura tresCreditos = Leitura.doPeriodo(DEZ_01, DEZ_15)
                .credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS")
                .credito(DEZ_10, "Loja Exemplo", "10.00", "ESTORNO LOJA")
                .credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO");
        long comPendentes = enviarELer("ct-i069-com-pendentes", tresCreditos);
        MvcResult conferencia = conferenciaPronta(comPendentes);
        conferirStatus(
                confirmar(
                        comPendentes,
                        corpoConciliacao(
                                conciliar(chaveDaNova(conferencia, "Carlos", 2500), carlos, parte(cobranca, 2500)),
                                ignorar(chaveDaNova(conferencia, "Loja Exemplo", 1000), "não é do futebol"),
                                pendente(chaveDaNova(conferencia, "Fulano", 2000)))),
                201);

        // Só saídas.
        long soSaidas = enviarELer(
                "ct-i069-so-saidas",
                Leitura.doPeriodo(DEZ_01, DEZ_15).debito(DEZ_10, "Fair Play", "300.00", "PAGAMENTO QUADRA"));

        // Só já importadas: o mesmo arquivo do extrato confirmado, enviado de novo.
        llm.responder(tresCreditos);
        long soJaImportadas = enviarPdf("ct-i069-com-pendentes");
        aguardarLeitura(soJaImportadas);

        // Em leitura: o WireMock atrasa a resposta.
        llm.responderComAtraso(Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX"), 2500);
        long lendo = enviarPdf("ct-i069-lendo");

        MvcResult resposta = listar("");

        conferirStatus(resposta, 200);
        assertThat(situacao(resposta, lendo)).isEqualTo("lendo");
        assertThat(situacao(resposta, falhou)).isEqualTo("leitura_falhou");
        assertThat(situacao(resposta, naoConferido)).isEqualTo("nao_conferido");
        assertThat(situacao(resposta, comPendentes)).isEqualTo("com_pendentes");
        assertThat(situacao(resposta, soSaidas)).isEqualTo("conciliado");
        assertThat(situacao(resposta, soJaImportadas)).isEqualTo("conciliado");

        Map<String, Object> linhaNaoConferido = linha(resposta, naoConferido);
        assertThat(linhaNaoConferido.get("nomeArquivo")).isEqualTo(ArquivosDeExtrato.Tipo.PDF.nome);
        assertThat(linhaNaoConferido.get("enviadoEm")).isNotNull();
        assertThat((Map<String, Object>) linhaNaoConferido.get("periodo"))
                .containsEntry("de", "2026-12-01")
                .containsEntry("ate", "2026-12-15");
        assertThat(contagens(resposta, naoConferido)).isEqualTo(List.of(1L, 0L, 0L, 0L));
        assertThat(contagens(resposta, comPendentes)).isEqualTo(List.of(0L, 1L, 1L, 1L));
        assertThat(contagens(resposta, soSaidas)).isEqualTo(List.of(0L, 0L, 0L, 0L));
        assertThat(contagens(resposta, soJaImportadas)).isEqualTo(List.of(0L, 0L, 0L, 0L));

        MvcResult soComPendentes = listar("?comPendentes=true");
        conferirStatus(soComPendentes, 200);
        List<Object> ids = ler(soComPendentes, "$[*].id");
        assertThat(ids).extracting(ExtratoIntegracaoBase::numero).containsExactly(comPendentes);
    }

    @Test
    void ctI069_filtroForaDoAceitoDa400() throws Exception {
        MvcResult resposta = listar("?comPendentes=sim");

        conferirErro(resposta, 400, "requisicao_invalida");
        List<Map<String, Object>> campos = ler(resposta, "$.campos");
        assertThat(campos).anySatisfy(campo -> {
            assertThat(campo.get("campo")).isEqualTo("comPendentes");
            assertThat(campo.get("codigo")).isEqualTo("formato_invalido");
        });
    }

    private static Map<String, Object> linha(MvcResult resposta, long extratoId) throws Exception {
        List<Map<String, Object>> linhas = ler(resposta, "$");
        return linhas.stream()
                .filter(l -> numero(l.get("id")) == extratoId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("extrato " + extratoId + " ausente da lista"));
    }

    private static String situacao(MvcResult resposta, long extratoId) throws Exception {
        return (String) linha(resposta, extratoId).get("situacao");
    }

    /** Contagens na ordem novas, conciliadas, ignoradas, pendentes. */
    private static List<Long> contagens(MvcResult resposta, long extratoId) throws Exception {
        Map<?, ?> contagens = (Map<?, ?>) linha(resposta, extratoId).get("contagens");
        return List.of(
                numero(contagens.get("novas")),
                numero(contagens.get("conciliadas")),
                numero(contagens.get("ignoradas")),
                numero(contagens.get("pendentes")));
    }
}
