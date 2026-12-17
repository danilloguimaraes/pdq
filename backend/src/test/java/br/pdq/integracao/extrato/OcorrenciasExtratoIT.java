package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_05;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.test.web.servlet.MvcResult;

/**
 * C-08 Ocorrências e possível repetição (RN-48, INV-33, RNF-10, ADR-06, CA-69 a CA-71): para cada identidade, só as
 * ocorrências que passam do número já gravado são novas. Cada arquivo tem conteúdo próprio e leitura própria no WireMock.
 */
class OcorrenciasExtratoIT extends ExtratoIntegracaoBase {

    /** Identidade X: Maria Souza, 2500, 2026-12-05, "PIX RECEBIDO". */
    private static Leitura comX(int vezes) {
        Leitura leitura = Leitura.doPeriodo(DEZ_01, DEZ_15);
        for (int i = 0; i < vezes; i++) {
            leitura.credito(DEZ_05, "Maria Souza", "25.00", "PIX RECEBIDO");
        }
        return leitura;
    }

    @Test
    void ctI097_ocorrenciasPorIdentidadeEntreArquivos() throws Exception {
        // Arquivo A: X duas vezes, confirmado.
        long a = enviarELer("ct-i097-a", comX(2));
        MvcResult conferenciaA = conferenciaPronta(a);
        List<String> chavesA = chavesDasNovas(conferenciaA, "Maria Souza", 2500);
        assertThat(chavesA).hasSize(2);
        conferirStatus(confirmar(a, corpoConciliacao(pendente(chavesA.get(0)), pendente(chavesA.get(1)))), 201);
        assertThat(apoio.entradas())
                .extracting(e -> numero(e.get("ocorrencia")))
                .containsExactlyInAnyOrder(1L, 2L);

        // Arquivo B: X uma vez → já importada.
        long b = enviarELer("ct-i097-b", comX(1));
        MvcResult conferenciaB = conferenciaPronta(b);
        assertThat((List<?>) ler(conferenciaB, "$.novas")).isEmpty();
        assertThat((List<?>) ler(conferenciaB, "$.jaImportadas")).hasSize(1);

        // Arquivo C: X três vezes → uma nova, com ocorrência 3.
        long c = enviarELer("ct-i097-c", comX(3));
        MvcResult conferenciaC = conferenciaPronta(c);
        List<String> chavesC = chavesDasNovas(conferenciaC, "Maria Souza", 2500);
        assertThat(chavesC).hasSize(1);
        assertThat((List<?>) ler(conferenciaC, "$.jaImportadas")).hasSize(2);
        conferirStatus(confirmar(c, corpoConciliacao(pendente(chavesC.get(0)))), 201);
        List<Map<String, Object>> entradas = apoio.entradas();
        assertThat(entradas).hasSize(3);
        assertThat(entradas)
                .extracting(e -> e.get("identidade_chave"))
                .containsOnly(entradas.get(0).get("identidade_chave"));
        assertThat(entradas).extracting(e -> numero(e.get("ocorrencia"))).containsExactlyInAnyOrder(1L, 2L, 3L);
        assertThat(apoio.identidadesRepetidas()).isZero();
    }

    @Test
    void ctI097_possivelRepeticaoAvisaSemBloquear() throws Exception {
        long ze = apoio.avulso("Zé");
        long cobranca = apoio.cobrancaAvulsoNoJogo(ze, DEZ_05, 2500);
        long a = enviarELer("ct-i097-repeticao-a", comX(1));
        conferirStatus(
                confirmar(a, corpoConciliacao(pendente(chaveDaNova(conferenciaPronta(a), "Maria Souza", 2500)))), 201);

        // Arquivo D: mesma data e valor, pagador semelhante, descrição diferente; e outra com valor diferente.
        long d = enviarELer(
                "ct-i097-repeticao-d",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_05, "Maria S.", "25.00", "PIX MARIA S")
                        .credito(DEZ_05, "Maria Souza", "30.00", "PIX OUTRO VALOR"));
        MvcResult conferenciaD = conferenciaPronta(d);
        String parecida = chaveDaNova(conferenciaD, "Maria S.", 2500);
        String outroValor = chaveDaNova(conferenciaD, "Maria Souza", 3000);

        assertThat(nova(conferenciaD, parecida).get("possivelRepeticao")).isEqualTo(true);
        assertThat(nova(conferenciaD, outroValor).get("possivelRepeticao")).isEqualTo(false);

        MvcResult confirmacao =
                confirmar(d, corpoConciliacao(conciliar(parecida, ze, parte(cobranca, 2500)), pendente(outroValor)));
        conferirStatus(confirmacao, 201);
        assertThat(apoio.situacaoDaCobranca(cobranca)).isEqualTo("paga");
    }

    @Test
    void ctI097_insertDiretoRepetindoIdentidadeEOcorrenciaViolaUnique() throws Exception {
        long a = enviarELer("ct-i097-unique", comX(1));
        conferirStatus(
                confirmar(a, corpoConciliacao(pendente(chaveDaNova(conferenciaPronta(a), "Maria Souza", 2500)))), 201);
        Map<String, Object> gravada = apoio.entradas().get(0);

        assertThatThrownBy(() -> apoio.inserirEntrada(
                        a,
                        0,
                        DEZ_05,
                        "Maria Souza",
                        2500,
                        "PIX RECEBIDO",
                        (String) gravada.get("identidade_chave"),
                        ((Number) gravada.get("ocorrencia")).intValue()))
                .isInstanceOf(DataAccessException.class);
        assertThat(apoio.quantidade("extrato_entrada")).isEqualTo(1);
    }
}
