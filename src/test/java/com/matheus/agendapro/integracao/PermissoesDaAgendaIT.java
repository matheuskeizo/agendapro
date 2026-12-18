package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * As duas camadas de permissão juntas, com token de verdade: o papel e a rota (SegurancaConfig) e o
 * "só a própria agenda" do profissional (AcessoAoProfissional).
 */
class PermissoesDaAgendaIT extends IntegracaoBase {

    private static final String BLOQUEIO_VALIDO =
            "{\"inicio\":\"2026-12-20T09:00:00-03:00\",\"fim\":\"2026-12-20T10:00:00-03:00\",\"motivo\":\"x\"}";

    private String admin;
    private String bia;
    private String caio;
    private String recepcao;
    private Long profissionalDaBia;
    private Long profissionalDoCaio;
    private Long profissionalSemLogin;
    private Long horarioDoCaio;
    private Long bloqueioDoCaio;

    @BeforeEach
    void montarEmpresa() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        Long usuarioCaio = cadastrarUsuario(admin, "Caio Reis", "caio@email.com", "PROFISSIONAL");
        cadastrarUsuario(admin, "Dani Recepção", "dani@email.com", "RECEPCAO");
        profissionalDaBia = cadastrarProfissional(admin, "Bia Lima", usuarioBia);
        profissionalDoCaio = cadastrarProfissional(admin, "Caio Reis", usuarioCaio);
        profissionalSemLogin = cadastrarProfissional(admin, "Eva Freelancer", null);
        horarioDoCaio = cadastrarHorario(admin, profissionalDoCaio, 1, "09:00", "12:00");
        bloqueioDoCaio = cadastrarBloqueio(admin, profissionalDoCaio, "2026-12-20T09:00:00-03:00", "2026-12-20T10:00:00-03:00");

        bia = entrar("studio-aurora", "bia@email.com", SENHA_PADRAO);
        caio = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);
        recepcao = entrar("studio-aurora", "dani@email.com", SENHA_PADRAO);
    }

    // ---------- o profissional na própria agenda ----------

    @Test
    void deveDeixarOProfissionalCriarEApagarOsPropriosHorariosEBloqueios() throws Exception {
        Long horario = cadastrarHorario(bia, profissionalDaBia, 2, "09:00", "12:00");
        Long bloqueio = cadastrarBloqueio(bia, profissionalDaBia, "2026-12-21T09:00:00-03:00", "2026-12-21T10:00:00-03:00");

        mvc.perform(get("/profissionais/" + profissionalDaBia + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(delete("/profissionais/" + profissionalDaBia + "/horarios/" + horario).header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/profissionais/" + profissionalDaBia + "/bloqueios/" + bloqueio).header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isNoContent());
        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE profissional_id = ?", profissionalDaBia)).isZero();
    }

    @Test
    void naoDeveDeixarOProfissionalMexerNaAgendaDeUmColega() throws Exception {
        mvc.perform(post("/profissionais/" + profissionalDoCaio + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoDeHorario(3, "09:00", "12:00")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        mvc.perform(delete("/profissionais/" + profissionalDoCaio + "/horarios/" + horarioDoCaio).header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/profissionais/" + profissionalDoCaio + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content(BLOQUEIO_VALIDO))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/profissionais/" + profissionalDoCaio + "/bloqueios/" + bloqueioDoCaio).header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isForbidden());

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE profissional_id = ?", profissionalDoCaio)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM bloqueio WHERE profissional_id = ?", profissionalDoCaio)).isEqualTo(1);
    }

    @Test
    void deveDeixarOProfissionalVerOsHorariosDoColegaMasNaoOsBloqueios() throws Exception {
        mvc.perform(get("/profissionais/" + profissionalDoCaio + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/profissionais/" + profissionalDoCaio + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Test
    void naoDeveDeixarOProfissionalMexerNaAgendaDeQuemNaoTemLogin() throws Exception {
        mvc.perform(post("/profissionais/" + profissionalSemLogin + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoDeHorario(3, "09:00", "12:00")))
                .andExpect(status().isForbidden());

        // o admin cuida da agenda de quem não tem login
        cadastrarHorario(admin, profissionalSemLogin, 3, "09:00", "12:00");
    }

    @Test
    void naoDeveDeixarOProfissionalCadastrarServicoNemProfissionalNemMudarSeusServicos() throws Exception {
        mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":40}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Clone\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/profissionais/" + profissionalDaBia).header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Bia Chefe\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/profissionais/" + profissionalDaBia + "/servicos").header(HttpHeaders.AUTHORIZATION, bearer(bia))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"servicoIds\":[]}"))
                .andExpect(status().isForbidden());

        assertThat(contar("SELECT count(*) FROM servico")).isZero();
        assertThat(contar("SELECT count(*) FROM profissional")).isEqualTo(3);
        assertThat(contar("SELECT count(*) FROM profissional WHERE nome = 'Bia Chefe'")).isZero();
    }

    @Test
    void deveDeixarQualquerLogadoLerServicosProfissionaisEHorarios() throws Exception {
        for (String token : new String[] {admin, bia, recepcao}) {
            mvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());
            mvc.perform(get("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());
            mvc.perform(get("/profissionais/" + profissionalDoCaio).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isOk());
            mvc.perform(get("/profissionais/" + profissionalDoCaio + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isOk());
        }
    }

    // ---------- a recepção ----------

    @Test
    void deveDeixarARecepcaoLerAAgendaDeTodosMasNaoAlterala() throws Exception {
        mvc.perform(get("/profissionais/" + profissionalDoCaio + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));

        mvc.perform(post("/profissionais/" + profissionalDoCaio + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoDeHorario(3, "09:00", "12:00")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/profissionais/" + profissionalDoCaio + "/horarios/" + horarioDoCaio).header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/profissionais/" + profissionalDoCaio + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON).content(BLOQUEIO_VALIDO))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/profissionais/" + profissionalDoCaio + "/bloqueios/" + bloqueioDoCaio).header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":40}"))
                .andExpect(status().isForbidden());

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM bloqueio")).isEqualTo(1);
    }

    // ---------- o admin ----------

    @Test
    void deveDeixarOAdminMexerNaAgendaDeQualquerProfissionalDaEmpresa() throws Exception {
        Long horario = cadastrarHorario(admin, profissionalDaBia, 4, "09:00", "12:00");
        cadastrarBloqueio(admin, profissionalDaBia, "2026-12-22T09:00:00-03:00", "2026-12-22T10:00:00-03:00");

        mvc.perform(delete("/profissionais/" + profissionalDaBia + "/horarios/" + horario).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
    }

    // ---------- token ----------

    @Test
    void deveExigirTokenNasRotasDaAgenda() throws Exception {
        mvc.perform(get("/servicos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/profissionais")).andExpect(status().isUnauthorized());
        mvc.perform(get("/profissionais/" + profissionalDoCaio + "/horarios")).andExpect(status().isUnauthorized());
        mvc.perform(post("/profissionais/" + profissionalDoCaio + "/bloqueios")
                        .contentType(MediaType.APPLICATION_JSON).content(BLOQUEIO_VALIDO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }
}
