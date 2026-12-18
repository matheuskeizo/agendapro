package com.matheus.agendapro.integracao;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.jayway.jsonpath.JsonPath;

/**
 * Base dos ITs: Spring inteiro contra um Postgres de verdade em container. O container sobe uma vez
 * por execução e é compartilhado entre as classes de teste; as tabelas são limpas entre os testes.
 */
@SpringBootTest
@SuppressWarnings("rawtypes")
abstract class IntegracaoBase {

    protected static final String SENHA_PADRAO = "senha-forte-123";

    private static final String SEGREDO_JWT = "segredo-de-integracao-com-mais-de-32-bytes-ok";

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

        registro.add("agendapro.seguranca.jwt.segredo", () -> SEGREDO_JWT);
    }

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private DataSource dataSource;

    protected MockMvc mvc;
    protected JdbcTemplate jdbc;

    @BeforeEach
    void prepararAmbiente() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("TRUNCATE TABLE usuario, empresa RESTART IDENTITY CASCADE");
    }

    protected int contar(String sql, Object... argumentos) {
        Integer total = jdbc.queryForObject(sql, Integer.class, argumentos);
        return total == null ? 0 : total;
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Corpo do POST /empresas com o código, o e-mail do admin e o resto fixos. */
    protected static String corpoDeEmpresa(String codigo, String emailAdmin) {
        return """
                {"nomeEmpresa":"Studio %s","codigo":"%s","fusoHorario":"America/Sao_Paulo",
                 "nomeAdmin":"Dona %s","email":"%s","senha":"%s"}
                """.formatted(codigo, codigo, codigo, emailAdmin, SENHA_PADRAO);
    }

    /** Cria a empresa (com o primeiro ADMIN) pela API de verdade. */
    protected void cadastrarEmpresa(String codigo, String emailAdmin) throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content(corpoDeEmpresa(codigo, emailAdmin)))
                .andExpect(status().isCreated());
    }

    /** Faz o login pela API e devolve só o valor do token. */
    protected String entrar(String codigoEmpresa, String email, String senha) throws Exception {
        String resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigoEmpresa":"%s","email":"%s","senha":"%s"}
                                """.formatted(codigoEmpresa, email, senha)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    /** Atalho: cria a empresa e já devolve o token do ADMIN. */
    protected String cadastrarEmpresaEEntrar(String codigo, String emailAdmin) throws Exception {
        cadastrarEmpresa(codigo, emailAdmin);
        return entrar(codigo, emailAdmin, SENHA_PADRAO);
    }
}
