package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-36 Ler de novo (UC-10 E2, CA-75, ADR-05): só vale sem leitura concluída e sem leitura em andamento. */
class LerDeNovoIT extends ExtratoIntegracaoBase {

    private static final Leitura UM_CREDITO = Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO");

    @Test
    void ctI074_leituraFalhaLidaDeNovoComOProvedorDeVolta() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i074-falhou");
        String sha = ApoioExtrato.sha256(conteudo);
        llm.cortarConexao();
        long id = idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, conteudo));
        conferirLeituraFalhou(id, "llm_indisponivel");
        llm.limpar();
        llm.responder(UM_CREDITO);

        MvcResult resposta = lerDeNovo(id);

        conferirStatus(resposta, 202);
        assertThat((String) ler(resposta, "$.situacao")).isEqualTo("lendo");
        assertThat(apoio.leiturasDoArquivo(sha)).hasSize(2);
        MvcResult conferencia = conferenciaPronta(id);
        assertThat(chavesDasNovas(conferencia, "Zé", 2500)).hasSize(1);
        assertThat(apoio.leiturasDoArquivo(sha))
                .extracting(l -> l.get("situacao"))
                .containsExactly("falhou", "concluida");
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }

    @Test
    void ctI074_leituraEmAndamentoDa409() throws Exception {
        llm.responderComAtraso(UM_CREDITO, 2000);
        long id = enviarPdf("ct-i074-lendo");

        conferirErro(lerDeNovo(id), 409, "leitura_em_andamento");

        conferenciaPronta(id);
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
    }

    @Test
    void ctI074_leituraConcluidaDa409SemChamarOProvedor() throws Exception {
        long id = enviarELer("ct-i074-concluida", UM_CREDITO);
        llm.esquecerChamadas();
        Map<String, Long> antes = apoio.contagens();

        conferirErro(lerDeNovo(id), 409, "leitura_concluida");

        Thread.sleep(300);
        assertThat(llm.quantidadeDeChamadas()).isZero();
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI074_extratoInexistenteDa404() throws Exception {
        conferirErro(lerDeNovo(999_999), 404, "nao_encontrado");
    }
}
