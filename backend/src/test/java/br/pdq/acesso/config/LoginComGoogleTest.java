package br.pdq.acesso.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.pdq.acesso.aplicacao.ServicoDeEntrada;
import br.pdq.acesso.aplicacao.ServicoDeEntrada.Recusa;
import br.pdq.acesso.aplicacao.ServicoDeEntrada.Resultado;
import br.pdq.acesso.dominio.Papel;
import br.pdq.acesso.dominio.Usuario;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** O que o PDQ faz quando o Google devolve a pessoa autenticada (UC-01, issue #48). */
class LoginComGoogleTest {

    private final ServicoDeEntrada entrada = mock(ServicoDeEntrada.class);
    private final SessaoWeb sessaoWeb = mock(SessaoWeb.class);
    private final LoginComGoogle login = new LoginComGoogle(entrada, sessaoWeb, "id", "segredo");
    private final MockHttpServletRequest pedido = new MockHttpServletRequest();
    private final MockHttpServletResponse resposta = new MockHttpServletResponse();

    private static OidcUser google(String email, boolean verificado) {
        OidcUser google = mock(OidcUser.class);
        when(google.getEmail()).thenReturn(email);
        when(google.getEmailVerified()).thenReturn(verificado);
        when(google.getSubject()).thenReturn("sub-123");
        when(google.getFullName()).thenReturn("Ana Souza");
        return google;
    }

    private void autenticar(OidcUser google) throws Exception {
        login.aoAutenticar(pedido, resposta, new TestingAuthenticationToken(google, null));
    }

    @Test
    @DisplayName("usuário cadastrado e ativo abre a sessão do PDQ e volta para a entrada")
    void cadastradoEntra() throws Exception {
        Usuario ana = new Usuario(7, "ana@exemplo.com", "Ana Souza", "sub-123", true, Set.of(Papel.ATLETA));
        when(entrada.entrarComGoogle("ana@exemplo.com", true, "sub-123", "Ana Souza"))
                .thenReturn(new Resultado(ana, null));

        autenticar(google("ana@exemplo.com", true));

        verify(sessaoWeb).abrir(ana, pedido, resposta);
        assertThat(resposta.getRedirectedUrl()).isEqualTo("/entrar?google=ok");
    }

    @Test
    @DisplayName("quem o PDQ não cadastrou não abre sessão e volta com o motivo")
    void naoCadastradoNaoEntra() throws Exception {
        when(entrada.entrarComGoogle(any(), any(Boolean.class), any(), any()))
                .thenReturn(new Resultado(null, Recusa.NAO_CADASTRADO));

        autenticar(google("estranho@exemplo.com", true));

        verify(sessaoWeb, never()).abrir(any(), any(), any());
        verify(sessaoWeb).encerrar(pedido, resposta);
        assertThat(resposta.getRedirectedUrl()).isEqualTo("/entrar?erro=nao_cadastrado");
    }

    @Test
    @DisplayName("usuário inativo e conta Google trocada têm o seu motivo")
    void inativoEContaDiferente() throws Exception {
        when(entrada.entrarComGoogle(any(), any(Boolean.class), any(), any()))
                .thenReturn(new Resultado(null, Recusa.INATIVO));
        autenticar(google("ana@exemplo.com", true));
        assertThat(resposta.getRedirectedUrl()).isEqualTo("/entrar?erro=inativo");

        MockHttpServletResponse outra = new MockHttpServletResponse();
        when(entrada.entrarComGoogle(any(), any(Boolean.class), any(), any()))
                .thenReturn(new Resultado(null, Recusa.CONTA_DIFERENTE));
        login.aoAutenticar(pedido, outra, new TestingAuthenticationToken(google("ana@exemplo.com", true), null));
        assertThat(outra.getRedirectedUrl()).isEqualTo("/entrar?erro=conta_diferente");
    }

    @Test
    @DisplayName("e-mail não verificado pelo Google chega ao serviço como não verificado")
    void emailNaoVerificado() throws Exception {
        when(entrada.entrarComGoogle("ana@exemplo.com", false, "sub-123", "Ana Souza"))
                .thenReturn(new Resultado(null, Recusa.NAO_CADASTRADO));

        autenticar(google("ana@exemplo.com", false));

        verify(sessaoWeb, never()).abrir(any(), any(), any());
    }
}
