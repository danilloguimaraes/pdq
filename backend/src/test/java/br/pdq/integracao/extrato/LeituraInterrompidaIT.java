package br.pdq.integracao.extrato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * CT-I076, parte da subida (ADR-05): leitura "lendo" mais antiga que o limite, deixada por uma parada do servidor, vira
 * "falhou" na subida seguinte. Contexto próprio: a linha é gravada logo depois das migrações, antes de a aplicação
 * terminar de subir. Relógio fixo em 2026-12-16T10:00; a leitura começou uma hora antes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, ExtratoIntegracaoBase.RelogioFixo.class, LeituraInterrompidaIT.LeituraDeixadaLendo.class
})
@ActiveProfiles("integracao")
class LeituraInterrompidaIT {

    static final byte[] CONTEUDO = ArquivosDeExtrato.pdf("ct-i076-interrompida");

    static final String SHA = ApoioExtrato.sha256(CONTEUDO);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @TestConfiguration(proxyBeanMethods = false)
    static class LeituraDeixadaLendo {

        @Bean
        FlywayMigrationStrategy migrarEDeixarLeituraLendo() {
            return flyway -> {
                flyway.migrate();
                JdbcClient banco = JdbcClient.create(flyway.getConfiguration().getDataSource());
                banco.sql("""
                                insert into usuario (login, hash_senha, ativo)
                                values ('organizador', '$argon2id$v=19$teste', true)
                                on conflict (login) do nothing
                                """).update();
                banco.sql("""
                                insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)
                                values (:sha, :conteudo, 'application/pdf', :tamanho)
                                """)
                        .param("sha", SHA)
                        .param("conteudo", CONTEUDO)
                        .param("tamanho", (long) CONTEUDO.length)
                        .update();
                banco.sql("""
                                insert into extrato (arquivo_sha256, nome_arquivo, enviado_em)
                                values (:sha, 'extrato-dez-2026.pdf', :enviado)
                                """)
                        .param("sha", SHA)
                        .param("enviado", OffsetDateTime.parse("2026-12-16T09:00:00-03:00"))
                        .update();
                banco.sql("""
                                insert into leitura_extrato (arquivo_sha256, versao_leitura, situacao, iniciada_em)
                                values (:sha, 'extrato-v1', 'lendo', :inicio)
                                """)
                        .param("sha", SHA)
                        .param("inicio", OffsetDateTime.parse("2026-12-16T09:00:00-03:00"))
                        .update();
            };
        }
    }

    @Test
    void ctI076_leituraLendoAntigaViraFalhouNaSubida() throws Exception {
        List<String> situacoes = jdbc.sql("select situacao from leitura_extrato where arquivo_sha256 = :sha")
                .param("sha", SHA)
                .query(String.class)
                .list();
        assertThat(situacoes).containsExactly("falhou");

        long extratoId = jdbc.sql("select id from extrato where arquivo_sha256 = :sha")
                .param("sha", SHA)
                .query(Long.class)
                .single();
        MvcResult resposta = mvc.perform(
                        MockMvcRequestBuilders.get("/api/extratos/{id}/conferencia?somentePendentes=false", extratoId)
                                .with(user("organizador"))
                                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
        String corpo = resposta.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(resposta.getResponse().getStatus()).as(corpo).isEqualTo(200);
        Map<String, Object> conferencia = JsonPath.read(corpo, "$");
        assertThat(conferencia).containsEntry("situacao", "leitura_falhou");
        assertThat(jdbc.sql("select count(*) from extrato_entrada")
                        .query(Long.class)
                        .single())
                .isZero();
    }
}
