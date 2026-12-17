package br.pdq.suporteaceitacao;

import br.pdq.PdqAplicacao;
import org.springframework.boot.SpringApplication;

/**
 * Aplicação de aceitação: a mesma aplicação de uso mais o relógio ajustável e as rotas {@code /__teste/*}.
 * Só existe neste artefato (pdq-aceitacao.jar), nunca no jar de uso.
 */
public final class PdqAceitacao {

    private PdqAceitacao() {}

    public static void main(String[] args) {
        SpringApplication aplicacao = new SpringApplication(PdqAplicacao.class);
        aplicacao.setAdditionalProfiles("aceitacao");
        aplicacao.run(args);
    }
}
