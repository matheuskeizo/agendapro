package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/** Confere que a base sobe: aplicação, migrações e a extensão que a fase 3 vai usar. */
class InfraestruturaIT extends IntegracaoBase {

    @Test
    void deveSubirContraOPostgresRealEReportarSaudeUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void deveAplicarAsMigracoesNoPostgresReal() {
        Integer aplicadas = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class);

        assertThat(aplicadas).isGreaterThanOrEqualTo(1);
    }

    @Test
    void deveTerAExtensaoBtreeGistInstalada() {
        Integer instaladas = jdbc.queryForObject(
                "SELECT count(*) FROM pg_extension WHERE extname = 'btree_gist'", Integer.class);

        assertThat(instaladas).isEqualTo(1);
    }

    /**
     * Experimento da fase 3 adiantado: o banco recusa intervalos que se sobrepõem para o mesmo
     * profissional, mas aceita encostados (o fim não conta) e de profissionais diferentes.
     */
    @Test
    void deveRecusarIntervalosSobrepostosDoMesmoProfissional() {
        jdbc.execute("DROP TABLE IF EXISTS experimento_exclusao");
        jdbc.execute("""
                CREATE TABLE experimento_exclusao (
                    profissional_id BIGINT NOT NULL,
                    periodo TSTZRANGE NOT NULL,
                    EXCLUDE USING gist (profissional_id WITH =, periodo WITH &&)
                )""");
        try {
            jdbc.execute("INSERT INTO experimento_exclusao VALUES "
                    + "(1, tstzrange('2026-12-15 10:00+00', '2026-12-15 10:30+00'))");

            // sobrepõe 10h15 às 10h30
            assertThatThrownBy(() -> jdbc.execute("INSERT INTO experimento_exclusao VALUES "
                    + "(1, tstzrange('2026-12-15 10:15+00', '2026-12-15 10:45+00'))"))
                    .isInstanceOf(DataAccessException.class);

            // começa onde o outro termina
            assertThatCode(() -> jdbc.execute("INSERT INTO experimento_exclusao VALUES "
                    + "(1, tstzrange('2026-12-15 10:30+00', '2026-12-15 11:00+00'))"))
                    .doesNotThrowAnyException();

            // mesmo horário, outro profissional
            assertThatCode(() -> jdbc.execute("INSERT INTO experimento_exclusao VALUES "
                    + "(2, tstzrange('2026-12-15 10:00+00', '2026-12-15 10:30+00'))"))
                    .doesNotThrowAnyException();
        } finally {
            jdbc.execute("DROP TABLE IF EXISTS experimento_exclusao");
        }
    }
}
