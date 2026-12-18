package com.matheus.agendapro.servico.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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
import com.matheus.agendapro.servico.dto.ServicoRequest;
import com.matheus.agendapro.servico.dto.ServicoResponse;
import com.matheus.agendapro.servico.service.ServicoService;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class ServicoControllerTest {

    private static final String VALIDO = "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":40.00}";

    @Mock
    private ServicoService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ServicoController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCadastrarNaEmpresaDoTokenERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new ServicoRequest("Corte", 30, new BigDecimal("40.00"), null)))
                .thenReturn(new ServicoResponse(8L, "Corte", 30, new BigDecimal("40.00"), true));

        mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.duracaoMinutos").value(30))
                .andExpect(jsonPath("$.preco").value(40.0))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.empresaId").doesNotExist());
    }

    @Test
    void deveListarComPaginacaoPadraoESemFiltro() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.CLIENTE));
        when(service.listar(3L, null, 0, 20)).thenReturn(new PaginaResponse<>(
                List.of(new ServicoResponse(8L, "Corte", 30, new BigDecimal("40.00"), true)), 0, 20, 1, 1));

        mockMvc.perform(get("/servicos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].nome").value("Corte"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void devePassarOFiltroDeAtivoEAPaginacaoDaQueryString() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.listar(3L, true, 1, 5)).thenReturn(new PaginaResponse<>(List.of(), 1, 5, 6, 2));

        mockMvc.perform(get("/servicos").param("ativo", "true").param("pagina", "1").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1));

        verify(service).listar(3L, true, 1, 5);
    }

    @Test
    void deveRetornar400QuandoOFiltroDeAtivoNaoEBooleano() throws Exception {
        mockMvc.perform(get("/servicos").param("ativo", "talvez"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar400QuandoOIdNaoEUmNumero() throws Exception {
        mockMvc.perform(get("/servicos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar404ComCodigoProprioQuandoOServicoNaoExisteNaEmpresa() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.buscar(3L, 77L)).thenThrow(RecursoNaoEncontradoException.servico());

        mockMvc.perform(get("/servicos/77"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("SERVICO_NAO_ENCONTRADO"));
    }

    @Test
    void deveAtualizarOServicoDaEmpresaDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.atualizar(3L, 8L, new ServicoRequest("Corte", 30, new BigDecimal("40.00"), null)))
                .thenReturn(new ServicoResponse(8L, "Corte", 30, new BigDecimal("40.00"), true));

        mockMvc.perform(put("/servicos/8").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(8));
    }

    @Test
    void deveRetornar409QuandoONomeJaExiste() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new ServicoRequest("Corte", 30, new BigDecimal("40.00"), null)))
                .thenThrow(ConflitoException.nomeDeServicoEmUso());

        mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("NOME_DE_SERVICO_EM_USO"));
    }

    @Test
    void deveListarOsCamposInvalidos() throws Exception {
        mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems("nome", "duracaoMinutos", "preco")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarDuracaoForaDoLimiteEPrecoNegativo() throws Exception {
        for (String corpo : new String[] {
                "{\"nome\":\"Corte\",\"duracaoMinutos\":4,\"preco\":40}",
                "{\"nome\":\"Corte\",\"duracaoMinutos\":721,\"preco\":40}",
                "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":-1}",
                "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":10.123}",
                "{\"nome\":\"   \",\"duracaoMinutos\":30,\"preco\":40}"}) {
            mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveAceitarOsLimitesDeDuracaoEPrecoZero() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.cadastrar(3L, new ServicoRequest("Avaliação", 5, new BigDecimal("0"), null)))
                .thenReturn(new ServicoResponse(1L, "Avaliação", 5, new BigDecimal("0.00"), true));
        when(service.cadastrar(3L, new ServicoRequest("Dia de noiva", 720, new BigDecimal("1500.00"), null)))
                .thenReturn(new ServicoResponse(2L, "Dia de noiva", 720, new BigDecimal("1500.00"), true));

        mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Avaliação\",\"duracaoMinutos\":5,\"preco\":0}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Dia de noiva\",\"duracaoMinutos\":720,\"preco\":1500.00}"))
                .andExpect(status().isCreated());
    }
}
