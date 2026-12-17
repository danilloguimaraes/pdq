package br.pdq;

import br.pdq.cli.Despacho;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Aplicação pdq: o mesmo jar roda o servidor ou um subcomando de linha de comando (ADR-01). */
@SpringBootApplication
public class PdqAplicacao {

    public static void main(String[] args) {
        int saida = Despacho.executar(args);
        if (saida != Despacho.SERVIDOR_EM_EXECUCAO) {
            System.exit(saida);
        }
    }
}
