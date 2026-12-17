package br.pdq.cadastro.adaptador.persistencia;

import br.pdq.imagens.ImagemProcessada;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabela {@code local_foto} (ADR-11, INV-46). A ordem de adição é a ordem do id. A galeria é lida sem o
 * {@code bytea}; os bytes só saem pela foto pedida.
 */
@Repository
public class RepositorioDeFotosDeLocal {

    /** Foto gravada, sem os bytes. */
    public record Gravada(long id, String legenda, int largura, int altura) {}

    /** Bytes de uma versão da foto e o seu tipo ({@code image/jpeg} ou {@code image/png}). */
    public record Bytes(byte[] conteudo, String mime) {}

    /** Foto a gravar: legenda (ou nulo) e as versões derivadas. */
    public record Nova(String legenda, ImagemProcessada imagem) {}

    private final JdbcClient jdbc;

    public RepositorioDeFotosDeLocal(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Gravada> galeria(long localId) {
        return jdbc.sql("select id, legenda, largura, altura from local_foto where local_id = :local order by id")
                .param("local", localId)
                .query((rs, n) -> new Gravada(
                        rs.getLong("id"), rs.getString("legenda"), rs.getInt("largura"), rs.getInt("altura")))
                .list();
    }

    public long inserir(long localId, Nova foto) {
        ImagemProcessada imagem = foto.imagem();
        return jdbc.sql("""
                        insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime,
                                                largura, altura)
                        values (:local, :legenda, :exibicao, :exibicaoMime, :miniatura, :miniaturaMime, :largura,
                                :altura)
                        returning id
                        """)
                .param("local", localId)
                .param("legenda", foto.legenda())
                .param("exibicao", imagem.exibicao())
                .param("exibicaoMime", imagem.exibicaoMime())
                .param("miniatura", imagem.miniatura())
                .param("miniaturaMime", imagem.miniaturaMime())
                .param("largura", imagem.largura())
                .param("altura", imagem.altura())
                .query(Long.class)
                .single();
    }

    /** Apaga a linha da foto: exibição e miniatura juntas (RNF-18). Só se a foto for do local da rota. */
    public int remover(long localId, long fotoId) {
        return jdbc.sql("delete from local_foto where id = :foto and local_id = :local")
                .param("foto", fotoId)
                .param("local", localId)
                .update();
    }

    public Optional<Bytes> exibicao(long localId, long fotoId) {
        return jdbc.sql("select exibicao, exibicao_mime from local_foto where id = :foto and local_id = :local")
                .param("foto", fotoId)
                .param("local", localId)
                .query((rs, n) -> new Bytes(rs.getBytes("exibicao"), rs.getString("exibicao_mime")))
                .optional();
    }

    public Optional<Bytes> miniatura(long localId, long fotoId) {
        return jdbc.sql("select miniatura, miniatura_mime from local_foto where id = :foto and local_id = :local")
                .param("foto", fotoId)
                .param("local", localId)
                .query((rs, n) -> new Bytes(rs.getBytes("miniatura"), rs.getString("miniatura_mime")))
                .optional();
    }
}
