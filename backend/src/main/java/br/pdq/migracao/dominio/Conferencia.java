package br.pdq.migracao.dominio;

import br.pdq.comum.ChaveDeNome;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.ColunaDeData;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.Marca;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Conferência da migração (UC-16; RN-70, RN-71): compara as marcas X e F da aba com as presenças e faltas dos jogos de
 * origem migração. Jogos do sistema não entram. Só lê.
 *
 * <p>O jogador da aba é achado no banco pelo apelido de origem migração com o texto da coluna JOGADORES (RN-67); textos
 * repetidos casam na ordem da linha e do id.
 */
public final class Conferencia {

    /** Jogador do banco com o primeiro apelido de origem migração. */
    public record JogadorMigrado(long id, String nome, String textoDoApelido) {}

    public record JogoMigrado(long id, LocalDate data) {}

    /** Presença em jogo migrado: {@code presente} ou {@code falta}. */
    public record PresencaMigrada(long jogoId, long jogadorId, String situacao) {}

    /**
     * O que o banco tem da migração.
     *
     * @param nomesDeOutrosJogadores nome de quem tem presença em jogo migrado sem ser jogador migrado
     */
    public record Banco(
            List<JogadorMigrado> jogadores,
            List<JogoMigrado> jogos,
            List<PresencaMigrada> presencas,
            Map<Long, String> nomesDeOutrosJogadores) {}

    public record Totais(long jogadores, long jogos, long presencas, long faltas) {}

    public record Resultado(Totais aba, Totais banco, List<String> divergencias) {

        public boolean confere() {
            return divergencias.isEmpty() && aba.equals(banco);
        }
    }

    private Conferencia() {}

    public static Resultado conferir(ExportacaoDoHistorico exportacao, Banco banco) {
        List<String> divergencias = new ArrayList<>();

        // Jogadores da aba ↔ banco, pelo apelido de migração.
        Map<String, Deque<JogadorMigrado>> porTexto = new HashMap<>();
        for (JogadorMigrado jogador : banco.jogadores()) {
            porTexto.computeIfAbsent(ChaveDeNome.de(jogador.textoDoApelido()), k -> new ArrayDeque<>())
                    .add(jogador);
        }
        Map<Integer, JogadorMigrado> daLinha = new LinkedHashMap<>();
        for (LinhaDeJogador linha : exportacao.jogadores()) {
            Deque<JogadorMigrado> candidatos = porTexto.get(ChaveDeNome.de(linha.texto()));
            JogadorMigrado jogador = candidatos == null ? null : candidatos.poll();
            if (jogador == null) {
                divergencias.add(
                        "Jogador " + linha.texto() + " (linha " + linha.linha() + "): jogador faltando no banco.");
            } else {
                daLinha.put(linha.linha(), jogador);
            }
        }
        Set<Long> ligados = new HashSet<>();
        daLinha.values().forEach(j -> ligados.add(j.id()));
        for (JogadorMigrado jogador : banco.jogadores()) {
            if (!ligados.contains(jogador.id())) {
                divergencias.add("Jogador " + jogador.nome() + ": jogador a mais no banco.");
            }
        }

        // Jogos: colunas com marca ↔ jogos migrados, por data.
        Map<LocalDate, Integer> colunaPorData = new TreeMap<>();
        List<ColunaDeData> colunas = exportacao.colunas();
        for (int c = 0; c < colunas.size(); c++) {
            if (exportacao.viraJogo(c)) {
                colunaPorData.put(colunas.get(c).data(), c);
            }
        }
        Map<LocalDate, List<Long>> jogosPorData = new TreeMap<>();
        Map<Long, LocalDate> dataDoJogo = new HashMap<>();
        for (JogoMigrado jogo : banco.jogos()) {
            jogosPorData.computeIfAbsent(jogo.data(), d -> new ArrayList<>()).add(jogo.id());
            dataDoJogo.put(jogo.id(), jogo.data());
        }
        Set<LocalDate> datas = new TreeSet<>(colunaPorData.keySet());
        datas.addAll(jogosPorData.keySet());
        Set<LocalDate> datasNosDois = new TreeSet<>();
        for (LocalDate data : datas) {
            int naAba = colunaPorData.containsKey(data) ? 1 : 0;
            int noBanco = jogosPorData.getOrDefault(data, List.of()).size();
            if (noBanco > naAba) {
                divergencias.add("Jogo de " + formatar(data) + ": jogo a mais no banco.");
            } else if (naAba > noBanco) {
                divergencias.add("Jogo de " + formatar(data) + ": jogo faltando no banco.");
            }
            if (naAba > 0 && noBanco > 0) {
                datasNosDois.add(data);
            }
        }

        // Presenças e faltas no banco, por jogador e data.
        Map<Long, Map<LocalDate, int[]>> noBanco = new HashMap<>();
        long presencasNoBanco = 0;
        long faltasNoBanco = 0;
        for (PresencaMigrada presenca : banco.presencas()) {
            LocalDate data = dataDoJogo.get(presenca.jogoId());
            if (data == null) {
                continue;
            }
            int[] contagem = noBanco.computeIfAbsent(presenca.jogadorId(), j -> new HashMap<>())
                    .computeIfAbsent(data, d -> new int[2]);
            if (presenca.situacao().equals("presente")) {
                contagem[0]++;
                presencasNoBanco++;
            } else if (presenca.situacao().equals("falta")) {
                contagem[1]++;
                faltasNoBanco++;
            }
        }

        // Por jogador e data presente nos dois lados (RN-71).
        for (LinhaDeJogador linha : exportacao.jogadores()) {
            JogadorMigrado jogador = daLinha.get(linha.linha());
            Map<LocalDate, int[]> doJogador = jogador == null ? Map.of() : noBanco.getOrDefault(jogador.id(), Map.of());
            String quem =
                    "Jogador " + (jogador == null ? linha.texto() : jogador.nome()) + " (linha " + linha.linha() + ")";
            for (LocalDate data : datasNosDois) {
                Marca marca = linha.marca(colunaPorData.get(data));
                int[] banco0 = doJogador.getOrDefault(data, new int[2]);
                comparar(divergencias, quem, data, "presenças", marca == Marca.PRESENTE ? 1 : 0, banco0[0]);
                comparar(divergencias, quem, data, "faltas", marca == Marca.FALTA ? 1 : 0, banco0[1]);
            }
        }
        // Presenças em jogo migrado de quem não é jogador da aba.
        Set<Long> daAba = new HashSet<>();
        daLinha.values().forEach(j -> daAba.add(j.id()));
        Map<Long, String> nomes = new HashMap<>(banco.nomesDeOutrosJogadores());
        banco.jogadores().forEach(j -> nomes.put(j.id(), j.nome()));
        for (Map.Entry<Long, Map<LocalDate, int[]>> e : new TreeMap<>(noBanco).entrySet()) {
            if (daAba.contains(e.getKey())) {
                continue;
            }
            String quem = "Jogador " + nomes.getOrDefault(e.getKey(), "#" + e.getKey());
            for (Map.Entry<LocalDate, int[]> d : new TreeMap<>(e.getValue()).entrySet()) {
                comparar(divergencias, quem, d.getKey(), "presenças", 0, d.getValue()[0]);
                comparar(divergencias, quem, d.getKey(), "faltas", 0, d.getValue()[1]);
            }
        }

        Totais aba = new Totais(
                exportacao.jogadores().size(),
                exportacao.colunasComMarca(),
                exportacao.contar(Marca.PRESENTE),
                exportacao.contar(Marca.FALTA));
        Totais totaisDoBanco =
                new Totais(banco.jogadores().size(), banco.jogos().size(), presencasNoBanco, faltasNoBanco);
        return new Resultado(aba, totaisDoBanco, divergencias);
    }

    private static void comparar(
            List<String> divergencias, String quem, LocalDate data, String o, int naAba, int noBanco) {
        if (naAba != noBanco) {
            divergencias.add(
                    quem + ", jogo de " + formatar(data) + ": " + o + " aba " + naAba + ", banco " + noBanco + ".");
        }
    }

    private static String formatar(LocalDate data) {
        return data.format(ExportacaoDoHistorico.DATA);
    }

    /**
     * Relatório S-04 (ADR-09), em texto.
     *
     * @param exportacao caminho da exportação, como informado
     */
    public static String relatorio(String exportacao, String sha256, Resultado resultado) {
        StringBuilder r = new StringBuilder();
        r.append("CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO\n");
        r.append("Exportação: ")
                .append(exportacao)
                .append("  SHA-256: ")
                .append(sha256)
                .append('\n');
        r.append("Resultado: ")
                .append(resultado.confere() ? "CONFERE" : "DIVERGE")
                .append("\n\n");
        r.append(String.format("%-14s%8s%10s%n", "Totais", "Aba", "Banco"));
        linha(r, "Jogadores", resultado.aba().jogadores(), resultado.banco().jogadores());
        linha(r, "Jogos", resultado.aba().jogos(), resultado.banco().jogos());
        linha(r, "Presenças", resultado.aba().presencas(), resultado.banco().presencas());
        linha(r, "Faltas", resultado.aba().faltas(), resultado.banco().faltas());
        if (!resultado.confere()) {
            r.append("\nDivergências\n");
            if (resultado.divergencias().isEmpty()) {
                r.append("Totais diferentes entre a aba e o banco.\n");
            }
            for (String divergencia : resultado.divergencias()) {
                r.append(divergencia).append('\n');
            }
        }
        return r.toString().replace("\r\n", "\n");
    }

    private static void linha(StringBuilder r, String rotulo, long aba, long banco) {
        r.append(String.format("%-14s%8d%10d%n", rotulo, aba, banco));
    }
}
