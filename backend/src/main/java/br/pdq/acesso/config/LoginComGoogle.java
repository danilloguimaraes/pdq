package br.pdq.acesso.config;

import br.pdq.acesso.aplicacao.ServicoDeEntrada;
import br.pdq.acesso.aplicacao.ServicoDeEntrada.Resultado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/**
 * "Entrar com Google" (UC-01, ADR-07): OpenID Connect direto com o Google, sem servidor de identidade próprio. O
 * Google só prova quem é a pessoa; quem pode entrar e com quais papéis é decidido pelo cadastro do PDQ.
 *
 * <p>Fluxo: {@code GET /oauth2/authorization/google} leva ao Google; o Google volta em
 * {@code /login/oauth2/code/google}; daí o PDQ abre a sessão própria e redireciona para {@code /entrar?google=ok},
 * ou para {@code /entrar?erro=<motivo>} (nao_cadastrado, inativo, conta_diferente, google_falhou).
 *
 * <p>Só existe quando {@code PDQ_GOOGLE_CLIENT_ID} e {@code PDQ_GOOGLE_CLIENT_SECRET} estão preenchidos.
 */
@Component
@ConditionalOnExpression("!'${pdq.google.client-id:}'.isBlank() && !'${pdq.google.client-secret:}'.isBlank()")
public class LoginComGoogle {

    private static final Logger LOG = LoggerFactory.getLogger(LoginComGoogle.class);

    private final ServicoDeEntrada entrada;
    private final SessaoWeb sessaoWeb;
    private final ClientRegistrationRepository registros;

    LoginComGoogle(
            ServicoDeEntrada entrada,
            SessaoWeb sessaoWeb,
            @Value("${pdq.google.client-id}") String clientId,
            @Value("${pdq.google.client-secret}") String clientSecret) {
        this.entrada = entrada;
        this.sessaoWeb = sessaoWeb;
        ClientRegistration google = CommonOAuth2Provider.GOOGLE
                .getBuilder("google")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .scope("openid", "email", "profile")
                .build();
        this.registros = new InMemoryClientRegistrationRepository(google);
    }

    void configurar(HttpSecurity http) throws Exception {
        http.oauth2Login(login -> login.clientRegistrationRepository(registros)
                .loginPage("/entrar")
                .successHandler(this::aoAutenticar)
                .failureHandler((pedido, resposta, erro) -> {
                    LOG.warn("Login com Google falhou: {}", erro.getMessage());
                    resposta.sendRedirect("/entrar?erro=google_falhou");
                }));
    }

    void aoAutenticar(
            HttpServletRequest pedido,
            HttpServletResponse resposta,
            org.springframework.security.core.Authentication autenticacao)
            throws IOException {
        if (!(autenticacao.getPrincipal() instanceof OidcUser google)) {
            sessaoWeb.encerrar(pedido, resposta);
            resposta.sendRedirect("/entrar?erro=google_falhou");
            return;
        }
        Resultado resultado = entrada.entrarComGoogle(
                google.getEmail(),
                Boolean.TRUE.equals(google.getEmailVerified()),
                google.getSubject(),
                google.getFullName());
        if (!resultado.entrou()) {
            sessaoWeb.encerrar(pedido, resposta);
            resposta.sendRedirect("/entrar?erro=" + resultado.recusa().name().toLowerCase(java.util.Locale.ROOT));
            return;
        }
        sessaoWeb.abrir(resultado.usuario(), pedido, resposta);
        resposta.sendRedirect("/entrar?google=ok");
    }
}
