package com.matheus.agendapro.integracao;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.lifecycle.Startables;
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

    /** Caixa de entrada falsa: recebe por SMTP e mostra por HTTP o que chegou. */
    private static final GenericContainer MAILPIT =
            new GenericContainer(DockerImageName.parse("axllent/mailpit:v1.34.0")).withExposedPorts(1025, 8025);

    static {
        Startables.deepStart(POSTGRES, MAILPIT).join();
    }

    @DynamicPropertySource
    static void configurarAmbiente(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);

        registro.add("agendapro.seguranca.jwt.segredo", () -> SEGREDO_JWT);

        registro.add("spring.mail.host", MAILPIT::getHost);
        registro.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
        // as tarefas agendadas ficam desligadas: cada teste chama a tarefa na hora que quer
        registro.add("agendapro.notificacoes.tarefas-ativas", () -> false);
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
        jdbc.execute("TRUNCATE TABLE tentativa, auditoria, notificacao, espera, cliente, bloqueio, horario_de_trabalho, profissional_servico, profissional, "
                + "servico, usuario, empresa RESTART IDENTITY CASCADE");
    }

    protected int contar(String sql, Object... argumentos) {
        Integer total = jdbc.queryForObject(sql, Integer.class, argumentos);
        return total == null ? 0 : total;
    }

    protected static String enderecoDoMailpit() {
        return "http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025);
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

    // ---------- atalhos da fase 2: cada um cria pela API de verdade e devolve o id ----------

    protected Long cadastrarUsuario(String tokenAdmin, String nome, String email, String papel) throws Exception {
        String resposta = mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","email":"%s","senha":"%s","papel":"%s"}
                                """.formatted(nome, email, SENHA_PADRAO, papel)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    protected Long cadastrarServico(String tokenAdmin, String nome, int duracaoMinutos, String preco) throws Exception {
        String resposta = mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","duracaoMinutos":%d,"preco":%s}
                                """.formatted(nome, duracaoMinutos, preco)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    /** usuarioId pode ser null: profissional sem login. */
    protected Long cadastrarProfissional(String tokenAdmin, String nome, Long usuarioId) throws Exception {
        String corpo = usuarioId == null
                ? "{\"nome\":\"%s\"}".formatted(nome)
                : "{\"nome\":\"%s\",\"usuarioId\":%d}".formatted(nome, usuarioId);
        String resposta = mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    protected void vincularServicos(String tokenAdmin, Long profissionalId, Long... servicoIds) throws Exception {
        StringBuilder lista = new StringBuilder();
        for (Long id : servicoIds) {
            lista.append(lista.isEmpty() ? "" : ",").append(id);
        }
        mvc.perform(put("/profissionais/" + profissionalId + "/servicos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoIds\":[" + lista + "]}"))
                .andExpect(status().isOk());
    }

    protected Long cadastrarHorario(String token, Long profissionalId, int dia, String inicio, String fim)
            throws Exception {
        String resposta = mvc.perform(post("/profissionais/" + profissionalId + "/horarios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeHorario(dia, inicio, fim)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    protected Long cadastrarBloqueio(String token, Long profissionalId, String inicio, String fim) throws Exception {
        String resposta = mvc.perform(post("/profissionais/" + profissionalId + "/bloqueios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeBloqueio(inicio, fim, "Folga")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    // ---------- atalhos da fase 3A ----------

    /** Cadastro feito pela equipe (ADMIN ou RECEPCAO), sem login. O e-mail pode ser null. */
    protected Long cadastrarCliente(String token, String nome, String telefone, String email) throws Exception {
        String corpo = email == null
                ? "{\"nome\":\"%s\",\"telefone\":\"%s\"}".formatted(nome, telefone)
                : "{\"nome\":\"%s\",\"telefone\":\"%s\",\"email\":\"%s\"}".formatted(nome, telefone, email);
        String resposta = mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    /** O cliente cria a própria conta (rota pública) e o método devolve o id da ficha. */
    protected Long autocadastrarCliente(String codigoEmpresa, String nome, String telefone, String email)
            throws Exception {
        String resposta = mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro(codigoEmpresa, nome, telefone, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idDe(resposta);
    }

    // ---------- atalhos da fase 3B ----------

    /** A próxima segunda-feira na hora de Brasília: sempre no futuro, com qualquer data de execução. */
    protected static String naSegunda(String hora) {
        return LocalDate.now(ZoneId.of("America/Sao_Paulo")).with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                + "T" + hora + ":00-03:00";
    }

    /** clienteId pode ser null: o cliente logado marca para si. */
    protected static String corpoDeAgendamento(Long profissionalId, Long servicoId, Long clienteId, String inicio) {
        return """
                {"profissionalId":%d,"servicoId":%d,"clienteId":%d,"inicio":"%s"}
                """.formatted(profissionalId, servicoId, clienteId, inicio);
    }

    protected ResultActions pedirAgendamento(
            String token, Long profissionalId, Long servicoId, Long clienteId, String inicio) throws Exception {
        return mvc.perform(post("/agendamentos").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpoDeAgendamento(profissionalId, servicoId, clienteId, inicio)));
    }

    protected Long agendar(String token, Long profissionalId, Long servicoId, Long clienteId, String inicio)
            throws Exception {
        return idDe(pedirAgendamento(token, profissionalId, servicoId, clienteId, inicio)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected static String corpoDeAutocadastro(String codigoEmpresa, String nome, String telefone, String email) {
        return """
                {"codigoEmpresa":"%s","nome":"%s","telefone":"%s","email":"%s","senha":"%s"}
                """.formatted(codigoEmpresa, nome, telefone, email, SENHA_PADRAO);
    }

    protected static String corpoDeHorario(int dia, String inicio, String fim) {
        return """
                {"diaDaSemana":%d,"horaInicio":"%s","horaFim":"%s"}
                """.formatted(dia, inicio, fim);
    }

    protected static String corpoDeBloqueio(String inicio, String fim, String motivo) {
        return """
                {"inicio":"%s","fim":"%s","motivo":"%s"}
                """.formatted(inicio, fim, motivo);
    }

    protected static Long idDe(String respostaJson) {
        Number id = JsonPath.read(respostaJson, "$.id");
        return id.longValue();
    }
}
