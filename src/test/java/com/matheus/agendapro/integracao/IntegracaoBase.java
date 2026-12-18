package com.matheus.agendapro.integracao;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base dos ITs: Spring inteiro contra um Postgres de verdade em container. O container sobe uma vez
 * por execução e é compartilhado entre as classes de teste.
 */
@SpringBootTest
@SuppressWarnings("rawtypes")
abstract class IntegracaoBase {

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarAmbiente(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private DataSource dataSource;

    protected MockMvc mvc;
    protected JdbcTemplate jdbc;

    @BeforeEach
    void prepararAmbiente() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        jdbc = new JdbcTemplate(dataSource);
    }
}
