package com.matheus.agendapro.auth.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.auth.dto.LoginRequest;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.auth.service.AuthService;
import com.matheus.agendapro.auth.service.RecuperacaoDeSenhaService;
import com.matheus.agendapro.shared.excecao.CredenciaisInvalidasException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final String LOGIN_VALIDO =
            "{\"codigoEmpresa\":\"studio-aurora\",\"email\":\"ana@email.com\",\"senha\":\"senha-forte-123\"}";

    @Mock
    private AuthService service;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(service, mock(RecuperacaoDeSenhaService.class)))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveRetornarOTokenNoLogin() throws Exception {
        when(service.login(new LoginRequest("studio-aurora", "ana@email.com", "senha-forte-123")))
                .thenReturn(new TokenResponse("Bearer", "jwt-de-teste", 3600));

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.token").value("jwt-de-teste"))
                .andExpect(jsonPath("$.expiraEmSegundos").value(3600));
    }

    @Test
    void deveRetornar401QuandoAsCredenciaisSaoInvalidas() throws Exception {
        when(service.login(new LoginRequest("studio-aurora", "ana@email.com", "senha-forte-123")))
                .thenThrow(new CredenciaisInvalidasException());

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_VALIDO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void deveExigirOsTresCamposDoLogin() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems("codigoEmpresa", "email", "senha")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarLoginSemCorpo() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_INVALIDO"));

        verifyNoInteractions(service);
    }
}
