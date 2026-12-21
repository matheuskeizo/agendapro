package com.matheus.agendapro.cliente.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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

import com.matheus.agendapro.cliente.dto.CadastroDeClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.service.ClienteService;
import com.matheus.agendapro.shared.excecao.EmailJaCadastradoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;

@ExtendWith(MockitoExtension.class)
class CadastroDeClienteControllerTest {

    private static final String VALIDO = """
            {"codigoEmpresa":"studio-aurora","nome":"Joana Dias","telefone":"(11) 98765-4321",
             "email":"joana@email.com","senha":"senha-forte-123"}
            """;

    private static final CadastroDeClienteRequest PEDIDO = new CadastroDeClienteRequest(
            "studio-aurora", "Joana Dias", "(11) 98765-4321", "joana@email.com", "senha-forte-123");

    @Mock
    private ClienteService service;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CadastroDeClienteController(service))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCriarAContaERetornar201SemDevolverASenha() throws Exception {
        when(service.autocadastrar(PEDIDO))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", "joana@email.com", 20L, true));

        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.usuarioId").value(20))
                .andExpect(content().string(not(containsString("senha"))));
    }

    @Test
    void deveRetornar404QuandoOCodigoDaEmpresaNaoExiste() throws Exception {
        when(service.autocadastrar(PEDIDO)).thenThrow(RecursoNaoEncontradoException.empresa());

        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("EMPRESA_NAO_ENCONTRADA"));
    }

    @Test
    void deveRetornar409QuandoOEmailJaEstaCadastrado() throws Exception {
        when(service.autocadastrar(PEDIDO)).thenThrow(new EmailJaCadastradoException());

        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));
    }

    @Test
    void deveListarOsCamposInvalidosSemChamarOService() throws Exception {
        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo",
                        hasItems("codigoEmpresa", "nome", "telefone", "email", "senha")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarSenhaCurtaEmailMalFormadoEEmailAusente() throws Exception {
        for (String corpo : new String[] {
                """
                {"codigoEmpresa":"studio-aurora","nome":"Joana","telefone":"11987654321",
                 "email":"joana@email.com","senha":"curta"}
                """,
                """
                {"codigoEmpresa":"studio-aurora","nome":"Joana","telefone":"11987654321",
                 "email":"isto-nao-e-email","senha":"senha-forte-123"}
                """,
                """
                {"codigoEmpresa":"studio-aurora","nome":"Joana","telefone":"11987654321",
                 "senha":"senha-forte-123"}
                """}) {
            mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        }

        verifyNoInteractions(service);
    }
}
