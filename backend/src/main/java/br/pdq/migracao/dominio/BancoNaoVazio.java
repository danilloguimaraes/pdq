package br.pdq.migracao.dominio;

/** UC-15 E1: o banco já tem jogador, jogo, presença ou local. A migração só roda em banco vazio. */
public class BancoNaoVazio extends RuntimeException {

    private final transient Ocupacao ocupacao;

    /** O que o banco já tem. Configuração de valor ou de dias de jogo não conta (ADR-09). */
    public record Ocupacao(long jogadores, long jogos, long presencas, long locais) {

        public boolean vazio() {
            return jogadores == 0 && jogos == 0 && presencas == 0 && locais == 0;
        }

        /** Texto de S-01 / S-03 banco não vazio (05-ux, Textos). */
        public String mensagem() {
            return "O banco já tem " + contagem(jogadores, "jogador", "jogadores") + ", "
                    + contagem(jogos, "jogo", "jogos") + ", " + contagem(presencas, "presença", "presenças") + " e "
                    + contagem(locais, "local", "locais") + ". A migração só roda em banco vazio. Nada foi gravado.";
        }

        private static String contagem(long n, String singular, String plural) {
            return n + " " + (n == 1 ? singular : plural);
        }
    }

    public BancoNaoVazio(Ocupacao ocupacao) {
        super(ocupacao.mensagem());
        this.ocupacao = ocupacao;
    }

    public Ocupacao ocupacao() {
        return ocupacao;
    }
}
