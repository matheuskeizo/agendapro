package com.matheus.agendapro.agendamento.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.agendamento.dto.AgendamentoResponse;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;
import com.matheus.agendapro.agendamento.service.AgendamentoService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class AgendamentoControllerTest {

    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, 3L, Papel.ADMIN);
    private static final Instant INICIO = Instant.parse("2027-01-04T12:00:00Z");
    private static final AgendamentoResponse RESPOSTA = new AgendamentoResponse(7L, 10L, "Bia Lima", 20L, "Joana Dias",
            5L, "Corte", INICIO, INICIO.plusSeconds(1800), new BigDecimal("40.00"), StatusDoAgendamento.AGENDADO);

    @Mock
    private AgendamentoService service;
    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AgendamentoController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveAgendarERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.agendar(eq(ADMIN), argThat(pedido -> pedido.inicio().toInstant().equals(INICIO)
                && pedido.clienteId() == 20L))).thenReturn(RESPOSTA);

        mockMvc.perform(post("/agendamentos").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"profissionalId\":10,\"servicoId\":5,\"clienteId\":20,\"inicio\":\"2027-01-04T09:00:00-03:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("AGENDADO"));
    }

    @Test
    void deveExigirProfissionalServicoEInicio() throws Exception {
        mockMvc.perform(post("/agendamentos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("profissionalId", "servicoId", "inicio")));
        mockMvc.perform(post("/agendamentos/7/remarcar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("inicio")));

        verifyNoInteractions(service);
    }

    @Test
    void deveListarOPeriodoPedido() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.listar(ADMIN, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 10), 10L, 0, 50))
                .thenReturn(new PaginaResponse<>(List.of(RESPOSTA), 0, 50, 1, 1));

        mockMvc.perform(get("/agendamentos?de=2027-01-04&ate=2027-01-10&profissionalId=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].clienteNome").value("Joana Dias"));
    }

    @Test
    void deveLigarCadaRotaASuaAcao() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);

        mockMvc.perform(get("/agendamentos/7")).andExpect(status().isOk());
        mockMvc.perform(post("/agendamentos/7/cancelar")).andExpect(status().isOk());
        mockMvc.perform(post("/agendamentos/7/concluir")).andExpect(status().isOk());
        mockMvc.perform(post("/agendamentos/7/faltou")).andExpect(status().isOk());
        mockMvc.perform(post("/agendamentos/7/remarcar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"inicio\":\"2027-01-04T09:00:00-03:00\"}")).andExpect(status().isOk());

        verify(service).buscar(ADMIN, 7L);
        verify(service).cancelar(ADMIN, 7L);
        verify(service).concluir(ADMIN, 7L);
        verify(service).marcarFalta(ADMIN, 7L);
        verify(service).remarcar(eq(ADMIN), eq(7L), any());
    }
}
