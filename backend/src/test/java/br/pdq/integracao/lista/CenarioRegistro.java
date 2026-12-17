package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ListaIntegracaoBase.itemDe;
import static br.pdq.integracao.lista.ListaIntegracaoBase.itemNovo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cenário de registro de CT-I043 e CT-I046: itens de CT-A033 (A, B, C, G e R) mais Goleirão, "Caio" cadastrado como
 * Caio Martins, "Zé Novo" cadastrado com o mesmo nome, "*NAALDI* 🔥" ligado a Naaldi, "Alemão" ligado a Carlos,
 * "Patrick" trocado para Zé, "Neto" trocado para Ernesto Lima e "Bruno" ligado a Bruno Silva (que tem o apelido
 * "Bruno"). Jogo aberto de 2026-12-10, avulso 2500 desde 2026-12-01, nenhum benefício.
 */
final class CenarioRegistro {

    static final String TEXTO = """
            PDQ 10/12 quinta 20h
            Goleiro: G
            01 - A chega 20h
            02 - B
            03 - C
            04 - Goleirão
            05 - Caio
            06 - Zé Novo
            07 - *NAALDI* 🔥
            08 - Neto
            Reservas
            • R
            • Alemão
            • Patrick
            • Bruno
            PIX: pdq.pix@exemplo.com
            """;

    final long jogo;
    final long a;
    final long b;
    final long c;
    final long g;
    final long r;
    final long goleirao;
    final long naaldi;
    final long carlos;
    final long patrick;
    final long ze;
    final long neto;
    final long ernestoLima;
    final long brunoSilva;

    CenarioRegistro(ApoioLista apoio, long localId) {
        a = apoio.avulso("A");
        b = apoio.avulso("B");
        c = apoio.mensalista("C");
        g = apoio.avulso("G");
        r = apoio.avulso("R");
        goleirao = apoio.jogador("Goleirão", "avulso", "goleiro", true);
        naaldi = apoio.avulso("Naaldi");
        carlos = apoio.avulso("Carlos");
        patrick = apoio.avulso("Patrick");
        ze = apoio.avulso("Zé");
        neto = apoio.avulso("Neto");
        ernestoLima = apoio.avulso("Ernesto Lima");
        brunoSilva = apoio.avulso("Bruno Silva");
        apoio.apelido(brunoSilva, "Bruno", "cadastro");
        jogo = apoio.jogoAberto(ApoioLista.DEZ_10, localId);
    }

    List<Map<String, Object>> itens() {
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("goleiro_fixo", null, "G", null, "presente", g));
        itens.add(itemDe("linha", 1, "A", "chega 20h", "presente", a));
        itens.add(itemDe("linha", 2, "B", null, "falta", b));
        itens.add(itemDe("linha", 3, "C", null, "presente", c));
        itens.add(itemDe("linha", 4, "Goleirão", null, "presente", goleirao));
        itens.add(itemNovo("linha", 5, "Caio", "presente", "Caio Martins", "linha", null));
        itens.add(itemNovo("linha", 6, "Zé Novo", "presente", "Zé Novo", "linha", null));
        itens.add(itemDe("linha", 7, "*NAALDI* 🔥", null, "presente", naaldi));
        itens.add(itemDe("linha", 8, "Neto", null, "presente", ernestoLima));
        itens.add(itemDe("reserva", null, "R", null, "reserva", r));
        itens.add(itemDe("reserva", null, "Alemão", null, "reserva", carlos));
        itens.add(itemDe("reserva", null, "Patrick", null, "reserva", ze));
        itens.add(itemDe("reserva", null, "Bruno", null, "reserva", brunoSilva));
        return itens;
    }

    String corpo() {
        return ListaIntegracaoBase.corpoLista(TEXTO, null, itens());
    }
}
