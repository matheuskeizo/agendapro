package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.matheus.agendapro.notificacao.service.CarteiroService;
import com.matheus.agendapro.notificacao.service.LembreteService;

/** Os e-mails e a lista de espera, conferidos na caixa de entrada do Mailpit. Expediente: segunda, 9h às 10h. */
class NotificacoesIT extends IntegracaoBase {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Autowired
    private CarteiroService carteiro;
    @Autowired
    private LembreteService lembretes;

    private String admin;
    private String joana;
    private String nina;
    private Long bia;
    private Long corte;

    @BeforeEach
    void montarSalao() throws Exception {
        HTTP.send(HttpRequest.newBuilder(URI.create(enderecoDoMailpit() + "/api/v1/messages")).DELETE().build(),
                HttpResponse.BodyHandlers.discarding());
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        corte = cadastrarServico(admin, "Corte", 60, "80.00");
        bia = cadastrarProfissional(admin, "Bia Lima", null);
        vincularServicos(admin, bia, corte);
        cadastrarHorario(admin, bia, 1, "09:00", "10:00");
        joana = cliente("Joana Dias", "joana@email.com");
        nina = cliente("Nina Lopes", "nina@email.com");
    }

    // ---------- e-mails do agendamento ----------

    @Test
    void agendarECancelarMandamUmEmailCada() throws Exception {
        Long id = agendar(joana, bia, corte, null, naSegunda("09:00"));
        carteiro.enviarPendentes();
        carteiro.enviarPendentes();
        assertThat(assuntosDe("joana@email.com")).containsExactly("Horário confirmado");
        assertThat(textoDoUltimo()).contains("Joana Dias", "Corte", "Bia Lima", "às 09:00", "Studio studio-aurora");

        acao(joana, id, "cancelar").andExpect(status().isOk());
        carteiro.enviarPendentes();
        assertThat(assuntosDe("joana@email.com")).containsExactlyInAnyOrder("Horário confirmado", "Horário cancelado");
    }

    @Test
    void quemNaoTemEmailNaoRecebeNadaENaoAtrapalha() throws Exception {
        Long semEmail = cadastrarCliente(admin, "Maria Souza", "1133334444", null);

        agendar(admin, bia, corte, semEmail, naSegunda("09:00"));

        assertThat(contar("SELECT count(*) FROM notificacao")).isZero();
    }

    @Test
    void agendamentoRecusadoNaoMandaEmail() throws Exception {
        agendar(joana, bia, corte, null, naSegunda("09:00"));
        pedirAgendamento(nina, bia, corte, null, naSegunda("09:00")).andExpect(status().isConflict());

        carteiro.enviarPendentes();
        assertThat(assuntosDe("nina@email.com")).isEmpty();
    }

    @Test
    void doisCarteirosAoMesmoTempoNaoRepetemEmail() throws Exception {
        agendar(joana, bia, corte, null, naSegunda("09:00"));

        CompletableFuture.allOf(
                CompletableFuture.runAsync(carteiro::enviarPendentes),
                CompletableFuture.runAsync(carteiro::enviarPendentes)).join();

        assertThat(assuntosDe("joana@email.com")).hasSize(1);
    }

    // ---------- lembrete ----------

    @Test
    void oLembreteSaiUmaVezMesmoRodandoDuasVezes() throws Exception {
        Long id = agendar(joana, bia, corte, null, naSegunda("09:00"));
        marcadoHaDiasParaDaquiA(id, "20 hours");

        lembretes.enfileirar();
        lembretes.enfileirar();
        carteiro.enviarPendentes();

        assertThat(assuntosDe("joana@email.com").stream().filter("Lembrete do seu horário"::equals)).hasSize(1);
    }

    @Test
    void naoLembraODistanteOCanceladoNemOMarcadoEmCimaDaHora() throws Exception {
        Long id = agendar(joana, bia, corte, null, naSegunda("09:00"));

        marcadoHaDiasParaDaquiA(id, "30 hours");
        lembretes.enfileirar();
        marcadoHaDiasParaDaquiA(id, "20 hours");
        jdbc.update("UPDATE agendamento SET status = 'CANCELADO'");
        lembretes.enfileirar();
        // a confirmação acabou de sair: um lembrete junto seria repetição
        jdbc.update("UPDATE agendamento SET status = 'AGENDADO'");
        jdbc.update("UPDATE notificacao SET criada_em = now()");
        lembretes.enfileirar();

        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'LEMBRETE'")).isZero();
    }

    // ---------- lista de espera ----------

    @Test
    void quemEsperaEAvisadoQuandoAbreVagaEFicaComEla() throws Exception {
        Long daJoana = agendar(joana, bia, corte, null, naSegunda("09:00"));
        esperar(nina).andExpect(status().isCreated()).andExpect(jsonPath("$.profissionalNome").value("Bia Lima"));

        acao(joana, daJoana, "cancelar").andExpect(status().isOk());
        carteiro.enviarPendentes();
        assertThat(assuntosDe("nina@email.com")).containsExactly("Abriu um horário");
        assertThat(textoDoUltimo("nina@email.com")).contains("/marcar?profissionalId=" + bia);

        agendar(nina, bia, corte, null, naSegunda("09:00"));
        assertThat(contar("SELECT count(*) FROM espera")).isZero();
        assertThat(contar("SELECT count(*) FROM agendamento WHERE da_espera AND status = 'AGENDADO'")).isEqualTo(1);
    }

    @Test
    void quemMarcaSemTerSidoAvisadoSaiDaEsperaMasNaoContaComoRecuperado() throws Exception {
        esperar(nina).andExpect(status().isCreated());

        agendar(nina, bia, corte, null, naSegunda("09:00"));

        assertThat(contar("SELECT count(*) FROM espera")).isZero();
        assertThat(contar("SELECT count(*) FROM agendamento WHERE da_espera")).isZero();
    }

    @Test
    void remarcarTambemAbreVaga() throws Exception {
        cadastrarHorario(admin, bia, 1, "13:00", "14:00");
        Long daJoana = agendar(joana, bia, corte, null, naSegunda("09:00"));
        esperar(nina).andExpect(status().isCreated());

        mvc.perform(post("/agendamentos/" + daJoana + "/remarcar").header(HttpHeaders.AUTHORIZATION, bearer(joana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"inicio\":\"" + naSegunda("13:00") + "\"}"))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'VAGA' AND destinatario = 'nina@email.com'"))
                .isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'REMARCACAO'")).isEqualTo(1);
    }

    @Test
    void removerUmaFolgaAvisaQuemEsperavaPorQualquerDiaDela() throws Exception {
        String vespera = LocalDate.parse(dia()).minusDays(1) + "T08:00:00-03:00";
        String fimDaFolga = LocalDate.parse(dia()).plusDays(7) + "T08:00:00-03:00";
        Long ferias = cadastrarBloqueio(admin, bia, vespera, fimDaFolga);
        Long reuniao = cadastrarBloqueio(admin, bia, naSegunda("09:30"), naSegunda("10:00"));
        esperar(nina).andExpect(status().isCreated());

        removerBloqueio(ferias);
        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'VAGA'")).as("a reunião ainda ocupa").isZero();

        removerBloqueio(reuniao);
        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'VAGA' AND destinatario = 'nina@email.com'"))
                .isEqualTo(1);
    }

    @Test
    void naoAvisaQuandoOServicoNaoCabeOuFoiDesativadoMasOCancelamentoVale() throws Exception {
        Long daJoana = agendar(joana, bia, corte, null, naSegunda("09:00"));
        esperar(nina).andExpect(status().isCreated());
        jdbc.update("UPDATE servico SET ativo = false WHERE id = ?", corte);

        acao(joana, daJoana, "cancelar").andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM notificacao WHERE tipo = 'VAGA'")).isZero();
        assertThat(contar("SELECT count(*) FROM agendamento WHERE status = 'CANCELADO'")).isEqualTo(1);
    }

    @Test
    void aListaDeEsperaRecusaRepetidoDiaSemExpedienteEDiaPassado() throws Exception {
        esperar(nina).andExpect(status().isCreated());
        esperar(nina).andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("JA_NA_ESPERA"));
        esperar(joana, "2020-01-06").andExpect(status().isBadRequest());
        String terca = java.time.LocalDate.parse(dia()).plusDays(1).toString();
        esperar(joana, terca).andExpect(status().isBadRequest());
        esperar(admin).andExpect(status().isForbidden());
    }

    @Test
    void cadaClienteSoVeESaiDaPropriaEspera() throws Exception {
        Long id = idDe(esperar(nina).andReturn().getResponse().getContentAsString());

        mvc.perform(get("/espera").header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/espera/" + id).header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("ESPERA_NAO_ENCONTRADA"));
        mvc.perform(get("/espera").header(HttpHeaders.AUTHORIZATION, bearer(nina)))
                .andExpect(jsonPath("$[0].servicoNome").value("Corte"));
        mvc.perform(delete("/espera/" + id).header(HttpHeaders.AUTHORIZATION, bearer(nina)))
                .andExpect(status().isNoContent());
    }

    // ---------- apoio ----------

    private String cliente(String nome, String email) throws Exception {
        autocadastrarCliente("studio-aurora", nome, "11987654321", email);
        return entrar("studio-aurora", email, SENHA_PADRAO);
    }

    private ResultActions acao(String token, Long id, String acao) throws Exception {
        return mvc.perform(post("/agendamentos/" + id + "/" + acao).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private void removerBloqueio(Long id) throws Exception {
        mvc.perform(delete("/profissionais/" + bia + "/bloqueios/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
    }

    private ResultActions esperar(String token) throws Exception {
        return esperar(token, dia());
    }

    private ResultActions esperar(String token, String dia) throws Exception {
        return mvc.perform(post("/espera").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"profissionalId\":%d,\"servicoId\":%d,\"dia\":\"%s\"}".formatted(bia, corte, dia)));
    }

    private static String dia() {
        return naSegunda("09:00").substring(0, 10);
    }

    /** Finge que o horário foi marcado há dias, mexendo direto no banco. */
    private void marcadoHaDiasParaDaquiA(Long id, String intervalo) {
        jdbc.update("UPDATE agendamento SET inicio = now() + ?::interval, fim = now() + ?::interval + interval '1 hour' "
                + "WHERE id = ?", intervalo, intervalo, id);
        jdbc.update("UPDATE notificacao SET criada_em = now() - interval '5 days', "
                + "inicio = (SELECT inicio FROM agendamento WHERE id = ?)", id);
    }

    private static List<String> assuntosDe(String email) throws Exception {
        return JsonPath.read(mailpit("/api/v1/messages"), "$.messages[?(@.To[0].Address == '" + email + "')].Subject");
    }

    private static String textoDoUltimo() throws Exception {
        return JsonPath.read(mailpit("/api/v1/message/latest"), "$.Text");
    }

    private static String textoDoUltimo(String email) throws Exception {
        List<String> ids = JsonPath.read(
                mailpit("/api/v1/messages"), "$.messages[?(@.To[0].Address == '" + email + "')].ID");
        return JsonPath.read(mailpit("/api/v1/message/" + ids.getFirst()), "$.Text");
    }

    private static String mailpit(String caminho) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(enderecoDoMailpit() + caminho)).build(),
                HttpResponse.BodyHandlers.ofString()).body();
    }
}
