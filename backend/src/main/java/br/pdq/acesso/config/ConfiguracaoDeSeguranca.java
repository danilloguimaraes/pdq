package br.pdq.acesso.config;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.comum.erros.EscritorDeProblema;
import br.pdq.comum.erros.Problema;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * C-02 Acesso (ADR-07): toda rota {@code /api/**} exige sessão, salvo sair, e uma permissão (RBAC, por método); CSRF por cookie
 * {@code XSRF-TOKEN} e cabeçalho {@code X-XSRF-TOKEN} em toda operação que muda estado; expiração por inatividade;
 * filtro de {@code Host}; cabeçalhos de segurança e {@code Cache-Control: no-store}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableMethodSecurity
public class ConfiguracaoDeSeguranca {

    static final String POLITICA_DE_CONTEUDO =
            "default-src 'self'; img-src 'self' blob:; object-src 'none';" + " base-uri 'self'; frame-ancestors 'none'";

    @Bean
    @Order(100)
    SecurityFilterChain cadeiaPrincipal(
            HttpSecurity http,
            SessaoWeb sessaoWeb,
            EscritorDeProblema escritor,
            RepositorioDeUsuarios usuarios,
            ObjectProvider<LoginComGoogle> google)
            throws Exception {
        CookieCsrfTokenRepository tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        tokens.setCookieCustomizer(cookie -> cookie.sameSite("Strict").path("/"));
        CsrfTokenRequestAttributeHandler tratadorDoToken = new CsrfTokenRequestAttributeHandler();

        http.securityMatcher("/**")
                .authorizeHttpRequests(regras -> regras.requestMatchers(HttpMethod.DELETE, "/api/sessao")
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .csrf(csrf -> csrf.csrfTokenRepository(tokens).csrfTokenRequestHandler(tratadorDoToken))
                .securityContext(contexto -> contexto.securityContextRepository(sessaoWeb.contextos()))
                .sessionManagement(sessoes -> sessoes.sessionCreationPolicy(SessionCreationPolicy.NEVER))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(erros -> erros.authenticationEntryPoint(
                                (pedido, resposta, excecao) -> escritor.escrever(
                                        resposta,
                                        Problema.de(401, "sessao_ausente", "Entre no sistema para continuar.")))
                        .accessDeniedHandler((pedido, resposta, excecao) -> escritor.escrever(
                                resposta,
                                excecao instanceof CsrfException
                                        ? Problema.de(
                                                403,
                                                "csrf_invalido",
                                                "Pedido recusado: token CSRF ausente ou inválido.")
                                        : Problema.de(403, "acesso_negado", "Seu perfil não permite esta operação."))))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_DE_CONTEUDO))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .addFilterBefore(new FiltroDeInatividade(sessaoWeb, escritor), CsrfFilter.class)
                .addFilterAfter(new FiltroDoCookieCsrf(), CsrfFilter.class)
                .addFilterBefore(new FiltroDeAcesso(usuarios, escritor), AuthorizationFilter.class);
        LoginComGoogle login = google.getIfAvailable();
        if (login != null) {
            login.configurar(http);
        }
        return http.build();
    }

    /** Permite {@code @Exige}, {@code @ExigeNoJogo} e {@code @ExigeNoLocal} com a permissão como parâmetro. */
    @Bean
    static AnnotationTemplateExpressionDefaults modelosDeExpressao() {
        return new AnnotationTemplateExpressionDefaults();
    }

    /** Filtro de {@code Host} antes de qualquer outro, inclusive do Spring Security (RNF-03). */
    @Bean
    FilterRegistrationBean<FiltroDeHost> filtroDeHost(
            @Value("${pdq.acesso.hosts-permitidos}") Set<String> permitidos, EscritorDeProblema escritor) {
        FilterRegistrationBean<FiltroDeHost> registro =
                new FilterRegistrationBean<>(new FiltroDeHost(permitidos, escritor));
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registro.addUrlPatterns("/*");
        return registro;
    }
}
