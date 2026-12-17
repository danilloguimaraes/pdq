package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_03;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static br.pdq.integracao.extrato.ApoioExtrato.JAN_01;
import static br.pdq.integracao.extrato.ApoioExtrato.JAN_10;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-38 Prévia da conciliação (RN-51, RN-52, RN-53, CA-66 a CA-68, UC-10 E4, E5): calcula e não grava. */
class PreviaConciliacaoIT extends ExtratoIntegracaoBase {

    @Test
    void ctI077_previaCalculaPagamentosQuitacoesSobraEApelidosSemGravar() throws Exception {
        long carlos = apoio.avulso("Carlos");
        apoio.apelido(carlos, "CARLOS A SOUZA", "extrato");
        long alexsandro = apoio.jogador("Alexsandro", "avulso", carlos);
        long m1 = apoio.mensalista("M1");
        long m2 = apoio.mensalista("M2");
        long ze = apoio.avulso("Zé");
        long cobrancaCarlos = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long cobrancaAlexsandro = apoio.cobrancaAvulso(alexsandro, apoio.jogoDaCobranca(cobrancaCarlos), 2500, DEZ_10);
        long m1Dez = apoio.mensalidade(m1, DEZ_01, 12000, DEZ_10);
        long m1Jan = apoio.mensalidade(m1, JAN_01, 12000, JAN_10);
        long m2Dez = apoio.mensalidade(m2, DEZ_01, 12000, DEZ_10);
        long cobrancaZe = apoio.cobrancaAvulsoNoJogo(ze, DEZ_03, 2500);
        long id = enviarELer(
                "ct-i077",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Carlos A Souza", "50.00", "PIX RECEBIDO CARLOS")
                        .credito(DEZ_10, "M1", "240.00", "PIX RECEBIDO M1")
                        .credito(DEZ_10, "M2", "60.00", "PIX RECEBIDO M2")
                        .credito(DEZ_10, "Maria Souza", "30.00", "PIX RECEBIDO MARIA")
                        .credito(DEZ_10, "Loja Exemplo", "10.00", "ESTORNO LOJA")
                        .credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO"));
        MvcResult conferencia = conferenciaPronta(id);
        String chaveMaria = chaveDaNova(conferencia, "Maria Souza", 3000);
        String corpo = corpoConciliacao(
                conciliar(
                        chaveDaNova(conferencia, "Carlos A Souza", 5000),
                        carlos,
                        parte(cobrancaCarlos, 2500),
                        parte(cobrancaAlexsandro, 2500)),
                conciliar(chaveDaNova(conferencia, "M1", 24000), m1, parte(m1Dez, 12000), parte(m1Jan, 12000)),
                conciliar(chaveDaNova(conferencia, "M2", 6000), m2, parte(m2Dez, 6000)),
                conciliar(chaveMaria, ze, parte(cobrancaZe, 2500)),
                ignorar(chaveDaNova(conferencia, "Loja Exemplo", 1000), "não é do futebol"),
                pendente(chaveDaNova(conferencia, "Fulano", 2000)));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(id, corpo);

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.conciliadas"))).isEqualTo(4);
        assertThat(numero(ler(resposta, "$.ignoradas"))).isEqualTo(1);
        assertThat(numero(ler(resposta, "$.pendentes"))).isEqualTo(1);
        List<Map<String, Object>> pagamentos = ler(resposta, "$.pagamentos");
        assertThat(pagamentos).hasSize(6);
        assertThat(pagamentos)
                .extracting(p -> numero(p.get("valorCentavos")))
                .containsExactlyInAnyOrder(2500L, 2500L, 12000L, 12000L, 6000L, 2500L);
        assertThat(quantidade(ler(resposta, "$.cobrancasQueFicamPagas"))).isEqualTo(5);
        assertThat(quantidade(ler(resposta, "$.cobrancasComSaldo"))).isEqualTo(1);
        List<Map<String, Object>> naoDistribuidos = ler(resposta, "$.naoDistribuidos");
        assertThat(naoDistribuidos).hasSize(1);
        assertThat(String.valueOf(naoDistribuidos.get(0).get("chave"))).isEqualTo(chaveMaria);
        assertThat(numero(naoDistribuidos.get(0).get("valorCentavos"))).isEqualTo(500);
        List<Map<String, Object>> apelidosNovos = ler(resposta, "$.apelidosNovos");
        assertThat(apelidosNovos).hasSize(1);
        assertThat(apelidosNovos.get(0).get("texto")).isEqualTo("Maria Souza");
        assertThat(numero(((Map<?, ?>) apelidosNovos.get(0).get("jogador")).get("id")))
                .isEqualTo(ze);

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDaCobranca(cobrancaCarlos)).isEqualTo("aberta");
        assertThat(apoio.situacaoDaCobranca(m2Dez)).isEqualTo("aberta");
    }

    @Test
    void ctI078_errosDeRegraApontamAEntrada() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long rui = apoio.avulso("Rui");
        long aberta1 = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_03, 2500);
        long aberta2 = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long paga = apoio.cobrancaAvulsoNoJogo(carlos, ApoioExtrato.DEZ_05, 2500);
        apoio.pagamentoEmDinheiro(paga, 2500, ApoioExtrato.DEZ_05);
        long isenta = apoio.cobrancaIsenta(rui, DEZ_15);
        long id = enviarELer(
                "ct-i078",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Carlos", "25.00", "PIX VINTE E CINCO")
                        .credito(DEZ_10, "Carlos", "50.00", "PIX CINQUENTA"));
        MvcResult conferencia = conferenciaPronta(id);
        String de25 = chaveDaNova(conferencia, "Carlos", 2500);
        String de50 = chaveDaNova(conferencia, "Carlos", 5000);
        Map<String, Long> antes = apoio.contagens();

        conferirRecusa(
                id,
                corpoConciliacao(conciliar(de25, carlos, parte(aberta1, 2500), parte(aberta2, 2500))),
                de25,
                "soma_acima_da_entrada");
        conferirRecusa(
                id, corpoConciliacao(conciliar(de50, carlos, parte(aberta1, 3000))), de50, "parte_acima_do_saldo");
        conferirRecusa(id, corpoConciliacao(conciliar(de25, carlos, parte(aberta1, 0))), de25, "parte_invalida");
        conferirRecusa(id, corpoConciliacao(conciliar(de25, carlos, parte(paga, 2500))), de25, "cobranca_nao_aberta");
        conferirRecusa(id, corpoConciliacao(conciliar(de25, rui, parte(isenta, 2500))), de25, "cobranca_nao_aberta");
        conferirRecusa(id, corpoConciliacao(conciliar(de25, null, parte(aberta1, 2500))), de25, "sem_jogador_pagador");
        conferirRecusa(id, corpoConciliacao(conciliar(de25, carlos)), de25, "sem_partes");
        conferirRecusa(
                id,
                corpoConciliacao(conciliar("chave-que-nao-existe", carlos, parte(aberta1, 2500))),
                "chave-que-nao-existe",
                "chave_desconhecida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI078_leituraAusenteDa409() throws Exception {
        llm.falhar(500);
        long falhou = enviarPdf("ct-i078-falhou");
        conferirLeituraFalhou(falhou, "llm_indisponivel");
        String corpo = corpoConciliacao(pendente("qualquer"));

        conferirErro(previa(falhou, corpo), 409, "leitura_ausente");

        llm.limpar();
        llm.responderComAtraso(Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX"), 2000);
        long lendo = enviarPdf("ct-i078-lendo");
        Map<String, Long> antes = apoio.contagensDeNegocio();

        conferirErro(previa(lendo, corpo), 409, "leitura_ausente");

        assertThat(apoio.contagensDeNegocio()).isEqualTo(antes);
    }

    @Test
    void ctI078_entradaJaGravadaPorOutraConfirmacaoDa409() throws Exception {
        Leitura leitura = Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO");
        long primeiro = enviarELer("ct-i078-ja-gravada", leitura);
        long segundo = enviarELer("ct-i078-ja-gravada", leitura);
        String chavePrimeiro = chaveDaNova(conferenciaPronta(primeiro), "Fulano", 2000);
        String chaveSegundo = chaveDaNova(conferenciaPronta(segundo), "Fulano", 2000);
        conferirStatus(confirmar(primeiro, corpoConciliacao(pendente(chavePrimeiro))), 201);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(segundo, corpoConciliacao(pendente(chaveSegundo)));

        conferirErro(resposta, 409, "conciliacao_alterada");
        conferirItem(resposta, chaveSegundo, "entrada_ja_gravada");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI078_extratoInexistenteDa404() throws Exception {
        conferirErro(previa(999_999, corpoConciliacao(pendente("qualquer"))), 404, "nao_encontrado");
    }

    private void conferirRecusa(long extratoId, String corpo, String chave, String codigoDoItem) throws Exception {
        MvcResult resposta = previa(extratoId, corpo);
        conferirErro(resposta, 422, "conciliacao_invalida");
        conferirItem(resposta, chave, codigoDoItem);
    }
}
