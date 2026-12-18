package com.matheus.agendapro.profissional.service;

import static com.matheus.agendapro.ModelosDeTeste.profissional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class AcessoAoProfissionalTest {

    private static final Long EMPRESA_ID = 3L;
    private static final Long PROFISSIONAL_ID = 10L;
    private static final Long USUARIO_DA_BIA = 21L;
    private static final Long USUARIO_DO_CAIO = 22L;

    @Mock
    private ProfissionalRepository profissionais;

    private AcessoAoProfissional acesso;
    private Profissional bia;

    @BeforeEach
    void configurar() {
        acesso = new AcessoAoProfissional(profissionais);
        bia = profissional(PROFISSIONAL_ID, EMPRESA_ID, "Bia", USUARIO_DA_BIA);
    }

    // ---------- buscar ----------

    @Test
    void deveBuscarDentroDaEmpresaDoToken() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThat(acesso.buscar(EMPRESA_ID, PROFISSIONAL_ID)).isSameAs(bia);
    }

    @Test
    void deveDarNaoEncontradoQuandoOProfissionalEDeOutraEmpresa() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> acesso.buscar(99L, PROFISSIONAL_ID))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("PROFISSIONAL_NAO_ENCONTRADO");
    }

    // ---------- escrita na agenda ----------

    @Test
    void deveDeixarOAdminEscreverNaAgendaDeQualquerProfissional() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThat(acesso.exigirEscritaNaAgenda(new UsuarioLogado(1L, EMPRESA_ID, Papel.ADMIN), PROFISSIONAL_ID))
                .isSameAs(bia);
    }

    @Test
    void deveDeixarOProfissionalEscreverNaPropriaAgenda() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThat(acesso.exigirEscritaNaAgenda(
                new UsuarioLogado(USUARIO_DA_BIA, EMPRESA_ID, Papel.PROFISSIONAL), PROFISSIONAL_ID)).isSameAs(bia);
    }

    @Test
    void deveNegarAoProfissionalEscreverNaAgendaDeUmColega() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThatThrownBy(() -> acesso.exigirEscritaNaAgenda(
                new UsuarioLogado(USUARIO_DO_CAIO, EMPRESA_ID, Papel.PROFISSIONAL), PROFISSIONAL_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deveNegarEscritaNaAgendaParaRecepcaoECliente() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        for (Papel papel : new Papel[] {Papel.RECEPCAO, Papel.CLIENTE}) {
            assertThatThrownBy(() -> acesso.exigirEscritaNaAgenda(
                    new UsuarioLogado(USUARIO_DA_BIA, EMPRESA_ID, papel), PROFISSIONAL_ID))
                    .as("papel %s", papel)
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Test
    void naoDeveDarAcessoDeDonoAProfissionalSemLogin() {
        Profissional semLogin = profissional(PROFISSIONAL_ID, EMPRESA_ID, "Sem login", null);
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(semLogin));

        assertThatThrownBy(() -> acesso.exigirEscritaNaAgenda(
                new UsuarioLogado(USUARIO_DA_BIA, EMPRESA_ID, Papel.PROFISSIONAL), PROFISSIONAL_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deveDarNaoEncontradoAntesDeNegarQuandoOProfissionalNaoEDaEmpresa() {
        // outra empresa nunca descobre que o id existe: 404, e não 403
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> acesso.exigirEscritaNaAgenda(
                new UsuarioLogado(USUARIO_DO_CAIO, 99L, Papel.PROFISSIONAL), PROFISSIONAL_ID))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> acesso.exigirLeituraDaAgenda(
                new UsuarioLogado(USUARIO_DO_CAIO, 99L, Papel.RECEPCAO), PROFISSIONAL_ID))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- leitura da agenda ----------

    @Test
    void deveDeixarAdminERecepcaoLerAAgendaDeQualquerProfissional() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        for (Papel papel : new Papel[] {Papel.ADMIN, Papel.RECEPCAO}) {
            assertThat(acesso.exigirLeituraDaAgenda(new UsuarioLogado(1L, EMPRESA_ID, papel), PROFISSIONAL_ID))
                    .as("papel %s", papel)
                    .isSameAs(bia);
        }
    }

    @Test
    void deveDeixarOProfissionalLerSoAPropriaAgenda() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThat(acesso.exigirLeituraDaAgenda(
                new UsuarioLogado(USUARIO_DA_BIA, EMPRESA_ID, Papel.PROFISSIONAL), PROFISSIONAL_ID)).isSameAs(bia);
        assertThatThrownBy(() -> acesso.exigirLeituraDaAgenda(
                new UsuarioLogado(USUARIO_DO_CAIO, EMPRESA_ID, Papel.PROFISSIONAL), PROFISSIONAL_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deveNegarALeituraDaAgendaAoCliente() {
        when(profissionais.findByIdAndEmpresaId(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));

        assertThatThrownBy(() -> acesso.exigirLeituraDaAgenda(
                new UsuarioLogado(USUARIO_DA_BIA, EMPRESA_ID, Papel.CLIENTE), PROFISSIONAL_ID))
                .isInstanceOf(AccessDeniedException.class);
    }
}
