package br.pdq;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Regras de camadas e de fronteira (07, Padrões de código; ADR-10). */
@AnalyzeClasses(packages = "br.pdq", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule dominioSemFramework = noClasses()
            .that()
            .resideInAPackage("br.pdq..dominio..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "org.springframework..",
                    "java.sql..",
                    "javax.sql..",
                    "com.fasterxml.jackson..",
                    "tools.jackson..",
                    "javax.imageio..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule soAdaptadorDoLlmChamaParaFora = noClasses()
            .that()
            .resideOutsideOfPackage("br.pdq.llm.adaptador..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("java.net.http..", "com.anthropic..", "okhttp3..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule llmNaoConheceCadastroNemImagens = noClasses()
            .that()
            .resideInAPackage("br.pdq.llm..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("br.pdq.cadastro..", "br.pdq.imagens..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule usoNaoDependeDoSuporteDeAceitacao = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAPackage("br.pdq.suporteaceitacao..")
            .allowEmptyShould(true);
}
