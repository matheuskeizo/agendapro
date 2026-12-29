package com.matheus.agendapro.agendamento.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.agendamento.dto.HorariosLivresResponse;
import com.matheus.agendapro.agendamento.service.DisponibilidadeService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class HorariosLivresControllerTest {

    @Mock
    private DisponibilidadeService service;
    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new HorariosLivresController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveListarComAEmpresaDoToken() throws Exception {
        LocalDate dia = LocalDate.of(2027, 1, 4);
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.CLIENTE));
        when(service.livres(3L, 10L, 5L, dia)).thenReturn(
                new HorariosLivresResponse(10L, 5L, dia, List.of(Instant.parse("2027-01-04T12:00:00Z"))));

        mockMvc.perform(get("/profissionais/10/horarios-livres?servicoId=5&dia=2027-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicios.length()").value(1));
    }

    @Test
    void deveRecusarDiaForaDoFormatoEServicoAusente() throws Exception {
        mockMvc.perform(get("/profissionais/10/horarios-livres?servicoId=5&dia=04/01/2027"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/profissionais/10/horarios-livres?dia=2027-01-04"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        verifyNoInteractions(service);
    }
}
