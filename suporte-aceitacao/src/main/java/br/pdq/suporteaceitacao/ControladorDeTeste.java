package br.pdq.suporteaceitacao;

import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.config.SessaoWeb;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas de apoio da aceitação (ADR-10). Ficam fora do catálogo de rotas e só existem no pdq-aceitacao.jar.
 *
 * <ul>
 *   <li>{@code GET|PUT /__teste/relogio} {@code {agora}}: lê ou ajusta o relógio da aplicação (ISO 8601 com fuso).
 *   <li>{@code POST /__teste/usuarios} {@code {email, nome, papeis, ativo}}: cria usuário com papéis.
 *   <li>{@code POST /__teste/entrar} {@code {email}}: abre a sessão do usuário no navegador que chama.
 *   <li>{@code POST /__teste/banco/limpar}: apaga os dados de todas as tabelas e reinicia as chaves.
 * </ul>
 */
@RestController
@RequestMapping("/__teste")
class ControladorDeTeste {

    record Relogio(OffsetDateTime agora) {}

    record NovoUsuario(String email, String nome, List<String> papeis, Boolean ativo) {}

    record PedidoDeEntrada(String email) {}

    private final RelogioAjustavel relogio;
    private final JdbcClient jdbc;
    private final SessaoWeb sessaoWeb;
    private final ServicoDeUsuarios usuarios;

    ControladorDeTeste(RelogioAjustavel relogio, JdbcClient jdbc, SessaoWeb sessaoWeb, ServicoDeUsuarios usuarios) {
        this.relogio = relogio;
        this.jdbc = jdbc;
        this.sessaoWeb = sessaoWeb;
        this.usuarios = usuarios;
    }

    @GetMapping("/relogio")
    Relogio relogio() {
        return new Relogio(OffsetDateTime.ofInstant(relogio.instant(), relogio.getZone()));
    }

    @PutMapping("/relogio")
    Relogio ajustarRelogio(@RequestBody Relogio pedido) {
        Instant novo = pedido.agora().toInstant();
        relogio.ajustar(novo);
        return relogio();
    }

    @PostMapping("/usuarios")
    @Transactional
    ResponseEntity<Map<String, Object>> criarUsuario(@RequestBody NovoUsuario pedido) {
        boolean ativo = pedido.ativo() == null || pedido.ativo();
        String email = pedido.email().toLowerCase(java.util.Locale.ROOT);
        Long id = jdbc.sql("insert into usuario (email, nome, ativo) values (:email, :nome, :ativo) returning id")
                .param("email", email)
                .param("nome", pedido.nome())
                .param("ativo", ativo)
                .query(Long.class)
                .single();
        List<String> papeis = pedido.papeis() == null ? List.of() : pedido.papeis();
        for (String papel : papeis) {
            jdbc.sql("insert into usuario_papel (usuario_id, papel) values (:u, :p)")
                    .param("u", id)
                    .param("p", papel)
                    .update();
        }
        garantirAtribuicaoAutomaticaDeJogos();
        if (papeis.contains("organizador")) {
            jdbc.sql(
                            "insert into jogo_organizador (usuario_id, jogo_id) select :u, id from jogo on conflict do nothing")
                    .param("u", id)
                    .update();
        }
        return ResponseEntity.status(201).body(Map.of("id", id, "email", email, "ativo", ativo));
    }

    /**
     * Os testes inserem jogos direto no banco. Para o organizador de teste organizar todos eles, um gatilho atribui cada
     * jogo novo a quem tem o papel de organizador.
     */
    private void garantirAtribuicaoAutomaticaDeJogos() {
        jdbc.sql("create or replace function atribuir_jogo_aos_organizadores() returns trigger language plpgsql as $$"
                        + " begin insert into jogo_organizador (usuario_id, jogo_id)"
                        + " select usuario_id, new.id from usuario_papel where papel = 'organizador'"
                        + " on conflict do nothing; return new; end $$")
                .update();
        jdbc.sql("create or replace trigger jogo_atribuir_organizadores after insert on jogo"
                        + " for each row execute function atribuir_jogo_aos_organizadores()")
                .update();
    }

    /** Abre a sessão do usuário no navegador que chama, no lugar do "Entrar com Google", que o teste não alcança. */
    @PostMapping("/entrar")
    ResponseEntity<Void> entrar(
            @RequestBody PedidoDeEntrada pedido, HttpServletRequest requisicao, HttpServletResponse resposta) {
        sessaoWeb.abrir(usuarios.porEmail(pedido.email()), requisicao, resposta);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/banco/limpar")
    @Transactional
    ResponseEntity<Void> limparBanco() {
        List<String> tabelas = jdbc.sql("select tablename from pg_tables where schemaname = 'public'"
                        + " and tablename <> 'flyway_schema_history' order by tablename")
                .query(String.class)
                .list();
        if (!tabelas.isEmpty()) {
            String lista =
                    String.join(", ", tabelas.stream().map(t -> "\"" + t + "\"").toList());
            jdbc.sql("truncate table " + lista + " restart identity cascade").update();
        }
        return ResponseEntity.noContent().build();
    }
}
