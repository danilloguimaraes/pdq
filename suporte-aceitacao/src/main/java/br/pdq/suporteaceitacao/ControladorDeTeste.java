package br.pdq.suporteaceitacao;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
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
 *   <li>{@code POST /__teste/usuarios} {@code {login, senha, ativo}}: cria usuário com hash Argon2id.
 *   <li>{@code POST /__teste/banco/limpar}: apaga os dados de todas as tabelas e reinicia as chaves.
 * </ul>
 */
@RestController
@RequestMapping("/__teste")
class ControladorDeTeste {

    record Relogio(OffsetDateTime agora) {}

    record NovoUsuario(String login, String senha, Boolean ativo) {}

    private final RelogioAjustavel relogio;
    private final JdbcClient jdbc;
    private final Argon2PasswordEncoder codificador = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    ControladorDeTeste(RelogioAjustavel relogio, JdbcClient jdbc) {
        this.relogio = relogio;
        this.jdbc = jdbc;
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
    ResponseEntity<Map<String, Object>> criarUsuario(@RequestBody NovoUsuario pedido) {
        boolean ativo = pedido.ativo() == null || pedido.ativo();
        Long id = jdbc.sql("insert into usuario (login, hash_senha, ativo) values (:login, :hash, :ativo) returning id")
                .param("login", pedido.login())
                .param("hash", codificador.encode(pedido.senha()))
                .param("ativo", ativo)
                .query(Long.class)
                .single();
        return ResponseEntity.status(201).body(Map.of("id", id, "login", pedido.login(), "ativo", ativo));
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
