package com.matheus.agendapro.agenda.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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

import com.matheus.agendapro.agenda.dto.BloqueioRequest;
import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.service.BloqueioService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class BloqueioControllerTest {

    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, 3L, Papel.ADMIN);
    private static final String VALIDO =
            "{\"inicio\":\"2026-12-20T09:00:00-03:00\",\"fim\":\"2026-12-20T18:00:00-03:00\",\"motivo\":\"Consulta\"}";

    @Mock
    private BloqueioService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BloqueioController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveListarPassandoOUsuarioLogadoParaOServicoDecidir() throws Exception {
        UsuarioLogado recepcao = new UsuarioLogado(2L, 3L, Papel.RECEPCAO);
        when(sessao.usuario()).thenReturn(recepcao);
        when(service.listar(recepcao, 10L, null, null, 0, 50)).thenReturn(new PaginaResponse<>(List.of(new BloqueioResponse(
                4L, 10L, Instant.parse("2026-12-20T12:00:00Z"), Instant.parse("2026-12-20T21:00:00Z"), "Consulta")),
                0, 50, 1, 1));

        mockMvc.perform(get("/profissionais/10/bloqueios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].motivo").value("Consulta"))
                .andExpect(jsonPath("$.conteudo[0].inicio").exists());
    }

    @Test
    void deveCadastrarERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        // o Jackson converte o fuso para UTC ao ler, então se compara o instante e não o OffsetDateTime inteiro
        when(service.cadastrar(eq(ADMIN), eq(10L), argThat(pedido -> mesmoInstante(pedido,
                        "2026-12-20T12:00:00Z", "2026-12-20T21:00:00Z") && "Consulta".equals(pedido.motivo()))))
                .thenReturn(new BloqueioResponse(
                        4L, 10L, Instant.parse("2026-12-20T12:00:00Z"), Instant.parse("2026-12-20T21:00:00Z"), "Consulta"));

        mockMvc.perform(post("/profissionais/10/bloqueios").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.profissionalId").value(10));
    }

    @Test
    void deveExigirInicioEFim() throws Exception {
        mockMvc.perform(post("/profissionais/10/bloqueios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("inicio", "fim")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarDataSemFusoOuForaDoFormato() throws Exception {
        for (String inicio : new String[] {"2026-12-20T09:00:00", "20/12/2026", "amanha"}) {
            mockMvc.perform(post("/profissionais/10/bloqueios").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"inicio\":\"" + inicio + "\",\"fim\":\"2026-12-20T18:00:00-03:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("CORPO_INVALIDO"));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarMotivoComMaisDe200Caracteres() throws Exception {
        String longo = "x".repeat(201);

        mockMvc.perform(post("/profissionais/10/bloqueios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-12-20T09:00:00-03:00\",\"fim\":\"2026-12-20T18:00:00-03:00\","
                                + "\"motivo\":\"" + longo + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("motivo")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar400QuandoOInicioNaoEAnteriorAoFim() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.cadastrar(eq(ADMIN), eq(10L), argThat(pedido -> mesmoInstante(pedido,
                        "2026-12-20T12:00:00Z", "2026-12-20T12:00:00Z"))))
                .thenThrow(new ParametroInvalidoException("O início do bloqueio deve ser anterior ao fim."));

        mockMvc.perform(post("/profissionais/10/bloqueios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"2026-12-20T09:00:00-03:00\",\"fim\":\"2026-12-20T09:00:00-03:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRemoverERetornar204SemCorpo() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);

        mockMvc.perform(delete("/profissionais/10/bloqueios/4"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remover(ADMIN, 10L, 4L);
    }

    @Test
    void deveRetornar404ComCodigoProprioAoRemoverBloqueioInexistente() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        doThrow(RecursoNaoEncontradoException.bloqueio()).when(service).remover(ADMIN, 10L, 4L);

        mockMvc.perform(delete("/profissionais/10/bloqueios/4"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("BLOQUEIO_NAO_ENCONTRADO"));
    }

    private static boolean mesmoInstante(BloqueioRequest pedido, String inicio, String fim) {
        return pedido.inicio().toInstant().equals(Instant.parse(inicio))
                && pedido.fim().toInstant().equals(Instant.parse(fim));
    }
}
