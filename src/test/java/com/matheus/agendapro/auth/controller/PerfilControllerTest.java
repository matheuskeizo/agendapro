package com.matheus.agendapro.auth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.auth.service.AuthService;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.shared.excecao.UsuarioNaoEncontradoException;
import com.matheus.agendapro.usuario.dto.MeResponse;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.service.UsuarioService;

@ExtendWith(MockitoExtension.class)
class PerfilControllerTest {

    @Mock
    private UsuarioService usuarios;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PerfilController(usuarios, mock(AuthService.class), sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveDevolverOPerfilDeQuemEstaLogado() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(7L, 3L, Papel.ADMIN));
        when(usuarios.perfil(7L, 3L)).thenReturn(new MeResponse(
                7L, "Ana Souza", "ana@email.com", Papel.ADMIN,
                new MeResponse.EmpresaResumo(3L, "studio-aurora", "Studio Aurora", "America/Sao_Paulo")));

        mockMvc.perform(get("/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.email").value("ana@email.com"))
                .andExpect(jsonPath("$.papel").value("ADMIN"))
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"))
                .andExpect(jsonPath("$.empresa.fusoHorario").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void deveRetornar404SeOUsuarioDoTokenNaoExisteMais() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(7L, 3L, Papel.ADMIN));
        when(usuarios.perfil(7L, 3L)).thenThrow(new UsuarioNaoEncontradoException());

        mockMvc.perform(get("/me"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NAO_ENCONTRADO"));
    }

    @Test
    void deveRetornar401SeOTokenNaoTrouxerOsDadosDoUsuario() throws Exception {
        when(sessao.usuario()).thenThrow(new AuthenticationCredentialsNotFoundException("sem usuário"));

        mockMvc.perform(get("/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }
}
