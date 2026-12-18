package com.matheus.agendapro.empresa.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.empresa.dto.CadastroDeEmpresaRequest;
import com.matheus.agendapro.empresa.dto.EmpresaCriadaResponse;
import com.matheus.agendapro.empresa.dto.EmpresaResponse;
import com.matheus.agendapro.empresa.service.EmpresaService;
import com.matheus.agendapro.shared.excecao.CodigoDeEmpresaEmUsoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.dto.UsuarioResponse;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class EmpresaControllerTest {

    private static final String VALIDO = corpo("studio-aurora", "America/Sao_Paulo", "ana@email.com", "senha-forte-123");

    @Mock
    private EmpresaService service;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new EmpresaController(service))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCadastrarERetornar201SemSenha() throws Exception {
        Instant agora = Instant.parse("2026-12-15T13:00:00Z");
        when(service.cadastrar(new CadastroDeEmpresaRequest(
                "Studio Aurora", "studio-aurora", "America/Sao_Paulo", "Ana Souza", "ana@email.com", "senha-forte-123")))
                .thenReturn(new EmpresaCriadaResponse(
                        new EmpresaResponse(1L, "studio-aurora", "Studio Aurora", "America/Sao_Paulo", agora),
                        new UsuarioResponse(10L, "Ana Souza", "ana@email.com", Papel.ADMIN, true, agora)));

        mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.empresa.id").value(1))
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"))
                .andExpect(jsonPath("$.admin.id").value(10))
                .andExpect(jsonPath("$.admin.papel").value("ADMIN"))
                .andExpect(jsonPath("$.admin.senha").doesNotExist())
                .andExpect(jsonPath("$.admin.senhaHash").doesNotExist());
    }

    @Test
    void deveListarTodosOsCamposInvalidos() throws Exception {
        mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems(
                        "nomeEmpresa", "codigo", "fusoHorario", "nomeAdmin", "email", "senha")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarCodigoForaDoFormato() throws Exception {
        for (String codigo : new String[] {"Studio-Aurora", "studio aurora", "-studio", "studio-", "studio--aurora", "ab"}) {
            mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(codigo, "America/Sao_Paulo", "ana@email.com", "senha-forte-123")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erros[*].campo", hasItems("codigo")));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarEmailMalFormadoESenhaCurta() throws Exception {
        mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("studio-aurora", "America/Sao_Paulo", "nao-e-email", "curta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("email", "senha")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar409QuandoOCodigoJaExiste() throws Exception {
        when(service.cadastrar(any())).thenThrow(new CodigoDeEmpresaEmUsoException());

        mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CODIGO_DE_EMPRESA_EM_USO"));
    }

    @Test
    void deveRetornar400QuandoOFusoNaoEValido() throws Exception {
        when(service.cadastrar(any())).thenThrow(new ParametroInvalidoException("Fuso horário inválido."));

        mockMvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    private static String corpo(String codigo, String fuso, String email, String senha) {
        return """
                {"nomeEmpresa":"Studio Aurora","codigo":"%s","fusoHorario":"%s",
                 "nomeAdmin":"Ana Souza","email":"%s","senha":"%s"}
                """.formatted(codigo, fuso, email, senha);
    }
}
