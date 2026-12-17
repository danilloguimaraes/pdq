package br.pdq.integracao.acesso;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.CatalogoRotas;
import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.MassaBase;
import br.pdq.integracao.apoio.Resposta;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Contexto com o perfil {@code uso}, o mesmo de {@code pdq.jar}, sem o relógio ajustável dos outros testes. Só o banco
 * e o WireMock vêm do apoio (ADR-10). CT-I001 (catálogo, RNF-02, RNF-20), CT-I005 (endereço, RNF-03) e CT-I006
 * (fronteira do suporte de teste, C-15).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "pdq.llm.chave=chave-de-teste-integracao")
@Import(ApoioIntegracao.class)
@ActiveProfiles("uso")
class PerfilUsoIT {

    private static final CatalogoRotas CATALOGO = CatalogoRotas.ler();

    @LocalServerPort
    int porta;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ApplicationContext contexto;

    @Autowired
    Environment ambiente;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping rotas;

    @BeforeEach
    void limparBanco() {
        MassaBase.limpar(jdbc);
    }

    private Set<String> rotasRegistradas() {
        Set<String> registradas = new TreeSet<>();
        rotas.getHandlerMethods()
                .keySet()
                .forEach(info -> info.getPatternValues().forEach(padrao -> {
                    if (info.getMethodsCondition().getMethods().isEmpty()) {
                        registradas.add(CatalogoRotas.chave("QUALQUER", padrao));
                    } else {
                        info.getMethodsCondition()
                                .getMethods()
                                .forEach(m -> registradas.add(CatalogoRotas.chave(m.name(), padrao)));
                    }
                }));
        return registradas;
    }

    private Set<String> rotasApiRegistradas() {
        Set<String> api = new TreeSet<>();
        rotasRegistradas().stream()
                .filter(r -> r.substring(r.indexOf(' ') + 1).startsWith("/api"))
                .forEach(api::add);
        return api;
    }

    private static Set<String> rotasDoCatalogo() {
        Set<String> catalogo = new TreeSet<>();
        CATALOGO.operacoes().forEach(o -> catalogo.add(o.chave()));
        return catalogo;
    }

    @Test
    @DisplayName("CT-I001 nenhuma rota /api registrada fica fora do catálogo")
    void ctI001NenhumaRotaForaDoCatalogo() {
        Set<String> foraDoCatalogo = new TreeSet<>(rotasApiRegistradas());
        foraDoCatalogo.removeAll(rotasDoCatalogo());

        assertThat(foraDoCatalogo)
                .as("rotas registradas fora de contratos/catalogo-rotas.json")
                .isEmpty();
    }

    @Test
    @DisplayName("CT-I001 toda operação do catálogo tem controlador registrado")
    void ctI001TodaRotaDoCatalogoTemControlador() {
        Set<String> semControlador = new TreeSet<>(rotasDoCatalogo());
        semControlador.removeAll(rotasApiRegistradas());

        assertThat(semControlador).as("rotas do catálogo sem controlador").isEmpty();
    }

    @Test
    @DisplayName("CT-I001 cada rota da SPA do catálogo devolve 200 com o arquivo base da interface, sem dado da massa")
    void ctI001RotasDaSpa() throws IOException {
        MassaBase.criar(jdbc);
        String arquivoBase = arquivoBaseDaInterface();
        SoftAssertions verificacoes = new SoftAssertions();

        for (CatalogoRotas.Tela tela : CATALOGO.telas()) {
            Resposta resposta = new ClienteApi(porta).get(tela.exemplo());
            verificacoes
                    .assertThat(resposta.status())
                    .as("%s %s", tela.tela(), tela.exemplo())
                    .isEqualTo(200);
            verificacoes
                    .assertThat(resposta.tipoDeConteudo())
                    .as("tipo de %s", tela.exemplo())
                    .startsWith("text/html");
            verificacoes
                    .assertThat(resposta.texto())
                    .as("corpo de %s", tela.exemplo())
                    .isEqualTo(arquivoBase);
            verificacoes
                    .assertThat(resposta.texto())
                    .as("corpo de %s sem dado da massa", tela.exemplo())
                    .doesNotContain(MassaBase.TEXTOS_SENSIVEIS);
        }
        verificacoes.assertAll();
    }

    private static String arquivoBaseDaInterface() throws IOException {
        try (InputStream entrada = PerfilUsoIT.class.getClassLoader().getResourceAsStream("static/index.html")) {
            assertThat(entrada)
                    .as("static/index.html no classpath (npm run build -w frontend antes do Maven)")
                    .isNotNull();
            return new String(entrada.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("CT-I005 o perfil uso escuta só em 127.0.0.1")
    void ctI005EnderecoDoPerfilUso() {
        assertThat(ambiente.getProperty("server.address")).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("CT-I006 o contexto de uso não tem rotas /__teste nem relógio ajustável")
    void ctI006SemSuporteDeTesteNoContextoDeUso() {
        assertThat(rotasRegistradas()).noneMatch(r -> r.contains(" /__teste"));

        Map<String, Clock> relogios = contexto.getBeansOfType(Clock.class);
        assertThat(relogios).hasSize(1);
        relogios.values().forEach(relogio -> {
            assertThat(relogio.getClass().getName()).startsWith("java.time.");
            assertThat(relogio.millis())
                    .isCloseTo(System.currentTimeMillis(), org.assertj.core.data.Offset.offset(60_000L));
        });
        assertThat(contexto.getBeanDefinitionNames())
                .noneMatch(nome -> contexto.getType(nome) != null
                        && contexto.getType(nome).getName().startsWith("br.pdq.suporteaceitacao"));

        Resposta relogio = new ClienteApi(porta).get("/__teste/relogio");
        assertThat(relogio.status()).as("%s", relogio).isIn(401, 404);
    }

    @Test
    @DisplayName("CT-I006 o código de uso não depende de br.pdq.suporteaceitacao")
    void ctI006CodigoDeUsoSemSuporteDeAceitacao() {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.pdq");
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAPackage("br.pdq.suporteaceitacao..")
                .allowEmptyShould(true)
                .check(classes);
    }
}
