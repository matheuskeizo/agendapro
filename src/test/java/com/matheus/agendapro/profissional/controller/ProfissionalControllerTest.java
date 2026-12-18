package com.matheus.agendapro.profissional.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.matheus.agendapro.profissional.dto.ProfissionalRequest;
import com.matheus.agendapro.profissional.dto.ProfissionalResponse;
import com.matheus.agendapro.profissional.dto.ServicosDoProfissionalRequest;
import com.matheus.agendapro.profissional.service.ProfissionalService;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class ProfissionalControllerTest {

    @Mock
    private ProfissionalService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProfissionalController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCadastrarNaEmpresaDoTokenERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new ProfissionalRequest("Bia Lima", 21L, null)))
                .thenReturn(new ProfissionalResponse(10L, "Bia Lima", 21L, true, List.of()));

        mockMvc.perform(post("/profissionais").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia Lima\",\"usuarioId\":21}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.usuarioId").value(21))
                .andExpect(jsonPath("$.servicoIds").isEmpty());
    }

    @Test
    void deveListarComPaginacaoPadrao() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.CLIENTE));
        when(service.listar(3L, null, 0, 20)).thenReturn(new PaginaResponse<>(
                List.of(new ProfissionalResponse(10L, "Bia", null, true, List.of(4L, 9L))), 0, 20, 1, 1));

        mockMvc.perform(get("/profissionais"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].nome").value("Bia"))
                .andExpect(jsonPath("$.conteudo[0].servicoIds[1]").value(9));
    }

    @Test
    void devePassarOFiltroDeAtivo() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.listar(3L, false, 0, 20)).thenReturn(new PaginaResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/profissionais").param("ativo", "false")).andExpect(status().isOk());

        verify(service).listar(3L, false, 0, 20);
    }

    @Test
    void deveBuscarPorIdNaEmpresaDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.buscar(3L, 10L)).thenReturn(new ProfissionalResponse(10L, "Bia", null, true, List.of()));

        mockMvc.perform(get("/profissionais/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Bia"));
    }

    @Test
    void deveRetornar404ComCodigoProprioParaProfissionalDeOutraEmpresa() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.buscar(3L, 10L)).thenThrow(RecursoNaoEncontradoException.profissional());

        mockMvc.perform(get("/profissionais/10"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
    }

    @Test
    void deveAtualizarOProfissionalDaEmpresaDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.atualizar(3L, 10L, new ProfissionalRequest("Bia Lima", null, false)))
                .thenReturn(new ProfissionalResponse(10L, "Bia Lima", null, false, List.of()));

        mockMvc.perform(put("/profissionais/10").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia Lima\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));
    }

    @Test
    void deveDefinirOsServicosDoProfissional() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.definirServicos(3L, 10L, new ServicosDoProfissionalRequest(List.of(4L, 9L))))
                .thenReturn(new ProfissionalResponse(10L, "Bia", null, true, List.of(4L, 9L)));

        mockMvc.perform(put("/profissionais/10/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoIds\":[4,9]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicoIds[0]").value(4))
                .andExpect(jsonPath("$.servicoIds[1]").value(9));
    }

    @Test
    void deveRetornar400QuandoOServicoNaoEDaEmpresa() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.definirServicos(3L, 10L, new ServicosDoProfissionalRequest(List.of(99L))))
                .thenThrow(new ParametroInvalidoException("Um ou mais serviços informados não existem nesta empresa."));

        mockMvc.perform(put("/profissionais/10/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoIds\":[99]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRecusarListaDeServicosAusenteOuComNulo() throws Exception {
        mockMvc.perform(put("/profissionais/10/servicos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems("servicoIds")));
        mockMvc.perform(put("/profissionais/10/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoIds\":[1,null]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar409QuandoOUsuarioJaEstaLigadoAOutroProfissional() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new ProfissionalRequest("Bia", 21L, null)))
                .thenThrow(ConflitoException.usuarioJaVinculado());

        mockMvc.perform(post("/profissionais").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Bia\",\"usuarioId\":21}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_JA_VINCULADO"));
    }

    @Test
    void deveExigirONome() throws Exception {
        mockMvc.perform(post("/profissionais").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("nome")));

        verifyNoInteractions(service);
    }
}
