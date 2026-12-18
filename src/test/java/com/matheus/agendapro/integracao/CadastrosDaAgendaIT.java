package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class CadastrosDaAgendaIT extends IntegracaoBase {

    private String admin;

    @BeforeEach
    void criarEmpresa() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
    }

    // ---------- serviços ----------

    @Test
    void deveCadastrarBuscarAtualizarEListarServicos() throws Exception {
        Long corte = cadastrarServico(admin, "Corte feminino", 60, "80.5");

        mvc.perform(get("/servicos/" + corte).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Corte feminino"))
                .andExpect(jsonPath("$.duracaoMinutos").value(60))
                .andExpect(jsonPath("$.preco").value(80.5))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(put("/servicos/" + corte).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte e finalização\",\"duracaoMinutos\":75,\"preco\":95}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Corte e finalização"))
                .andExpect(jsonPath("$.duracaoMinutos").value(75))
                .andExpect(jsonPath("$.ativo").value(true));

        assertThat(jdbc.queryForObject("SELECT preco::text FROM servico WHERE id = ?", String.class, corte))
                .isEqualTo("95.00");
    }

    @Test
    void deveListarServicosOrdenadosPorNomeEFiltrarPorAtivo() throws Exception {
        cadastrarServico(admin, "Escova", 40, "50");
        cadastrarServico(admin, "Barba", 20, "30");
        Long hidratacao = cadastrarServico(admin, "Hidratação", 45, "70");
        mvc.perform(put("/servicos/" + hidratacao).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Hidratação\",\"duracaoMinutos\":45,\"preco\":70,\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Barba", "Escova", "Hidratação")));
        mvc.perform(get("/servicos").param("ativo", "true").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Barba", "Escova")));
        mvc.perform(get("/servicos").param("ativo", "false").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Hidratação")));
    }

    @Test
    void deveRecusarNomeDeServicoRepetidoMesmoComOutraCaixaMasAceitarEmOutraEmpresa() throws Exception {
        cadastrarServico(admin, "Corte", 30, "40");

        mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"CORTE\",\"duracaoMinutos\":30,\"preco\":40}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("NOME_DE_SERVICO_EM_USO"));
        assertThat(contar("SELECT count(*) FROM servico")).isEqualTo(1);

        String outraEmpresa = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        cadastrarServico(outraEmpresa, "Corte", 30, "40");
        assertThat(contar("SELECT count(*) FROM servico WHERE lower(nome) = 'corte'")).isEqualTo(2);
    }

    @Test
    void deveRecusarAtualizarParaONomeDeOutroServico() throws Exception {
        cadastrarServico(admin, "Corte", 30, "40");
        Long escova = cadastrarServico(admin, "Escova", 40, "50");

        mvc.perform(put("/servicos/" + escova).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"corte\",\"duracaoMinutos\":40,\"preco\":50}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("NOME_DE_SERVICO_EM_USO"));
    }

    @Test
    void deveDeixarOServicoManterOProprioNomeAoSerAtualizado() throws Exception {
        Long corte = cadastrarServico(admin, "Corte", 30, "40");

        mvc.perform(put("/servicos/" + corte).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"corte\",\"duracaoMinutos\":35,\"preco\":45}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("corte"))
                .andExpect(jsonPath("$.duracaoMinutos").value(35));
    }

    @Test
    void deveRecusarServicoComDuracaoOuPrecoInvalidos() throws Exception {
        for (String corpo : new String[] {
                "{\"nome\":\"A\",\"duracaoMinutos\":4,\"preco\":10}",
                "{\"nome\":\"A\",\"duracaoMinutos\":721,\"preco\":10}",
                "{\"nome\":\"A\",\"duracaoMinutos\":30,\"preco\":-0.01}",
                "{\"nome\":\"A\",\"duracaoMinutos\":30,\"preco\":10.999}",
                "{\"duracaoMinutos\":30,\"preco\":10}"}) {
            mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        }
        assertThat(contar("SELECT count(*) FROM servico")).isZero();
    }

    @Test
    void deveAceitarServicoGratuitoEOsLimitesDeDuracao() throws Exception {
        cadastrarServico(admin, "Avaliação", 5, "0");
        cadastrarServico(admin, "Dia de noiva", 720, "1500.00");

        assertThat(contar("SELECT count(*) FROM servico")).isEqualTo(2);
    }

    // ---------- profissionais ----------

    @Test
    void deveCadastrarProfissionalSemLoginEOutroComLogin() throws Exception {
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");

        Long semLogin = cadastrarProfissional(admin, "Caio Freelancer", null);
        Long comLogin = cadastrarProfissional(admin, "Bia Lima", usuarioBia);

        mvc.perform(get("/profissionais/" + semLogin).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.servicoIds").isEmpty());
        mvc.perform(get("/profissionais/" + comLogin).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(usuarioBia));
    }

    @Test
    void deveRecusarUsuarioQueNaoTemPapelProfissional() throws Exception {
        Long recepcao = cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        Long idDoAdmin = jdbc.queryForObject("SELECT id FROM usuario WHERE email = 'ana@email.com'", Long.class);

        for (Long usuarioId : new Long[] {recepcao, idDoAdmin}) {
            mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":\"Fulano\",\"usuarioId\":" + usuarioId + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        }
        assertThat(contar("SELECT count(*) FROM profissional")).isZero();
    }

    @Test
    void deveRecusarUsuarioQueNaoExiste() throws Exception {
        mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fulano\",\"usuarioId\":9999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRecusarLigarOMesmoUsuarioAOutroProfissional() throws Exception {
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        cadastrarProfissional(admin, "Bia Lima", usuarioBia);

        mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outra Bia\",\"usuarioId\":" + usuarioBia + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_JA_VINCULADO"));
        assertThat(contar("SELECT count(*) FROM profissional")).isEqualTo(1);
    }

    @Test
    void deveDeixarOProfissionalSerAtualizadoSemBaterNoProprioVinculo() throws Exception {
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        Long bia = cadastrarProfissional(admin, "Bia", usuarioBia);

        mvc.perform(put("/profissionais/" + bia).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia Lima\",\"usuarioId\":" + usuarioBia + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Bia Lima"))
                .andExpect(jsonPath("$.usuarioId").value(usuarioBia));
    }

    @Test
    void deveDesligarOLoginQuandoOUsuarioIdVemEmBrancoEInativarSemApagar() throws Exception {
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        Long bia = cadastrarProfissional(admin, "Bia", usuarioBia);

        mvc.perform(put("/profissionais/" + bia).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").value(false));

        assertThat(contar("SELECT count(*) FROM profissional WHERE id = ? AND usuario_id IS NULL AND NOT ativo", bia))
                .isEqualTo(1);
        mvc.perform(get("/profissionais").param("ativo", "true").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/profissionais").param("ativo", "false").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void deveDefinirOsServicosDoProfissionalTrocandoSoOQueMudou() throws Exception {
        Long corte = cadastrarServico(admin, "Corte", 30, "40");
        Long escova = cadastrarServico(admin, "Escova", 40, "50");
        Long barba = cadastrarServico(admin, "Barba", 20, "30");
        Long bia = cadastrarProfissional(admin, "Bia", null);

        vincularServicos(admin, bia, corte, escova);
        assertThat(servicosDe(bia)).containsExactlyInAnyOrder(corte, escova);

        // repetir o mesmo conjunto, em outra ordem e com id repetido, não pode bater na unicidade
        vincularServicos(admin, bia, escova, corte, corte);
        assertThat(servicosDe(bia)).containsExactlyInAnyOrder(corte, escova);

        vincularServicos(admin, bia, escova, barba);
        assertThat(servicosDe(bia)).containsExactlyInAnyOrder(escova, barba);

        mvc.perform(get("/profissionais/" + bia).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.servicoIds").value(
                        contains(Math.toIntExact(Math.min(escova, barba)), Math.toIntExact(Math.max(escova, barba)))));

        vincularServicos(admin, bia);
        assertThat(servicosDe(bia)).isEmpty();
    }

    @Test
    void deveMostrarOsServicosDeCadaProfissionalNaListagem() throws Exception {
        Long corte = cadastrarServico(admin, "Corte", 30, "40");
        Long escova = cadastrarServico(admin, "Escova", 40, "50");
        Long bia = cadastrarProfissional(admin, "Bia", null);
        cadastrarProfissional(admin, "Caio", null);
        vincularServicos(admin, bia, corte, escova);

        mvc.perform(get("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Bia", "Caio")))
                .andExpect(jsonPath("$.conteudo[0].servicoIds.length()").value(2))
                .andExpect(jsonPath("$.conteudo[1].servicoIds").isEmpty());
    }

    // ---------- horários de trabalho ----------

    @Test
    void deveCadastrarHorariosEListarOrdenadosPorDiaEHora() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        cadastrarHorario(admin, bia, 3, "13:00", "18:00");
        cadastrarHorario(admin, bia, 1, "14:00", "18:00");
        cadastrarHorario(admin, bia, 1, "08:00", "12:00");

        mvc.perform(get("/profissionais/" + bia + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo[*].diaDaSemana").value(contains(1, 1, 3)))
                .andExpect(jsonPath("$.conteudo[*].horaInicio").value(contains("08:00", "14:00", "13:00")))
                .andExpect(jsonPath("$.conteudo[0].horaFim").value("12:00"));
    }

    @Test
    void deveRecusarHorarioQueSobrepoeEAceitarOQueApenasEncosta() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        cadastrarHorario(admin, bia, 1, "09:00", "12:00");

        for (String[] intervalo : new String[][] {{"11:00", "13:00"}, {"08:00", "09:30"}, {"09:30", "10:30"}, {"08:00", "18:00"}, {"09:00", "12:00"}}) {
            mvc.perform(post("/profissionais/" + bia + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpoDeHorario(1, intervalo[0], intervalo[1])))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.codigo").value("HORARIO_SOBREPOSTO"));
        }
        // encostar no fim ou no começo não é sobrepor
        cadastrarHorario(admin, bia, 1, "12:00", "14:00");
        cadastrarHorario(admin, bia, 1, "07:00", "09:00");

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE profissional_id = ?", bia)).isEqualTo(3);
    }

    @Test
    void deveAceitarOMesmoIntervaloEmOutroDiaEParaOutroProfissional() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        Long caio = cadastrarProfissional(admin, "Caio", null);
        cadastrarHorario(admin, bia, 1, "09:00", "12:00");

        cadastrarHorario(admin, bia, 2, "09:00", "12:00");
        cadastrarHorario(admin, caio, 1, "09:00", "12:00");

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho")).isEqualTo(3);
    }

    @Test
    void deveRecusarHorarioInvalido() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);

        for (String corpo : new String[] {
                corpoDeHorario(1, "12:00", "12:00"),
                corpoDeHorario(1, "13:00", "09:00"),
                corpoDeHorario(0, "09:00", "12:00"),
                corpoDeHorario(8, "09:00", "12:00"),
                corpoDeHorario(1, "9h", "12:00"),
                "{\"diaDaSemana\":1,\"horaInicio\":\"09:00\"}"}) {
            mvc.perform(post("/profissionais/" + bia + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest());
        }
        assertThat(contar("SELECT count(*) FROM horario_de_trabalho")).isZero();
    }

    @Test
    void deveGuardarAsHorasExatamenteComoForamInformadas() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);

        Long horario = cadastrarHorario(admin, bia, 6, "08:30", "23:59");

        assertThat(jdbc.queryForObject(
                "SELECT to_char(hora_inicio, 'HH24:MI') || '-' || to_char(hora_fim, 'HH24:MI') FROM horario_de_trabalho WHERE id = ?",
                String.class, horario)).isEqualTo("08:30-23:59");
    }

    @Test
    void deveRemoverUmHorarioEDepoisPoderCadastrarOMesmoDeNovo() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        Long horario = cadastrarHorario(admin, bia, 1, "09:00", "12:00");

        mvc.perform(delete("/profissionais/" + bia + "/horarios/" + horario).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        assertThat(contar("SELECT count(*) FROM horario_de_trabalho")).isZero();

        cadastrarHorario(admin, bia, 1, "09:00", "12:00");
        mvc.perform(delete("/profissionais/" + bia + "/horarios/" + horario).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("HORARIO_NAO_ENCONTRADO"));
    }

    @Test
    void naoDeveApagarHorarioDeUmProfissionalPelaRotaDeOutro() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        Long caio = cadastrarProfissional(admin, "Caio", null);
        Long horarioDaBia = cadastrarHorario(admin, bia, 1, "09:00", "12:00");

        mvc.perform(delete("/profissionais/" + caio + "/horarios/" + horarioDaBia).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE id = ?", horarioDaBia)).isEqualTo(1);
    }

    // ---------- bloqueios ----------

    @Test
    void deveGuardarOBloqueioEmUtcQualquerQueSejaOFusoInformado() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);

        mvc.perform(post("/profissionais/" + bia + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeBloqueio("2026-12-20T09:00:00-03:00", "2026-12-20T18:00:00-03:00", "  Consulta  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").value("Consulta"))
                .andExpect(jsonPath("$.profissionalId").value(bia));

        assertThat(jdbc.queryForObject(
                "SELECT to_char(inicio AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI') || '/' "
                        + "|| to_char(fim AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI') FROM bloqueio",
                String.class)).isEqualTo("2026-12-20T12:00/2026-12-20T21:00");
    }

    @Test
    void deveListarOsBloqueiosOrdenadosPeloInicioEAceitarBloqueiosQueSeCruzam() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        cadastrarBloqueio(admin, bia, "2026-12-24T00:00:00-03:00", "2026-12-26T00:00:00-03:00");
        cadastrarBloqueio(admin, bia, "2026-12-20T00:00:00-03:00", "2026-12-25T00:00:00-03:00");

        mvc.perform(get("/profissionais/" + bia + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo[*].motivo").value(contains("Folga", "Folga")));
        assertThat(jdbc.queryForObject(
                "SELECT to_char(min(inicio) AT TIME ZONE 'UTC', 'DD') FROM bloqueio", String.class)).isEqualTo("20");
    }

    @Test
    void deveGuardarMotivoEmBrancoComoNulo() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);

        mvc.perform(post("/profissionais/" + bia + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-12-20T09:00:00-03:00\",\"fim\":\"2026-12-20T10:00:00-03:00\",\"motivo\":\"   \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivo").doesNotExist());

        assertThat(contar("SELECT count(*) FROM bloqueio WHERE motivo IS NULL")).isEqualTo(1);
    }

    @Test
    void deveRecusarBloqueioInvalido() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);

        for (String corpo : new String[] {
                corpoDeBloqueio("2026-12-20T09:00:00-03:00", "2026-12-20T09:00:00-03:00", "x"),
                corpoDeBloqueio("2026-12-20T10:00:00-03:00", "2026-12-20T09:00:00-03:00", "x"),
                corpoDeBloqueio("2026-12-20", "2026-12-21", "x"),
                "{\"inicio\":\"2026-12-20T09:00:00-03:00\"}"}) {
            mvc.perform(post("/profissionais/" + bia + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest());
        }
        assertThat(contar("SELECT count(*) FROM bloqueio")).isZero();
    }

    @Test
    void deveRemoverUmBloqueio() throws Exception {
        Long bia = cadastrarProfissional(admin, "Bia", null);
        Long bloqueio = cadastrarBloqueio(admin, bia, "2026-12-20T09:00:00-03:00", "2026-12-20T10:00:00-03:00");

        mvc.perform(delete("/profissionais/" + bia + "/bloqueios/" + bloqueio).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/profissionais/" + bia + "/bloqueios/" + bloqueio).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("BLOQUEIO_NAO_ENCONTRADO"));
        assertThat(contar("SELECT count(*) FROM bloqueio")).isZero();
    }

    // ---------- parâmetros ----------

    @Test
    void deveRecusarIdQueNaoENumeroEPaginacaoInvalida() throws Exception {
        mvc.perform(get("/servicos/abc").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        mvc.perform(get("/profissionais/abc/horarios").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/servicos").param("tamanho", "101").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    // ---------- apoio ----------

    private List<Long> servicosDe(Long profissionalId) {
        return jdbc.queryForList(
                "SELECT servico_id FROM profissional_servico WHERE profissional_id = ?", Long.class, profissionalId);
    }
}
