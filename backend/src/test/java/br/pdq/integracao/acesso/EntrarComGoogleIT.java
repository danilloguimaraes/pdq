package br.pdq.integracao.acesso;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.acesso.aplicacao.ServicoDeEntrada;
import br.pdq.acesso.aplicacao.ServicoDeEntrada.Recusa;
import br.pdq.acesso.aplicacao.ServicoDeEntrada.Resultado;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.Resposta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/** "Entrar com Google" (UC-01, issue #48): só entra quem está cadastrado no PDQ e ativo. */
@TestPropertySource(properties = {"pdq.google.client-id=id-de-teste", "pdq.google.client-secret=segredo-de-teste"})
class EntrarComGoogleIT extends IntegracaoHttp {

    @Autowired
    ServicoDeEntrada entrada;

    @Test
    @DisplayName("CT-I007 a entrada leva ao Google pedindo e-mail e perfil, e a sessão não é aberta ainda")
    void ctI007RedirecionaParaOGoogle() {
        Resposta resposta = cliente().comHost("localhost:8080").get("/oauth2/authorization/google");

        assertThat(resposta.status()).as("%s", resposta).isEqualTo(302);
        String destino = resposta.cabecalho("Location").orElseThrow();
        assertThat(destino)
                .startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                .contains("client_id=id-de-teste")
                .contains("scope=openid%20email%20profile")
                .contains("redirect_uri=http://localhost:8080/login/oauth2/code/google");
        assertThat(resposta.setCookie("PDQSESSAO"))
                .as("cookie só guarda a tentativa de login")
                .isPresent();
        problema(cliente().get("/api/sessao"), 401, "sessao_ausente");
    }

    @Test
    @DisplayName("CT-I008 cadastrado e ativo entra; o primeiro acesso guarda a conta Google e o nome")
    void ctI008CadastradoEntra() {
        jdbc.sql("insert into usuario (email, ativo) values ('ana@exemplo.com', true)")
                .update();

        Resultado resultado = entrada.entrarComGoogle("Ana@Exemplo.com", true, "sub-ana", "Ana Souza");

        assertThat(resultado.entrou()).isTrue();
        assertThat(resultado.usuario().email()).isEqualTo("ana@exemplo.com");
        assertThat(resultado.usuario().googleSub()).isEqualTo("sub-ana");
        assertThat(resultado.usuario().nome()).isEqualTo("Ana Souza");
    }

    @Test
    @DisplayName("CT-I009 não cadastrado, inativo, e-mail não verificado e conta trocada não entram")
    void ctI009Recusas() {
        jdbc.sql("insert into usuario (email, ativo) values ('ana@exemplo.com', true)")
                .update();
        jdbc.sql("insert into usuario (email, ativo) values ('inativa@exemplo.com', false)")
                .update();
        entrada.entrarComGoogle("ana@exemplo.com", true, "sub-ana", "Ana");

        assertThat(entrada.entrarComGoogle("estranho@exemplo.com", true, "sub-x", "X")
                        .recusa())
                .isEqualTo(Recusa.NAO_CADASTRADO);
        assertThat(entrada.entrarComGoogle("inativa@exemplo.com", true, "sub-i", "I")
                        .recusa())
                .isEqualTo(Recusa.INATIVO);
        assertThat(entrada.entrarComGoogle("ana@exemplo.com", false, "sub-ana", "Ana")
                        .recusa())
                .isEqualTo(Recusa.NAO_CADASTRADO);
        assertThat(entrada.entrarComGoogle("ana@exemplo.com", true, "outra-conta", "Ana")
                        .recusa())
                .isEqualTo(Recusa.CONTA_DIFERENTE);
        assertThat(entrada.entrarComGoogle(null, true, "sub", "Sem e-mail").recusa())
                .isEqualTo(Recusa.NAO_CADASTRADO);
    }

    @Test
    @DisplayName("CT-I010 não há mais entrada por usuário e senha")
    void ctI010SemSenhaLocal() {
        Resposta resposta = cliente()
                .postJson("/api/sessao", java.util.Map.of("login", "organizador", "senha", "qualquer-senha-123456"));

        assertThat(resposta.status()).isIn(401, 405);
        assertThat(resposta.setCookie("PDQSESSAO")).isEmpty();
        assertThat(jdbc.sql("select count(*) from information_schema.columns"
                                + " where table_name = 'usuario' and column_name = 'hash_senha'")
                        .query(Long.class)
                        .single())
                .isZero();
    }
}
