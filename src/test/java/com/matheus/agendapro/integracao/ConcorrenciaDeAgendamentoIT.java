package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * A prova do projeto: requisições de verdade, soltas ao mesmo tempo, contra um PostgreSQL de verdade.
 * Repetido de propósito, porque uma corrida que passa uma vez pode ter passado por sorte.
 */
class ConcorrenciaDeAgendamentoIT extends IntegracaoBase {

    private static final int PEDIDOS = 8;

    private String admin;
    private Long profissional;
    private Long servico;
    private final List<Long> clientes = new ArrayList<>();

    @BeforeEach
    void montarSalao() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        servico = cadastrarServico(admin, "Corte", 30, "40.00");
        profissional = cadastrarProfissional(admin, "Bia Lima", null);
        vincularServicos(admin, profissional, servico);
        cadastrarHorario(admin, profissional, 1, "09:00", "12:00");
        for (int i = 0; i < PEDIDOS; i++) {
            clientes.add(cadastrarCliente(admin, "Cliente " + i, "1198765432" + i, null));
        }
    }

    @RepeatedTest(10)
    void soUmaDasRequisicoesFicaComOHorario() throws Exception {
        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        for (Long cliente : clientes) {
            pedidos.add(() -> marcar(cliente, "10:00"));
        }

        exigirUmVencedor(soltarJuntas(pedidos), "HORARIO_OCUPADO");
        assertThat(contar("SELECT count(*) FROM agendamento")).isEqualTo(1);
    }

    @RepeatedTest(10)
    void iniciosDiferentesQueSeCruzamTambemDisputam() throws Exception {
        exigirUmVencedor(soltarJuntas(List.of(
                () -> marcar(clientes.get(0), "10:00"),
                () -> marcar(clientes.get(1), "10:15"))), "HORARIO_OCUPADO");
        assertThat(contar("SELECT count(*) FROM agendamento")).isEqualTo(1);
    }

    @RepeatedTest(10)
    void bloqueioEAgendamentoNuncaFicamOsDois() throws Exception {
        List<MockHttpServletResponse> respostas = soltarJuntas(List.of(
                () -> marcar(clientes.get(0), "10:00"),
                () -> bloquear("10:00", "11:00")));

        assertThat(respostas).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
        assertThat(contar("SELECT (SELECT count(*) FROM agendamento) + (SELECT count(*) FROM bloqueio)")).isEqualTo(1);
    }

    // Os dois testes abaixo não dependem de sorte: a primeira transação fica aberta de propósito enquanto a
    // segunda requisição chega. Sem a trava no profissional, a segunda não enxergaria a primeira e gravaria.

    @Test
    void oBloqueioEsperaOAgendamentoEmAndamentoEDepoisERecusado() throws Exception {
        MockHttpServletResponse resposta = responderComTransacaoAberta(
                "SELECT id FROM profissional WHERE id = ? FOR SHARE",
                """
                INSERT INTO agendamento
                    (empresa_id, profissional_id, cliente_id, servico_id, inicio, fim, preco, status, criado_em)
                SELECT empresa_id, id, %d, %d, '%s', '%s', 40, 'AGENDADO', now() FROM profissional WHERE id = ?
                """.formatted(clientes.get(0), servico, naSegunda("10:00"), naSegunda("10:30")),
                () -> bloquear("10:00", "11:00"));

        assertThat(resposta.getStatus()).isEqualTo(409);
        assertThat(resposta.getContentAsString()).contains("BLOQUEIO_SOBRE_AGENDAMENTO");
    }

    @Test
    void oAgendamentoEsperaOBloqueioEmAndamentoEDepoisERecusado() throws Exception {
        MockHttpServletResponse resposta = responderComTransacaoAberta(
                "SELECT id FROM profissional WHERE id = ? FOR UPDATE",
                """
                INSERT INTO bloqueio (empresa_id, profissional_id, inicio, fim, criado_em)
                SELECT empresa_id, id, '%s', '%s', now() FROM profissional WHERE id = ?
                """.formatted(naSegunda("10:00"), naSegunda("11:00")),
                () -> marcar(clientes.get(0), "10:00"));

        assertThat(resposta.getStatus()).isEqualTo(409);
        assertThat(resposta.getContentAsString()).contains("HORARIO_OCUPADO");
    }

    // ---------- apoio ----------

    private MockHttpServletResponse marcar(Long cliente, String hora) throws Exception {
        return pedirAgendamento(admin, profissional, servico, cliente, naSegunda(hora)).andReturn().getResponse();
    }

    private MockHttpServletResponse bloquear(String inicio, String fim) throws Exception {
        return mvc.perform(post("/profissionais/" + profissional + "/bloqueios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeBloqueio(naSegunda(inicio), naSegunda(fim), "Folga")))
                .andReturn().getResponse();
    }

    /** Trava e grava numa transação, solta a requisição, confere que ela espera e só então confirma a transação. */
    private MockHttpServletResponse responderComTransacaoAberta(
            String trava, String gravacao, Callable<MockHttpServletResponse> requisicao) throws Exception {
        try (ExecutorService thread = Executors.newSingleThreadExecutor();
                Connection conexao = jdbc.getDataSource().getConnection()) {
            conexao.setAutoCommit(false);
            try (PreparedStatement travar = conexao.prepareStatement(trava);
                    PreparedStatement gravar = conexao.prepareStatement(gravacao)) {
                travar.setLong(1, profissional);
                travar.execute();
                gravar.setLong(1, profissional);
                gravar.executeUpdate();

                Future<MockHttpServletResponse> resposta = thread.submit(requisicao);
                assertThatThrownBy(() -> resposta.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
                conexao.commit();
                return resposta.get(30, TimeUnit.SECONDS);
            } finally {
                conexao.rollback();
                conexao.setAutoCommit(true);
            }
        }
    }

    private static void exigirUmVencedor(List<MockHttpServletResponse> respostas, String codigoDosOutros)
            throws Exception {
        assertThat(respostas).filteredOn(resposta -> resposta.getStatus() == 201).hasSize(1);
        for (MockHttpServletResponse resposta : respostas) {
            if (resposta.getStatus() != 201) {
                assertThat(resposta.getStatus()).isEqualTo(409);
                assertThat(resposta.getContentAsString()).contains(codigoDosOutros);
            }
        }
    }

    /** Todas as threads esperam na mesma largada, para as requisições chegarem o mais juntas possível. */
    private static List<MockHttpServletResponse> soltarJuntas(List<Callable<MockHttpServletResponse>> pedidos)
            throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(pedidos.size())) {
            List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
            for (Callable<MockHttpServletResponse> pedido : pedidos) {
                futuros.add(threads.submit(() -> {
                    largada.await();
                    return pedido.call();
                }));
            }
            largada.countDown();
            List<MockHttpServletResponse> respostas = new ArrayList<>();
            for (Future<MockHttpServletResponse> futuro : futuros) {
                respostas.add(futuro.get(30, TimeUnit.SECONDS));
            }
            return respostas;
        }
    }
}
