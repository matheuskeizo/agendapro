package com.matheus.agendapro.agenda.controller;

import static org.hamcrest.Matchers.hasItems;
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

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.agenda.dto.HorarioRequest;
import com.matheus.agendapro.agenda.dto.HorarioResponse;
import com.matheus.agendapro.agenda.service.HorarioService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class HorarioControllerTest {

    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, 3L, Papel.ADMIN);

    @Mock
    private HorarioService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new HorarioController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveListarNaEmpresaDoTokenComHorasNoFormatoHHmm() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(30L, 3L, Papel.CLIENTE));
        when(service.listar(3L, 10L, 0, 50)).thenReturn(new PaginaResponse<>(
                List.of(new HorarioResponse(5L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 30))), 0, 50, 1, 1));

        mockMvc.perform(get("/profissionais/10/horarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].diaDaSemana").value(1))
                .andExpect(jsonPath("$.conteudo[0].horaInicio").value("09:00"))
                .andExpect(jsonPath("$.conteudo[0].horaFim").value("12:30"));
    }

    @Test
    void deveCadastrarERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.cadastrar(ADMIN, 10L, new HorarioRequest(1, LocalTime.of(9, 0), LocalTime.of(12, 0))))
                .thenReturn(new HorarioResponse(5L, 10L, 1, LocalTime.of(9, 0), LocalTime.of(12, 0)));

        mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diaDaSemana\":1,\"horaInicio\":\"09:00\",\"horaFim\":\"12:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.profissionalId").value(10));
    }

    @Test
    void deveRecusarDiaForaDeUmASete() throws Exception {
        for (int dia : new int[] {0, 8}) {
            mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"diaDaSemana\":" + dia + ",\"horaInicio\":\"09:00\",\"horaFim\":\"12:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                    .andExpect(jsonPath("$.erros[*].campo", hasItems("diaDaSemana")));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveExigirTodosOsCampos() throws Exception {
        mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("diaDaSemana", "horaInicio", "horaFim")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarHoraForaDoFormatoHHmm() throws Exception {
        for (String hora : new String[] {"9h", "25:00", "meio-dia"}) {
            mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"diaDaSemana\":1,\"horaInicio\":\"" + hora + "\",\"horaFim\":\"18:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("CORPO_INVALIDO"));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar400QuandoOInicioNaoEAnteriorAoFim() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.cadastrar(ADMIN, 10L, new HorarioRequest(1, LocalTime.of(12, 0), LocalTime.of(9, 0))))
                .thenThrow(new ParametroInvalidoException("A hora de início deve ser anterior à hora de fim."));

        mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diaDaSemana\":1,\"horaInicio\":\"12:00\",\"horaFim\":\"09:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRetornar409QuandoOHorarioSeSobrepoe() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        when(service.cadastrar(ADMIN, 10L, new HorarioRequest(1, LocalTime.of(11, 0), LocalTime.of(13, 0))))
                .thenThrow(ConflitoException.horarioSobreposto());

        mockMvc.perform(post("/profissionais/10/horarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diaDaSemana\":1,\"horaInicio\":\"11:00\",\"horaFim\":\"13:00\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HORARIO_SOBREPOSTO"));
    }

    @Test
    void deveRemoverERetornar204SemCorpo() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);

        mockMvc.perform(delete("/profissionais/10/horarios/5"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remover(ADMIN, 10L, 5L);
    }

    @Test
    void deveRetornar404ComCodigoProprioAoRemoverHorarioInexistente() throws Exception {
        when(sessao.usuario()).thenReturn(ADMIN);
        doThrow(RecursoNaoEncontradoException.horario()).when(service).remover(ADMIN, 10L, 5L);

        mockMvc.perform(delete("/profissionais/10/horarios/5"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("HORARIO_NAO_ENCONTRADO"));
    }
}
