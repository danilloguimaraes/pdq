package br.pdq.migracao.aplicacao;

import br.pdq.comum.ChaveDeNome;
import br.pdq.migracao.adaptador.persistencia.RepositorioDaMigracao;
import br.pdq.migracao.adaptador.persistencia.RepositorioDaMigracao.Resumo;
import br.pdq.migracao.dominio.BancoNaoVazio;
import br.pdq.migracao.dominio.BancoNaoVazio.Ocupacao;
import br.pdq.migracao.dominio.Conferencia;
import br.pdq.migracao.dominio.ExportacaoDoHistorico;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.ColunaDeData;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.Marca;
import br.pdq.migracao.dominio.ValidacaoDaRevisao.JogadorRevisado;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-15 (C-13): confere o banco vazio (E1) e carrega a aba numa transação só (RN-69). Não cria cobrança, pagamento nem
 * configuração de dias de jogo (RN-66, INV-41).
 */
@Service
public class ServicoDeMigracao {

    private final RepositorioDaMigracao repositorio;

    public ServicoDeMigracao(RepositorioDaMigracao repositorio) {
        this.repositorio = repositorio;
    }

    /** Recusa com {@link BancoNaoVazio} se o banco já tem jogador, jogo, presença ou local. */
    @Transactional(readOnly = true)
    public void exigirBancoVazio() {
        Ocupacao ocupacao = repositorio.ocupacao();
        if (!ocupacao.vazio()) {
            throw new BancoNaoVazio(ocupacao);
        }
    }

    /**
     * Grava locais, jogadores (com o texto original como apelido de origem migração), jogos migrados e presenças. Tudo
     * ou nada.
     *
     * @param jogadores a revisão validada, um por linha de jogador da aba
     */
    @Transactional
    public Resumo carregar(ExportacaoDoHistorico exportacao, List<JogadorRevisado> jogadores) {
        repositorio.travarTabelasDaCarga();
        Ocupacao ocupacao = repositorio.ocupacao();
        if (!ocupacao.vazio()) {
            throw new BancoNaoVazio(ocupacao);
        }

        // Locais: um por chave de nome (RN-65, RN-09), com a grafia mais usada nas colunas que viram jogo.
        List<ColunaDeData> colunas = exportacao.colunas();
        Map<String, Map<String, Integer>> grafias = new LinkedHashMap<>();
        for (int c = 0; c < colunas.size(); c++) {
            if (exportacao.viraJogo(c)) {
                String local = colunas.get(c).local();
                grafias.computeIfAbsent(ChaveDeNome.de(local), k -> new LinkedHashMap<>())
                        .merge(local, 1, Integer::sum);
            }
        }
        Map<String, Long> localPorChave = new HashMap<>();
        for (Map.Entry<String, Map<String, Integer>> e : grafias.entrySet()) {
            String nome = maisUsada(e.getValue());
            localPorChave.put(e.getKey(), repositorio.inserirLocal(nome, e.getKey()));
        }

        // Jogadores, todos avulsos e ativos (RN-67), com a origem da revisão, e o primeiro apelido.
        Map<Integer, Long> jogadorDaLinha = new HashMap<>();
        for (JogadorRevisado jogador : jogadores) {
            long id = repositorio.inserirJogador(
                    jogador.nome(), ChaveDeNome.de(jogador.nome()), jogador.posicaoPadrao(), jogador.origem());
            jogadorDaLinha.put(jogador.daAba().linha(), id);
            String texto = jogador.daAba().texto();
            repositorio.inserirApelido(id, texto, ChaveDeNome.de(texto));
        }
        for (JogadorRevisado jogador : jogadores) {
            if (jogador.convidanteLinha() != null) {
                repositorio.definirConvidante(
                        jogadorDaLinha.get(jogador.daAba().linha()), jogadorDaLinha.get(jogador.convidanteLinha()));
            }
        }

        // Jogos (só colunas com marca, RN-66) e presenças (RN-65, RN-68).
        for (int c = 0; c < colunas.size(); c++) {
            if (!exportacao.viraJogo(c)) {
                continue;
            }
            ColunaDeData coluna = colunas.get(c);
            long jogoId = repositorio.inserirJogo(coluna.data(), localPorChave.get(ChaveDeNome.de(coluna.local())));
            for (JogadorRevisado jogador : jogadores) {
                Marca marca = jogador.daAba().marca(c);
                if (marca != Marca.NENHUMA) {
                    repositorio.inserirPresenca(
                            jogoId,
                            jogadorDaLinha.get(jogador.daAba().linha()),
                            marca == Marca.PRESENTE ? "presente" : "falta");
                }
            }
        }
        return repositorio.resumo();
    }

    /** Conferência da migração (UC-16, CT-CLI-04). Só lê (RN-72). */
    @Transactional(readOnly = true)
    public Conferencia.Resultado conferir(ExportacaoDoHistorico exportacao) {
        return Conferencia.conferir(exportacao, repositorio.paraConferencia());
    }

    private static String maisUsada(Map<String, Integer> grafias) {
        List<Map.Entry<String, Integer>> ordem = new ArrayList<>(grafias.entrySet());
        Map.Entry<String, Integer> melhor = ordem.get(0);
        for (Map.Entry<String, Integer> e : ordem) {
            if (e.getValue() > melhor.getValue()) {
                melhor = e;
            }
        }
        return melhor.getKey();
    }
}
