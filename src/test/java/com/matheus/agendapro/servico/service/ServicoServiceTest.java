package com.matheus.agendapro.servico.service;

import static com.matheus.agendapro.ModelosDeTeste.servico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.servico.dto.ServicoRequest;
import com.matheus.agendapro.servico.dto.ServicoResponse;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

@ExtendWith(MockitoExtension.class)
class ServicoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T13:00:00Z");
    private static final Long EMPRESA_ID = 3L;

    @Mock
    private ServicoRepository servicos;

    private ServicoService service;

    @BeforeEach
    void configurar() {
        service = new ServicoService(servicos, Clock.fixed(AGORA, ZoneOffset.UTC), mock(AuditoriaService.class));
    }

    @Test
    void deveCadastrarNaEmpresaInformadaComNomeSemEspacosEPrecoComDuasCasas() {
        simularGravacaoComId(11L);

        ServicoResponse resposta = service.cadastrar(EMPRESA_ID, request("  Corte feminino ", 60, "80.5", null));

        ArgumentCaptor<Servico> salvo = ArgumentCaptor.forClass(Servico.class);
        verify(servicos).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getNome()).isEqualTo("Corte feminino");
        assertThat(salvo.getValue().getDuracaoMinutos()).isEqualTo(60);
        assertThat(salvo.getValue().getPreco()).isEqualByComparingTo("80.50");
        assertThat(salvo.getValue().getPreco().scale()).isEqualTo(2);
        assertThat(salvo.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(resposta.id()).isEqualTo(11L);
    }

    @Test
    void deveCadastrarComoAtivoQuandoOCampoNaoVem() {
        simularGravacaoComId(11L);

        ServicoResponse resposta = service.cadastrar(EMPRESA_ID, request("Escova", 40, "50", null));

        assertThat(resposta.ativo()).isTrue();
    }

    @Test
    void deveCadastrarComoInativoQuandoPedido() {
        simularGravacaoComId(11L);

        ServicoResponse resposta = service.cadastrar(EMPRESA_ID, request("Escova", 40, "50", false));

        assertThat(resposta.ativo()).isFalse();
    }

    @Test
    void deveRecusarNomeJaUsadoNaEmpresaSemCaseSensitive() {
        when(servicos.existsByEmpresaIdAndNomeIgnoreCase(EMPRESA_ID, "Corte")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Corte", 30, "40", null)))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo("NOME_DE_SERVICO_EM_USO");

        verify(servicos, never()).saveAndFlush(any());
    }

    @Test
    void deveTraduzirACorridaDoIndiceUnicoParaConflito() {
        when(servicos.saveAndFlush(any(Servico.class)))
                .thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_servico_empresa_nome\""));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Corte", 30, "40", null)))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void naoDeveEngolirOutraViolacaoDeIntegridade() {
        when(servicos.saveAndFlush(any(Servico.class)))
                .thenThrow(new DataIntegrityViolationException("violates check constraint \"ck_servico_duracao\""));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Corte", 30, "40", null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deveListarSoDaEmpresaSemFiltroDeAtivo() {
        Servico corte = servico(1L, EMPRESA_ID, "Corte", 30, "40.00");
        when(servicos.findByEmpresaId(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(corte)));

        PaginaResponse<ServicoResponse> pagina = service.listar(EMPRESA_ID, null, 0, 20);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(servicos).findByEmpresaId(eq(EMPRESA_ID), pedido.capture());
        assertThat(pedido.getValue().getPageSize()).isEqualTo(20);
        assertThat(pedido.getValue().getSort().toString()).isEqualTo("nome: ASC,id: ASC");
        assertThat(pagina.conteudo()).extracting(ServicoResponse::nome).containsExactly("Corte");
    }

    @Test
    void deveFiltrarPorAtivoQuandoPedido() {
        when(servicos.findByEmpresaIdAndAtivo(any(), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listar(EMPRESA_ID, true, 0, 20);

        verify(servicos).findByEmpresaIdAndAtivo(
                eq(EMPRESA_ID), eq(true), any(Pageable.class));
        verify(servicos, never()).findByEmpresaId(any(), any());
    }

    @Test
    void deveRecusarPaginacaoInvalidaAntesDeConsultar() {
        assertThatThrownBy(() -> service.listar(EMPRESA_ID, null, 0, 101))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(servicos, never()).findByEmpresaId(any(), any());
    }

    @Test
    void deveBuscarDentroDaEmpresaEDarNaoEncontradoParaOutra() {
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(EMPRESA_ID, 5L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("SERVICO_NAO_ENCONTRADO");
    }

    @Test
    void deveAtualizarCamposEManterOAtivoQuandoNaoVem() {
        Servico existente = servico(5L, EMPRESA_ID, "Corte", 30, "40.00");
        existente.definirAtivo(false);
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(servicos.saveAndFlush(existente)).thenReturn(existente);

        ServicoResponse resposta = service.atualizar(EMPRESA_ID, 5L, request("Corte masculino", 45, "55", null));

        assertThat(resposta.nome()).isEqualTo("Corte masculino");
        assertThat(resposta.duracaoMinutos()).isEqualTo(45);
        assertThat(resposta.preco()).isEqualByComparingTo("55.00");
        assertThat(resposta.ativo()).isFalse();
    }

    @Test
    void deveReativarQuandoOCampoAtivoVemTrue() {
        Servico existente = servico(5L, EMPRESA_ID, "Corte", 30, "40.00");
        existente.definirAtivo(false);
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(servicos.saveAndFlush(existente)).thenReturn(existente);

        ServicoResponse resposta = service.atualizar(EMPRESA_ID, 5L, request("Corte", 30, "40", true));

        assertThat(resposta.ativo()).isTrue();
    }

    @Test
    void deveDeixarOServicoManterOProprioNomeNaAtualizacao() {
        Servico existente = servico(5L, EMPRESA_ID, "Corte", 30, "40.00");
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(servicos.existsByEmpresaIdAndNomeIgnoreCaseAndIdNot(EMPRESA_ID, "CORTE", 5L)).thenReturn(false);
        when(servicos.saveAndFlush(existente)).thenReturn(existente);

        ServicoResponse resposta = service.atualizar(EMPRESA_ID, 5L, request("CORTE", 30, "40", null));

        assertThat(resposta.nome()).isEqualTo("CORTE");
    }

    @Test
    void deveRecusarNomeDeOutroServicoNaAtualizacao() {
        Servico existente = servico(5L, EMPRESA_ID, "Corte", 30, "40.00");
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(servicos.existsByEmpresaIdAndNomeIgnoreCaseAndIdNot(EMPRESA_ID, "Escova", 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(EMPRESA_ID, 5L, request("Escova", 30, "40", null)))
                .isInstanceOf(ConflitoException.class);

        verify(servicos, never()).saveAndFlush(any());
    }

    @Test
    void deveDarNaoEncontradoAoAtualizarServicoDeOutraEmpresa() {
        when(servicos.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(EMPRESA_ID, 5L, request("Corte", 30, "40", null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(servicos, never()).saveAndFlush(any());
    }

    private void simularGravacaoComId(Long id) {
        when(servicos.saveAndFlush(any(Servico.class))).thenAnswer(chamada -> {
            Servico servico = chamada.getArgument(0);
            ReflectionTestUtils.setField(servico, "id", id);
            return servico;
        });
    }

    private static ServicoRequest request(String nome, int duracao, String preco, Boolean ativo) {
        return new ServicoRequest(nome, duracao, new BigDecimal(preco), ativo);
    }
}
