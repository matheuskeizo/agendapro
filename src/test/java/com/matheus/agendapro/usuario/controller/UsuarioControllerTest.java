package com.matheus.agendapro.usuario.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.EmailJaCadastradoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.dto.UsuarioRequest;
import com.matheus.agendapro.usuario.dto.UsuarioResponse;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.service.UsuarioService;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T13:00:00Z");
    private static final String VALIDO =
            "{\"nome\":\"Bia Lima\",\"email\":\"bia@email.com\",\"senha\":\"senha-forte-123\",\"papel\":\"PROFISSIONAL\"}";

    @Mock
    private UsuarioService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UsuarioController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCadastrarNaEmpresaDoTokenERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new UsuarioRequest("Bia Lima", "bia@email.com", "senha-forte-123", Papel.PROFISSIONAL)))
                .thenReturn(new UsuarioResponse(20L, "Bia Lima", "bia@email.com", Papel.PROFISSIONAL, true, AGORA));

        mockMvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.papel").value("PROFISSIONAL"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void deveListarObrigatoriamenteNaEmpresaDoTokenComPaginacaoPadrao() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.listar(3L, null, 0, 20)).thenReturn(new PaginaResponse<>(
                List.of(new UsuarioResponse(1L, "Ana Souza", "ana@email.com", Papel.ADMIN, true, AGORA)), 0, 20, 1, 1));

        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].email").value("ana@email.com"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(1));
    }

    @Test
    void devePassarPaginaETamanhoDaQueryString() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.listar(3L, null, 2, 5)).thenReturn(new PaginaResponse<>(List.of(), 2, 5, 11, 3));

        mockMvc.perform(get("/usuarios").param("pagina", "2").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(2))
                .andExpect(jsonPath("$.tamanho").value(5));

        verify(service).listar(3L, null, 2, 5);
    }

    @Test
    void deveRetornar400QuandoAPaginacaoEInvalida() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.listar(3L, null, 0, 500)).thenThrow(new ParametroInvalidoException("tamanho fora do limite"));

        mockMvc.perform(get("/usuarios").param("tamanho", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRetornar409QuandoOEmailJaExisteNaEmpresa() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new UsuarioRequest("Bia Lima", "bia@email.com", "senha-forte-123", Papel.PROFISSIONAL)))
                .thenThrow(new EmailJaCadastradoException());

        mockMvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));
    }

    @Test
    void deveListarOsCamposInvalidosNoCadastro() throws Exception {
        mockMvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems("nome", "email", "senha", "papel")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarPapelQueNaoExiste() throws Exception {
        mockMvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content(VALIDO.replace("PROFISSIONAL", "DONO_DO_MUNDO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CORPO_INVALIDO"));

        verifyNoInteractions(service);
    }
}
