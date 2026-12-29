package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** O caminho inteiro do agendamento pela API, com os quatro papéis. Expediente: segunda, das 9h às 12h. */
class AgendamentosIT extends IntegracaoBase {

    private String admin;
    private String recepcao;
    private String bia;
    private String caio;
    private String joana;
    private Long agendaDaBia;
    private Long agendaDoCaio;
    private Long corte;
    private Long fichaDaJoana;
    private Long maria;

    @BeforeEach
    void montarSalao() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long usuarioBia = cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        Long usuarioCaio = cadastrarUsuario(admin, "Caio Reis", "caio@email.com", "PROFISSIONAL");
        cadastrarUsuario(admin, "Dani Recepção", "dani@email.com", "RECEPCAO");
        corte = cadastrarServico(admin, "Corte", 30, "40.00");
        agendaDaBia = cadastrarProfissional(admin, "Bia Lima", usuarioBia);
        agendaDoCaio = cadastrarProfissional(admin, "Caio Reis", usuarioCaio);
        for (Long profissional : List.of(agendaDaBia, agendaDoCaio)) {
            vincularServicos(admin, profissional, corte);
            cadastrarHorario(admin, profissional, 1, "09:00", "12:00");
        }
        maria = cadastrarCliente(admin, "Maria Souza", "1133334444", null);
        fichaDaJoana = autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");

        recepcao = entrar("studio-aurora", "dani@email.com", SENHA_PADRAO);
        bia = entrar("studio-aurora", "bia@email.com", SENHA_PADRAO);
        caio = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);
        joana = entrar("studio-aurora", "joana@email.com", SENHA_PADRAO);
    }

    // ---------- horários livres ----------

    @Test
    void deveTirarDosHorariosLivresOQueFoiBloqueadoEOQueFoiMarcado() throws Exception {
        livres(joana).andExpect(jsonPath("$.inicios", hasSize(11)));

        cadastrarBloqueio(admin, agendaDaBia, naSegunda("09:00"), naSegunda("10:00"));
        agendar(joana, agendaDaBia, corte, null, naSegunda("11:00"));

        // sobram 10:00, 10:15, 10:30 e 11:30
        livres(joana).andExpect(jsonPath("$.inicios", hasSize(4)));
    }

    // ---------- agendar ----------

    @Test
    void cadaPapelMarcaDoSeuJeito() throws Exception {
        agendar(admin, agendaDaBia, corte, maria, naSegunda("09:00"));
        agendar(recepcao, agendaDaBia, corte, maria, naSegunda("09:30"));
        agendar(bia, agendaDaBia, corte, maria, naSegunda("10:00"));
        agendar(joana, agendaDaBia, corte, null, naSegunda("10:30"));

        assertThat(contar("SELECT count(*) FROM agendamento")).isEqualTo(4);
        assertThat(contar("SELECT count(*) FROM agendamento WHERE cliente_id = ?", fichaDaJoana)).isEqualTo(1);
        pedirAgendamento(caio, agendaDaBia, corte, maria, naSegunda("11:00")).andExpect(status().isForbidden());
        pedirAgendamento(joana, agendaDaBia, corte, maria, naSegunda("11:00")).andExpect(status().isBadRequest());
    }

    @Test
    void ninguemMarcaForaDoExpediente() throws Exception {
        for (String token : List.of(admin, recepcao, bia, joana)) {
            Long cliente = token.equals(joana) ? null : maria;
            for (String hora : List.of("08:30", "11:45", "12:00", "20:00")) {
                pedirAgendamento(token, agendaDaBia, corte, cliente, naSegunda(hora))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
            }
        }
        assertThat(contar("SELECT count(*) FROM agendamento")).isZero();
    }

    @Test
    void deveRecusarHorarioOcupadoMesmoEscritoEmOutroFuso() throws Exception {
        agendar(recepcao, agendaDaBia, corte, maria, naSegunda("09:00"));
        String mesmoInstanteEmUtc = OffsetDateTime.parse(naSegunda("09:00")).toInstant().toString();

        pedirAgendamento(joana, agendaDaBia, corte, null, mesmoInstanteEmUtc)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HORARIO_OCUPADO"));
        // o mesmo horário com outro profissional está livre
        agendar(joana, agendaDoCaio, corte, null, mesmoInstanteEmUtc);
    }

    // ---------- ver ----------

    @Test
    void cadaPapelVeSoOQueLheCabe() throws Exception {
        Long daMaria = agendar(recepcao, agendaDaBia, corte, maria, naSegunda("09:00"));
        agendar(joana, agendaDoCaio, corte, null, naSegunda("09:00"));

        agenda(admin, "").andExpect(jsonPath("$.totalElementos").value(2));
        agenda(recepcao, "&profissionalId=" + agendaDaBia).andExpect(jsonPath("$.totalElementos").value(1));
        agenda(joana, "").andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].clienteNome").value("Joana Dias"));
        agenda(bia, "").andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].clienteNome").value("Maria Souza"))
                .andExpect(jsonPath("$.conteudo[0].clienteId").doesNotExist());
        agenda(bia, "&profissionalId=" + agendaDoCaio).andExpect(status().isForbidden());

        ver(joana, daMaria).andExpect(status().isNotFound());
        ver(caio, daMaria).andExpect(status().isForbidden());
        ver(bia, daMaria).andExpect(status().isOk());
    }

    // ---------- cancelar e remarcar ----------

    @Test
    void cancelarLiberaOHorarioENaoSeRepete() throws Exception {
        Long daJoana = agendar(joana, agendaDaBia, corte, null, naSegunda("09:00"));

        acao(joana, daJoana, "cancelar").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
        acao(joana, daJoana, "cancelar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("AGENDAMENTO_ENCERRADO"));
        agendar(recepcao, agendaDaBia, corte, maria, naSegunda("09:00"));
    }

    @Test
    void emCimaDaHoraSoAEquipeCancela() throws Exception {
        Long daJoana = agendar(joana, agendaDaBia, corte, null, naSegunda("09:00"));
        mudarParaDaquiA(daJoana, "1 hour");

        acao(joana, daJoana, "cancelar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ANTECEDENCIA_MINIMA"));
        remarcar(joana, daJoana, naSegunda("10:00")).andExpect(status().isConflict());
        acao(recepcao, daJoana, "cancelar").andExpect(status().isOk());
    }

    @Test
    void remarcarPodeCruzarOProprioHorarioMasNaoODeOutro() throws Exception {
        Long daJoana = agendar(joana, agendaDaBia, corte, null, naSegunda("09:00"));
        agendar(recepcao, agendaDaBia, corte, maria, naSegunda("10:00"));

        remarcar(joana, daJoana, naSegunda("09:15")).andExpect(status().isOk());
        remarcar(joana, daJoana, naSegunda("09:45")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HORARIO_OCUPADO"));
        remarcar(joana, daJoana, naSegunda("13:00")).andExpect(status().isBadRequest());

        assertThat(contar("SELECT count(*) FROM agendamento WHERE id = ? AND inicio = ?::timestamptz",
                daJoana, naSegunda("09:15"))).isEqualTo(1);
    }

    @Test
    void mudarOServicoNaoMudaOQueJaFoiMarcado() throws Exception {
        Long daJoana = agendar(joana, agendaDaBia, corte, null, naSegunda("09:00"));
        mvc.perform(put("/servicos/" + corte).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"duracaoMinutos\":60,\"preco\":90,\"ativo\":false}"))
                .andExpect(status().isOk());

        remarcar(joana, daJoana, naSegunda("11:30")).andExpect(status().isOk()).andExpect(jsonPath("$.preco").value(40.00));
        assertThat(contar("SELECT count(*) FROM agendamento WHERE fim - inicio = interval '30 minutes'")).isEqualTo(1);
    }

    // ---------- encerrar ----------

    @Test
    void aEquipeEncerraDepoisDoInicio() throws Exception {
        Long daJoana = agendar(joana, agendaDaBia, corte, null, naSegunda("09:00"));
        Long daMaria = agendar(recepcao, agendaDaBia, corte, maria, naSegunda("10:00"));

        acao(bia, daJoana, "concluir").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("AGENDAMENTO_NAO_INICIADO"));
        mudarParaDaquiA(daJoana, "-1 hour");
        mudarParaDaquiA(daMaria, "-2 hours");

        acao(joana, daJoana, "concluir").andExpect(status().isForbidden());
        acao(caio, daJoana, "concluir").andExpect(status().isForbidden());
        acao(bia, daJoana, "concluir").andExpect(jsonPath("$.status").value("CONCLUIDO"));
        acao(recepcao, daMaria, "faltou").andExpect(jsonPath("$.status").value("FALTOU"));
    }

    // ---------- bloqueio contra agendamento ----------

    @Test
    void naoDeveBloquearPorCimaDeUmAgendamentoAtivo() throws Exception {
        Long daMaria = agendar(recepcao, agendaDaBia, corte, maria, naSegunda("10:00"));

        pedirBloqueio(naSegunda("10:15"), naSegunda("11:00")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("BLOQUEIO_SOBRE_AGENDAMENTO"));
        pedirBloqueio(naSegunda("10:30"), naSegunda("11:00")).andExpect(status().isCreated());

        acao(recepcao, daMaria, "cancelar").andExpect(status().isOk());
        pedirBloqueio(naSegunda("10:00"), naSegunda("10:30")).andExpect(status().isCreated());
    }

    // ---------- consultas de apoio às telas ----------

    @Test
    void deveListarSoOsBloqueiosQueCruzamOPeriodo() throws Exception {
        cadastrarBloqueio(admin, agendaDaBia, naSegunda("09:00"), naSegunda("10:00"));
        cadastrarBloqueio(admin, agendaDaBia, naSegunda("11:00"), naSegunda("12:00"));
        String de = OffsetDateTime.parse(naSegunda("09:30")).toInstant().toString();
        String ate = OffsetDateTime.parse(naSegunda("11:00")).toInstant().toString();

        bloqueios("?de=" + de + "&ate=" + ate).andExpect(jsonPath("$.totalElementos").value(1));
        bloqueios("").andExpect(jsonPath("$.totalElementos").value(2));
        bloqueios("?de=" + de).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void aEquipeProcuraClientesSoPeloNomeSemVerContato() throws Exception {
        String outroAdmin = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        cadastrarCliente(outroAdmin, "Maria da Outra", "21987654321", null);
        Long desativada = cadastrarCliente(admin, "Maria Antiga", "1133335555", null);
        jdbc.update("UPDATE cliente SET ativo = false WHERE id = ?", desativada);

        nomes(bia, "mar").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Maria Souza"))
                .andExpect(jsonPath("$[0].id").value(maria))
                .andExpect(jsonPath("$[0].telefone").doesNotExist());
        // uma letra só devolveria a clientela inteira aos poucos
        nomes(bia, "m").andExpect(status().isBadRequest());
        nomes(joana, "mar").andExpect(status().isForbidden());
    }

    // ---------- apoio ----------

    private ResultActions bloqueios(String filtro) throws Exception {
        return mvc.perform(get("/profissionais/" + agendaDaBia + "/bloqueios" + filtro)
                .header(HttpHeaders.AUTHORIZATION, bearer(bia)));
    }

    private ResultActions nomes(String token, String busca) throws Exception {
        return mvc.perform(get("/clientes/nomes?busca=" + busca).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions livres(String token) throws Exception {
        return mvc.perform(get("/profissionais/" + agendaDaBia + "/horarios-livres?servicoId=" + corte + "&dia=" + dia())
                .header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());
    }

    private ResultActions agenda(String token, String filtro) throws Exception {
        return mvc.perform(get("/agendamentos?de=" + dia() + "&ate=" + dia() + filtro)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions ver(String token, Long id) throws Exception {
        return mvc.perform(get("/agendamentos/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions acao(String token, Long id, String acao) throws Exception {
        return mvc.perform(post("/agendamentos/" + id + "/" + acao).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions remarcar(String token, Long id, String inicio) throws Exception {
        return mvc.perform(post("/agendamentos/" + id + "/remarcar").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"inicio\":\"" + inicio + "\"}"));
    }

    private ResultActions pedirBloqueio(String inicio, String fim) throws Exception {
        return mvc.perform(post("/profissionais/" + agendaDaBia + "/bloqueios")
                .header(HttpHeaders.AUTHORIZATION, bearer(bia))
                .contentType(MediaType.APPLICATION_JSON).content(corpoDeBloqueio(inicio, fim, "Folga")));
    }

    /** Desloca o agendamento direto no banco: pela API não dá para marcar no passado nem fora do expediente. */
    private void mudarParaDaquiA(Long id, String intervalo) {
        jdbc.update("UPDATE agendamento SET inicio = now() + ?::interval, fim = now() + ?::interval + interval '30 minutes' "
                + "WHERE id = ?", intervalo, intervalo, id);
    }

    private static String dia() {
        return naSegunda("09:00").substring(0, 10);
    }
}
