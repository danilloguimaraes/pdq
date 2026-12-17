package br.pdq.cadastro.adaptador.persistencia;

import br.pdq.imagens.ImagemProcessada;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabela {@code jogador_foto} (ADR-11, INV-43). Separado do repositório do jogador para que a lista e as consultas
 * nunca leiam o {@code bytea}. Guarda só as versões derivadas.
 */
@Repository
public class RepositorioDeFotosDeJogador {

    /** Bytes de uma versão da foto e o seu tipo ({@code image/jpeg} ou {@code image/png}). */
    public record Bytes(byte[] conteudo, String mime) {}

    /** Foto gravada, sem os bytes. */
    public record Gravada(long versao, int largura, int altura) {}

    private final JdbcClient jdbc;

    public RepositorioDeFotosDeJogador(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Remove a foto anterior (com a miniatura) e grava a nova; um id novo é uma versão nova (RN-77). */
    public Gravada substituir(long jogadorId, ImagemProcessada imagem) {
        remover(jogadorId);
        long versao = jdbc.sql("""
                        insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime,
                                                  largura, altura)
                        values (:jogador, :exibicao, :exibicaoMime, :miniatura, :miniaturaMime, :largura, :altura)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("exibicao", imagem.exibicao())
                .param("exibicaoMime", imagem.exibicaoMime())
                .param("miniatura", imagem.miniatura())
                .param("miniaturaMime", imagem.miniaturaMime())
                .param("largura", imagem.largura())
                .param("altura", imagem.altura())
                .query(Long.class)
                .single();
        return new Gravada(versao, imagem.largura(), imagem.altura());
    }

    /** Apaga a linha da foto: exibição e miniatura juntas (RNF-18). */
    public int remover(long jogadorId) {
        return jdbc.sql("delete from jogador_foto where jogador_id = :jogador")
                .param("jogador", jogadorId)
                .update();
    }

    public Optional<Bytes> exibicao(long jogadorId) {
        return jdbc.sql("select exibicao, exibicao_mime from jogador_foto where jogador_id = :jogador")
                .param("jogador", jogadorId)
                .query((rs, n) -> new Bytes(rs.getBytes("exibicao"), rs.getString("exibicao_mime")))
                .optional();
    }

    public Optional<Bytes> miniatura(long jogadorId) {
        return jdbc.sql("select miniatura, miniatura_mime from jogador_foto where jogador_id = :jogador")
                .param("jogador", jogadorId)
                .query((rs, n) -> new Bytes(rs.getBytes("miniatura"), rs.getString("miniatura_mime")))
                .optional();
    }
}
