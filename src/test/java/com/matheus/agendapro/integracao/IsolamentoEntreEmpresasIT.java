package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

/**
 * O teste que mais importa num sistema com várias empresas: quem é da empresa B nunca enxerga, altera
 * ou apaga nada da empresa A, e a resposta é igual à de um id que não existe (404).
 */
class IsolamentoEntreEmpresasIT extends IntegracaoBase {

    private String adminA;
    private String adminB;
    private String biaDaA;
    private Long usuarioBiaA;
    private Long servicoA;
    private Long profissionalA;
    private Long horarioA;
    private Long bloqueioA;
    private Long servicoB;
    private Long profissionalB;
    private Long clienteA;
    private Long clienteB;

    @BeforeEach
    void montarDuasEmpresas() throws Exception {
        adminA = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        adminB = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");

        usuarioBiaA = cadastrarUsuario(adminA, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        servicoA = cadastrarServico(adminA, "Corte", 30, "40");
        profissionalA = cadastrarProfissional(adminA, "Bia Lima", usuarioBiaA);
        vincularServicos(adminA, profissionalA, servicoA);
        horarioA = cadastrarHorario(adminA, profissionalA, 1, "09:00", "12:00");
        bloqueioA = cadastrarBloqueio(adminA, profissionalA, "2026-12-20T09:00:00-03:00", "2026-12-20T10:00:00-03:00");
        biaDaA = entrar("studio-aurora", "bia@email.com", SENHA_PADRAO);

        servicoB = cadastrarServico(adminB, "Escova", 40, "50");
        profissionalB = cadastrarProfissional(adminB, "Caio Reis", null);

        clienteA = cadastrarCliente(adminA, "Joana Dias", "11987654321", "joana@email.com");
        clienteB = cadastrarCliente(adminB, "Marta Reis", "21987654321", null);
    }

    // ---------- serviços ----------

    @Test
    void naoDeveVerNemAlterarServicoDeOutraEmpresa() throws Exception {
        mvc.perform(get("/servicos/" + servicoA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("SERVICO_NAO_ENCONTRADO"));
        mvc.perform(put("/servicos/" + servicoA).header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Invadido\",\"duracaoMinutos\":30,\"preco\":1,\"ativo\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("SERVICO_NAO_ENCONTRADO"));

        assertThat(contar("SELECT count(*) FROM servico WHERE id = ? AND nome = 'Corte' AND ativo", servicoA)).isEqualTo(1);
    }

    @Test
    void deveListarSoOsServicosDaPropriaEmpresa() throws Exception {
        mvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(adminA)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Corte")));
        mvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Escova")));
    }

    @Test
    void aEmpresaNoCorpoNuncaDecideADonaDoServico() throws Exception {
        Long empresaB = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        // com ou sem rejeitar o campo extra, o serviço nunca pode cair na empresa indicada no corpo
        mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(adminA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Plantado\",\"duracaoMinutos\":30,\"preco\":1,\"empresaId\":" + empresaB + "}"));

        assertThat(contar("SELECT count(*) FROM servico WHERE nome = 'Plantado' AND empresa_id = ?", empresaB)).isZero();
    }

    // ---------- profissionais ----------

    @Test
    void naoDeveVerNemAlterarProfissionalDeOutraEmpresa() throws Exception {
        mvc.perform(get("/profissionais/" + profissionalA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        mvc.perform(put("/profissionais/" + profissionalA).header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Invadida\",\"ativo\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        mvc.perform(put("/profissionais/" + profissionalA + "/servicos").header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"servicoIds\":[]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));

        assertThat(contar("SELECT count(*) FROM profissional WHERE id = ? AND nome = 'Bia Lima' AND ativo", profissionalA)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM profissional_servico WHERE profissional_id = ?", profissionalA)).isEqualTo(1);
    }

    @Test
    void deveListarSoOsProfissionaisDaPropriaEmpresa() throws Exception {
        mvc.perform(get("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Caio Reis")));
    }

    @Test
    void naoDeveLigarProfissionalAUsuarioDeOutraEmpresa() throws Exception {
        mvc.perform(post("/profissionais").header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Sequestro\",\"usuarioId\":" + usuarioBiaA + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        mvc.perform(put("/profissionais/" + profissionalB).header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Caio Reis\",\"usuarioId\":" + usuarioBiaA + "}"))
                .andExpect(status().isBadRequest());

        assertThat(contar("SELECT count(*) FROM profissional WHERE usuario_id = ?", usuarioBiaA)).isEqualTo(1);
    }

    @Test
    void naoDeveVincularServicoDeOutraEmpresaAoProprioProfissional() throws Exception {
        mvc.perform(put("/profissionais/" + profissionalB + "/servicos").header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoIds\":[" + servicoB + "," + servicoA + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        assertThat(contar("SELECT count(*) FROM profissional_servico WHERE profissional_id = ?", profissionalB)).isZero();
    }

    // ---------- horários e bloqueios ----------

    @Test
    void naoDeveVerCriarNemApagarHorariosDeProfissionalDeOutraEmpresa() throws Exception {
        mvc.perform(get("/profissionais/" + profissionalA + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        mvc.perform(post("/profissionais/" + profissionalA + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoDeHorario(2, "09:00", "12:00")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/profissionais/" + profissionalA + "/horarios/" + horarioA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound());

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE empresa_id = (SELECT empresa_id FROM profissional WHERE id = ?)", profissionalA))
                .isEqualTo(1);
    }

    @Test
    void naoDeveApagarHorarioDeOutraEmpresaPelaRotaDoProprioProfissional() throws Exception {
        // o profissional da rota é da empresa B, o horário é da A: precisa dar 404 e o horário continuar lá
        mvc.perform(delete("/profissionais/" + profissionalB + "/horarios/" + horarioA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("HORARIO_NAO_ENCONTRADO"));
        mvc.perform(delete("/profissionais/" + profissionalB + "/bloqueios/" + bloqueioA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("BLOQUEIO_NAO_ENCONTRADO"));

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE id = ?", horarioA)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM bloqueio WHERE id = ?", bloqueioA)).isEqualTo(1);
    }

    @Test
    void naoDeveVerCriarNemApagarBloqueiosDeProfissionalDeOutraEmpresa() throws Exception {
        mvc.perform(get("/profissionais/" + profissionalA + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        mvc.perform(post("/profissionais/" + profissionalA + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeBloqueio("2026-12-21T09:00:00-03:00", "2026-12-21T10:00:00-03:00", "x")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/profissionais/" + profissionalA + "/bloqueios/" + bloqueioA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound());

        assertThat(contar("SELECT count(*) FROM bloqueio")).isEqualTo(1);
    }

    @Test
    void oProfissionalDeUmaEmpresaNaoMexeNaAgendaDeOutra() throws Exception {
        // a Bia (empresa A) tenta o profissional da empresa B: 404, como se não existisse
        mvc.perform(post("/profissionais/" + profissionalB + "/horarios").header(HttpHeaders.AUTHORIZATION, bearer(biaDaA))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoDeHorario(2, "09:00", "12:00")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/profissionais/" + profissionalB + "/bloqueios").header(HttpHeaders.AUTHORIZATION, bearer(biaDaA)))
                .andExpect(status().isNotFound());

        assertThat(contar("SELECT count(*) FROM horario_de_trabalho WHERE profissional_id = ?", profissionalB)).isZero();
    }

    // ---------- clientes ----------

    @Test
    void naoDeveVerNemAlterarClienteDeOutraEmpresa() throws Exception {
        mvc.perform(get("/clientes/" + clienteA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));
        mvc.perform(put("/clientes/" + clienteA).header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Invadida\",\"telefone\":\"11900000000\",\"ativo\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));

        // e vale nos dois sentidos
        mvc.perform(get("/clientes/" + clienteB).header(HttpHeaders.AUTHORIZATION, bearer(adminA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));

        assertThat(contar("SELECT count(*) FROM cliente WHERE id = ? AND nome = 'Joana Dias' AND ativo", clienteA))
                .isEqualTo(1);
    }

    @Test
    void deveListarEBuscarSoOsClientesDaPropriaEmpresa() throws Exception {
        mvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(adminA)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Joana Dias")));
        mvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Marta Reis")));
        // a busca por nome também fica dentro da empresa
        mvc.perform(get("/clientes").param("busca", "joana").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void oAutocadastroCaiSoNaEmpresaDoCodigoInformado() throws Exception {
        autocadastrarCliente("studio-luna", "Nina Prado", "21911112222", "nina@email.com");

        mvc.perform(get("/clientes").param("busca", "nina").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/clientes").param("busca", "nina").header(HttpHeaders.AUTHORIZATION, bearer(adminA)))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void oClienteLogadoSoEnxergaAPropriaFichaMesmoComOutroClienteIgualEmOutraEmpresa() throws Exception {
        autocadastrarCliente("studio-aurora", "Nina Prado", "11911112222", "nina@email.com");
        autocadastrarCliente("studio-luna", "Nina Prado", "21911112222", "nina@email.com");
        String ninaDaA = entrar("studio-aurora", "nina@email.com", SENHA_PADRAO);

        mvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(ninaDaA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").value("11911112222"));
    }

    @Test
    void obancoRecusaClienteLigadoALoginDeOutraEmpresa() {
        Long empresaB = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO cliente (empresa_id, nome, telefone, usuario_id, ativo, criado_em) "
                        + "VALUES (?, 'X', '11987654321', ?, true, now())", empresaB, usuarioBiaA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- 404 igual para "é de outra empresa" e "não existe" ----------

    @Test
    void aRespostaParaOIdDeOutraEmpresaDeveSerIgualAUmIdQueNaoExiste() throws Exception {
        String deOutraEmpresa = mvc.perform(get("/profissionais/" + profissionalA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String inexistente = mvc.perform(get("/profissionais/999999").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        // só o timestamp e o caminho (instance) mudam; o que diz o erro tem de ser idêntico
        for (String campo : new String[] {"$.status", "$.title", "$.detail", "$.codigo"}) {
            Object deOutra = JsonPath.read(deOutraEmpresa, campo);
            Object semRegistro = JsonPath.read(inexistente, campo);
            assertThat(deOutra).as(campo).isEqualTo(semRegistro);
        }
    }

    // ---------- a segunda barreira: o próprio banco ----------

    @Test
    void obancoRecusaHorarioDeProfissionalCujaEmpresaNaoConfere() {
        Long empresaB = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO horario_de_trabalho (empresa_id, profissional_id, dia_da_semana, hora_inicio, hora_fim) "
                        + "VALUES (?, ?, 2, '09:00', '12:00')", empresaB, profissionalA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO bloqueio (empresa_id, profissional_id, inicio, fim, criado_em) "
                        + "VALUES (?, ?, now(), now() + interval '1 hour', now())", empresaB, profissionalA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void obancoRecusaVinculoEntreProfissionalEServicoDeEmpresasDiferentes() {
        Long empresaB = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO profissional_servico (empresa_id, profissional_id, servico_id) VALUES (?, ?, ?)",
                empresaB, profissionalB, servicoA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void obancoRecusaProfissionalLigadoAUsuarioDeOutraEmpresa() {
        Long empresaB = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO profissional (empresa_id, nome, usuario_id, ativo, criado_em) VALUES (?, 'X', ?, true, now())",
                empresaB, usuarioBiaA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- agendamentos ----------

    @Test
    void naoDeveVerNemMexerNoAgendamentoDeOutraEmpresa() throws Exception {
        Long agendamentoA = agendar(adminA, profissionalA, servicoA, clienteA, naSegunda("09:00"));

        mvc.perform(get("/agendamentos/" + agendamentoA).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("AGENDAMENTO_NAO_ENCONTRADO"));
        for (String acao : new String[] {"cancelar", "concluir", "faltou", "remarcar"}) {
            mvc.perform(post("/agendamentos/" + agendamentoA + "/" + acao).header(HttpHeaders.AUTHORIZATION, bearer(adminB))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"inicio\":\"" + naSegunda("10:00") + "\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.codigo").value("AGENDAMENTO_NAO_ENCONTRADO"));
        }

        assertThat(contar("SELECT count(*) FROM agendamento WHERE id = ? AND status = 'AGENDADO' AND inicio = ?::timestamptz",
                agendamentoA, naSegunda("09:00"))).isEqualTo(1);
    }

    @Test
    void naoDeveAgendarComDadosDeOutraEmpresa() throws Exception {
        vincularServicos(adminB, profissionalB, servicoB);
        cadastrarHorario(adminB, profissionalB, 1, "09:00", "12:00");

        pedirAgendamento(adminB, profissionalA, servicoB, clienteB, naSegunda("09:00"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        pedirAgendamento(adminB, profissionalB, servicoA, clienteB, naSegunda("09:00"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("SERVICO_NAO_ENCONTRADO"));
        pedirAgendamento(adminB, profissionalB, servicoB, clienteA, naSegunda("09:00"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));

        assertThat(contar("SELECT count(*) FROM agendamento")).isZero();
    }

    @Test
    void naoDeveVazarAgendaNemHorariosLivresDeOutraEmpresa() throws Exception {
        agendar(adminA, profissionalA, servicoA, clienteA, naSegunda("09:00"));
        String dia = naSegunda("09:00").substring(0, 10);

        mvc.perform(get("/agendamentos?de=" + dia + "&ate=" + dia).header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/agendamentos?de=" + dia + "&ate=" + dia + "&profissionalId=" + profissionalA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/profissionais/" + profissionalA + "/horarios-livres?servicoId=" + servicoA + "&dia=" + dia)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isNotFound());
    }
}
