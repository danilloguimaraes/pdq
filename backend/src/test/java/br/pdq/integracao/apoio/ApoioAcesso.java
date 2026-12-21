package br.pdq.integracao.apoio;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import br.pdq.acesso.config.PrincipalPdq;
import br.pdq.acesso.dominio.Papel;
import br.pdq.acesso.dominio.Permissao;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.context.support.WebApplicationContextUtils;

/**
 * Sessão simulada (MockMvc) de quem tem todos os papéis, atribuído a todos os jogos e locais existentes. Os CTs de
 * contrato usam este apoio para tratar só as regras do contrato; o RBAC é provado em {@code RbacIT}. O login com
 * Google não passa por aqui: ele só termina em uma sessão com os mesmos dados.
 *
 * <p>O usuário é criado no banco na primeira chamada (e-mail = nome) e as atribuições são renovadas a cada pedido,
 * porque os testes criam jogos e locais direto por SQL.
 */
public final class ApoioAcesso {

    private ApoioAcesso() {}

    public static RequestPostProcessor user(String nome) {
        return pedido -> {
            JdbcClient jdbc = WebApplicationContextUtils.getRequiredWebApplicationContext(pedido.getServletContext())
                    .getBean(JdbcClient.class);
            long id = garantirUsuarioComTudo(jdbc, nome);
            List<GrantedAuthority> autoridades = Arrays.stream(Permissao.values())
                    .<GrantedAuthority>map(p -> new SimpleGrantedAuthority(p.name()))
                    .toList();
            return authentication(UsernamePasswordAuthenticationToken.authenticated(
                            new PrincipalPdq(id, nome, nome), null, autoridades))
                    .postProcessRequest(pedido);
        };
    }

    /** Cria (se preciso) o usuário com os quatro papéis e o atribui a todos os jogos e locais. */
    public static long garantirUsuarioComTudo(JdbcClient jdbc, String email) {
        jdbc.sql("insert into usuario (email, ativo) values (:e, true) on conflict (email) do nothing")
                .param("e", email)
                .update();
        long id = jdbc.sql("select id from usuario where email = :e")
                .param("e", email)
                .query(Long.class)
                .single();
        for (Papel papel : Papel.values()) {
            jdbc.sql("insert into usuario_papel (usuario_id, papel) values (:u, :p) on conflict do nothing")
                    .param("u", id)
                    .param("p", papel.codigo())
                    .update();
        }
        jdbc.sql("insert into jogo_organizador (usuario_id, jogo_id) select :u, id from jogo on conflict do nothing")
                .param("u", id)
                .update();
        jdbc.sql("insert into local_administrador (usuario_id, local_id) select :u, id from local"
                        + " on conflict do nothing")
                .param("u", id)
                .update();
        return id;
    }
}
