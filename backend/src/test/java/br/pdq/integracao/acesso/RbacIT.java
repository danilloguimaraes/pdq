package br.pdq.integracao.acesso;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.Resposta;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Autorização por papéis (RBAC, issue #48): permissões por papel, atribuições e administração de papéis. */
class RbacIT extends IntegracaoHttp {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping rotas;

    @BeforeEach
    void semUsuariosDeBase() {
        jdbc.sql("delete from usuario").update();
    }

    private long usuario(String email, boolean ativo, String... papeis) {
        long id = jdbc.sql("insert into usuario (email, ativo) values (:e, :a) returning id")
                .param("e", email)
                .param("a", ativo)
                .query(Long.class)
                .single();
        for (String papel : papeis) {
            jdbc.sql("insert into usuario_papel (usuario_id, papel) values (:u, :p)")
                    .param("u", id)
                    .param("p", papel)
                    .update();
        }
        return id;
    }

    private ClienteApi sessaoDe(String email) {
        ClienteApi cliente = cliente();
        Resposta entrada = cliente.entrar(email);
        assertThat(entrada.status()).as("%s", entrada).isEqualTo(204);
        return cliente;
    }

    private long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:n, :c) returning id")
                .param("n", nome)
                .param("c", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    private long jogo(long local) {
        return jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (date '2026-12-10', :l, 'sistema', 'aberto', true) returning id")
                .param("l", local)
                .query(Long.class)
                .single();
    }

    private static void negado(Resposta resposta) {
        problema(resposta, 403, "acesso_negado");
    }

    private static void permitido(Resposta resposta) {
        assertThat(resposta.status()).as("%s", resposta).isNotIn(401, 403);
    }

    @Test
    @DisplayName("CT-I101 toda rota /api, fora a sessão, declara a permissão que exige")
    void ctI101TodaRotaExigePermissao() {
        List<String> semPermissao = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> rota :
                rotas.getHandlerMethods().entrySet()) {
            boolean api = rota.getKey().getPatternValues().stream().anyMatch(p -> p.startsWith("/api/"));
            boolean sessao = rota.getKey().getPatternValues().stream().allMatch(p -> p.equals("/api/sessao"));
            if (api
                    && !sessao
                    && !AnnotatedElementUtils.hasAnnotation(rota.getValue().getMethod(), PreAuthorize.class)) {
                semPermissao.add(rota.getKey().toString());
            }
        }
        assertThat(semPermissao).as("rotas sem permissão declarada").isEmpty();
    }

    @Test
    @DisplayName("CT-I102 cada papel acessa só as funções das suas permissões")
    void ctI102PermissoesPorPapel() {
        usuario("admin@exemplo.com", true, "administrador");
        usuario("org@exemplo.com", true, "organizador");
        usuario("atleta@exemplo.com", true, "atleta");
        usuario("locais@exemplo.com", true, "administrador_de_locais");
        usuario("sempapel@exemplo.com", true);

        ClienteApi admin = sessaoDe("admin@exemplo.com");
        permitido(admin.get("/api/usuarios"));
        permitido(admin.get("/api/jogadores"));
        permitido(admin.get("/api/jogos"));
        negado(admin.get("/api/cobrancas/em-aberto"));
        negado(admin.get("/api/pendencias"));
        negado(admin.postJson("/api/locais", Map.of("nome", "Nova")));

        ClienteApi organizador = sessaoDe("org@exemplo.com");
        permitido(organizador.get("/api/jogadores"));
        permitido(organizador.get("/api/cobrancas/em-aberto"));
        negado(organizador.get("/api/usuarios"));
        negado(organizador.putJson("/api/jogos/1/ativo", Map.of("ativo", false)));

        ClienteApi atleta = sessaoDe("atleta@exemplo.com");
        permitido(atleta.get("/api/sessao"));
        negado(atleta.get("/api/jogadores"));
        negado(atleta.get("/api/jogos"));
        negado(atleta.get("/api/usuarios"));

        ClienteApi locais = sessaoDe("locais@exemplo.com");
        permitido(locais.get("/api/locais"));
        negado(locais.get("/api/jogadores"));
        negado(locais.postJson("/api/locais", Map.of("nome", "Nova")));

        ClienteApi semPapel = sessaoDe("sempapel@exemplo.com");
        permitido(semPapel.get("/api/sessao"));
        negado(semPapel.get("/api/jogadores"));
    }

    @Test
    @DisplayName("CT-I103 a sessão informa os papéis e as permissões do usuário")
    void ctI103SessaoInformaPapeis() {
        usuario("locais@exemplo.com", true, "administrador_de_locais", "atleta");

        Resposta sessao = sessaoDe("locais@exemplo.com").get("/api/sessao");

        assertThat(sessao.json().path("email").asString()).isEqualTo("locais@exemplo.com");
        List<String> papeis = new ArrayList<>();
        sessao.json().path("papeis").forEach(p -> papeis.add(p.asString()));
        assertThat(papeis).containsExactly("administrador_de_locais", "atleta");
        List<String> permissoes = new ArrayList<>();
        sessao.json().path("permissoes").forEach(p -> permissoes.add(p.asString()));
        assertThat(permissoes)
                .contains("LOCAL_PERFIL_EDITAR", "JOGOS_PARTICIPAR")
                .doesNotContain("USUARIOS_GERIR");
    }

    @Test
    @DisplayName("CT-I104 organizador só altera os jogos atribuídos a ele, e jogo desativado não é alterado")
    void ctI104OrganizadorNosSeusJogos() {
        long fairPlay = local("Fair Play");
        long meuJogo = jogo(fairPlay);
        long outroJogo = jogo(fairPlay);
        long organizador = usuario("org@exemplo.com", true, "organizador");
        usuario("admin@exemplo.com", true, "administrador");
        jdbc.sql("insert into jogo_organizador (usuario_id, jogo_id) values (:u, :j)")
                .param("u", organizador)
                .param("j", meuJogo)
                .update();
        ClienteApi org = sessaoDe("org@exemplo.com");
        ClienteApi admin = sessaoDe("admin@exemplo.com");
        Map<String, Object> marcacao = Map.of("contaNasPartidas", false);

        permitido(org.putJson("/api/jogos/" + meuJogo + "/conta-nas-partidas", marcacao));
        negado(org.putJson("/api/jogos/" + outroJogo + "/conta-nas-partidas", marcacao));
        negado(org.postJson("/api/jogos/" + outroJogo + "/lista/previa", Map.of()));
        negado(org.delete("/api/jogos/" + outroJogo));
        negado(admin.putJson("/api/jogos/" + meuJogo + "/conta-nas-partidas", marcacao));

        assertThat(admin.putJson("/api/jogos/" + meuJogo + "/ativo", Map.of("ativo", false))
                        .status())
                .isEqualTo(204);
        negado(org.putJson("/api/jogos/" + meuJogo + "/conta-nas-partidas", marcacao));
        assertThat(admin.putJson("/api/jogos/" + meuJogo + "/ativo", Map.of("ativo", true))
                        .status())
                .isEqualTo(204);
        permitido(org.putJson("/api/jogos/" + meuJogo + "/conta-nas-partidas", marcacao));
    }

    @Test
    @DisplayName(
            "CT-I105 administrador de locais mantém só os locais atribuídos a ele, e local desativado não é alterado")
    void ctI105AdministradorNosSeusLocais() {
        long meuLocal = local("Fair Play");
        long outroLocal = local("Arena Sul");
        long dono = usuario("locais@exemplo.com", true, "administrador_de_locais");
        usuario("admin@exemplo.com", true, "administrador");
        jdbc.sql("insert into local_administrador (usuario_id, local_id) values (:u, :l)")
                .param("u", dono)
                .param("l", meuLocal)
                .update();
        ClienteApi locais = sessaoDe("locais@exemplo.com");
        ClienteApi admin = sessaoDe("admin@exemplo.com");
        Map<String, Object> perfil = Map.of("nome", "Fair Play", "endereco", "Rua das Quadras, 10");

        permitido(locais.putJson("/api/locais/" + meuLocal + "/perfil", perfil));
        negado(locais.putJson("/api/locais/" + outroLocal + "/perfil", perfil));
        negado(admin.putJson("/api/locais/" + meuLocal + "/perfil", perfil));

        assertThat(admin.putJson("/api/locais/" + meuLocal + "/ativo", Map.of("ativo", false))
                        .status())
                .isEqualTo(204);
        negado(locais.putJson("/api/locais/" + meuLocal + "/perfil", perfil));
        assertThat(admin.putJson("/api/locais/" + meuLocal + "/ativo", Map.of("ativo", true))
                        .status())
                .isEqualTo(204);
        permitido(locais.putJson("/api/locais/" + meuLocal + "/perfil", perfil));
    }

    @Test
    @DisplayName("CT-I106 o administrador cadastra usuário, atribui e retira papéis, jogos e locais")
    void ctI106AdministradorAtribuiPapeis() {
        usuario("admin@exemplo.com", true, "administrador");
        long fairPlay = local("Fair Play");
        long jogo = jogo(fairPlay);
        ClienteApi admin = sessaoDe("admin@exemplo.com");

        Resposta criado = admin.postJson(
                "/api/usuarios", Map.of("email", "Nova@Exemplo.com", "nome", "Nova", "papeis", List.of("atleta")));
        assertThat(criado.status()).as("%s", criado).isEqualTo(201);
        long id = criado.json().path("id").asLong();
        assertThat(criado.json().path("email").asString()).isEqualTo("nova@exemplo.com");

        Resposta repetido = admin.postJson("/api/usuarios", Map.of("email", "nova@exemplo.com"));
        problema(repetido, 409, "email_ja_existe");
        problema(admin.postJson("/api/usuarios", Map.of("email", "invalido")), 422, "email_invalido");
        problema(
                admin.postJson("/api/usuarios", Map.of("email", "x@exemplo.com", "papeis", List.of("chefe"))),
                422,
                "papel_invalido");

        Resposta comOrganizador = admin.putJson("/api/usuarios/" + id + "/papeis/organizador", Map.of());
        assertThat(comOrganizador.status()).as("%s", comOrganizador).isEqualTo(200);
        assertThat(comOrganizador.texto()).contains("atleta").contains("organizador");
        Resposta comJogo = admin.putJson("/api/usuarios/" + id + "/jogos/" + jogo, Map.of());
        assertThat(comJogo.json().path("jogos").get(0).asLong()).isEqualTo(jogo);
        Resposta comLocal = admin.putJson("/api/usuarios/" + id + "/locais/" + fairPlay, Map.of());
        assertThat(comLocal.json().path("locais").get(0).asLong()).isEqualTo(fairPlay);
        problema(admin.putJson("/api/usuarios/" + id + "/jogos/999", Map.of()), 404, "jogo_inexistente");

        assertThat(admin.delete("/api/usuarios/" + id + "/papeis/atleta").status())
                .isEqualTo(200);
        assertThat(admin.delete("/api/usuarios/" + id + "/jogos/" + jogo).status())
                .isEqualTo(200);
        assertThat(admin.delete("/api/usuarios/" + id + "/locais/" + fairPlay).status())
                .isEqualTo(200);
        Resposta depois = admin.get("/api/usuarios/" + id);
        assertThat(depois.json().path("papeis").size()).isEqualTo(1);
        assertThat(depois.json().path("jogos").size()).isZero();
        assertThat(depois.json().path("locais").size()).isZero();
    }

    @Test
    @DisplayName("CT-I107 papel retirado e usuário desativado valem já no próximo pedido, e sobra um administrador")
    void ctI107RevogacaoImediata() {
        long ana = usuario("ana@exemplo.com", true, "administrador", "organizador");
        long bia = usuario("bia@exemplo.com", true, "administrador");
        ClienteApi sessaoDaAna = sessaoDe("ana@exemplo.com");
        ClienteApi sessaoDaBia = sessaoDe("bia@exemplo.com");
        permitido(sessaoDaAna.get("/api/usuarios"));
        permitido(sessaoDaAna.get("/api/cobrancas/em-aberto"));

        assertThat(sessaoDaBia
                        .delete("/api/usuarios/" + ana + "/papeis/administrador")
                        .status())
                .isEqualTo(200);
        negado(sessaoDaAna.get("/api/usuarios"));
        permitido(sessaoDaAna.get("/api/cobrancas/em-aberto"));

        problema(
                sessaoDaBia.putJson("/api/usuarios/" + bia + "/ativo", Map.of("ativo", false)),
                409,
                "ultimo_administrador");
        problema(sessaoDaBia.delete("/api/usuarios/" + bia + "/papeis/administrador"), 409, "ultimo_administrador");

        assertThat(sessaoDaBia
                        .putJson("/api/usuarios/" + ana + "/ativo", Map.of("ativo", false))
                        .status())
                .isEqualTo(200);
        problema(sessaoDaAna.get("/api/cobrancas/em-aberto"), 401, "acesso_encerrado");
        problema(sessaoDaAna.get("/api/sessao"), 401, "sessao_ausente");
    }

    @Test
    @DisplayName("CT-I108 sem papel de administrador ninguém altera usuários, papéis ou atribuições")
    void ctI108SoAdministradorGereUsuarios() {
        long alvo = usuario("alvo@exemplo.com", true, "atleta");
        usuario("org@exemplo.com", true, "organizador");
        ClienteApi org = sessaoDe("org@exemplo.com");

        negado(org.postJson("/api/usuarios", Map.of("email", "x@exemplo.com")));
        negado(org.putJson("/api/usuarios/" + alvo + "/papeis/administrador", Map.of()));
        negado(org.putJson("/api/usuarios/" + alvo + "/ativo", Map.of("ativo", false)));
        negado(org.putJson("/api/usuarios/" + alvo + "/jogos/1", Map.of()));

        assertThat(jdbc.sql("select count(*) from usuario_papel where papel = 'administrador'")
                        .query(Long.class)
                        .single())
                .isZero();
    }
}
