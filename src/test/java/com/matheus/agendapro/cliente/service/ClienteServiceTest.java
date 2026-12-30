package com.matheus.agendapro.cliente.service;

import static com.matheus.agendapro.ModelosDeTeste.cliente;
import static com.matheus.agendapro.ModelosDeTeste.empresa;
import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.cliente.dto.CadastroDeClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.dto.PerfilDoClienteRequest;
import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.cliente.repository.ClienteRepository;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.EmailJaCadastradoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-18T13:00:00Z");
    private static final Long EMPRESA_ID = 3L;
    private static final String SENHA = "senha-forte-123";

    @Mock
    private ClienteRepository clientes;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private EmpresaRepository empresas;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private ClienteService service;

    @BeforeEach
    void configurar() {
        service = new ClienteService(clientes, usuarios, empresas, encoder, Clock.fixed(AGORA, ZoneOffset.UTC),
                mock(AuditoriaService.class));
    }

    // ---------- cadastro pela recepção ----------

    @Test
    void deveCadastrarSemLoginNaEmpresaInformadaGuardandoSoOsDigitosDoTelefone() {
        simularGravacaoDeClienteComId(11L);

        ClienteResponse resposta = service.cadastrar(
                EMPRESA_ID, request("  Joana Dias ", "(11) 98765-4321", "  Joana@Email.com ", null));

        ArgumentCaptor<Cliente> salvo = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getNome()).isEqualTo("Joana Dias");
        assertThat(salvo.getValue().getTelefone()).isEqualTo("11987654321");
        assertThat(salvo.getValue().getEmail()).isEqualTo("joana@email.com");
        assertThat(salvo.getValue().getUsuarioId()).isNull();
        assertThat(salvo.getValue().isAtivo()).isTrue();
        assertThat(salvo.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(resposta.id()).isEqualTo(11L);
        assertThat(resposta.usuarioId()).isNull();
        verifyNoInteractions(usuarios);
    }

    @Test
    void deveCadastrarSemEmailQuandoVemNuloOuEmBranco() {
        simularGravacaoDeClienteComId(11L);

        service.cadastrar(EMPRESA_ID, request("Joana", "11987654321", null, null));
        service.cadastrar(EMPRESA_ID, request("Maria", "11987654322", "   ", null));

        ArgumentCaptor<Cliente> salvos = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes, times(2)).saveAndFlush(salvos.capture());
        assertThat(salvos.getAllValues()).extracting(Cliente::getEmail).containsOnlyNulls();
        verify(clientes, never()).existsByEmpresaIdAndEmail(any(), any());
    }

    @Test
    void deveCadastrarComoInativoQuandoPedido() {
        simularGravacaoDeClienteComId(11L);

        ClienteResponse resposta = service.cadastrar(EMPRESA_ID, request("Joana", "11987654321", null, false));

        assertThat(resposta.ativo()).isFalse();
    }

    @Test
    void deveRecusarEmailJaUsadoPorOutroClienteDaEmpresa() {
        when(clientes.existsByEmpresaIdAndEmail(EMPRESA_ID, "joana@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(
                        EMPRESA_ID, request("Joana", "11987654321", "Joana@email.com", null)))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo("EMAIL_DE_CLIENTE_EM_USO");

        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void deveRecusarTelefoneInvalidoSemTocarNoBanco() {
        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Joana", "12345", null, null)))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("Telefone inválido");

        verifyNoInteractions(clientes);
    }

    @Test
    void deveTraduzirACorridaDoIndiceUnicoDeEmailParaConflito() {
        when(clientes.saveAndFlush(any(Cliente.class)))
                .thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_cliente_empresa_email\""));

        assertThatThrownBy(() -> service.cadastrar(
                        EMPRESA_ID, request("Joana", "11987654321", "joana@email.com", null)))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void naoDeveEngolirOutraViolacaoDeIntegridade() {
        when(clientes.saveAndFlush(any(Cliente.class)))
                .thenThrow(new DataIntegrityViolationException("violates check constraint \"ck_cliente_telefone\""));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Joana", "11987654321", null, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- autocadastro ----------

    @Test
    void deveCriarOLoginComPapelClienteEAFichaLigadaAEle() {
        simularEmpresa();
        simularGravacaoDeLoginComId(20L);
        simularGravacaoDeClienteComId(30L);

        ClienteResponse resposta = service.autocadastrar(
                autocadastro(" Studio-Aurora ", " Joana Dias ", "(11) 98765-4321", " Joana@Email.COM ", SENHA));

        ArgumentCaptor<Usuario> login = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(login.capture());
        assertThat(login.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(login.getValue().getPapel()).isEqualTo(Papel.CLIENTE);
        assertThat(login.getValue().getNome()).isEqualTo("Joana Dias");
        assertThat(login.getValue().getEmail()).isEqualTo("joana@email.com");
        assertThat(login.getValue().isAtivo()).isTrue();

        ArgumentCaptor<Cliente> ficha = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).saveAndFlush(ficha.capture());
        assertThat(ficha.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(ficha.getValue().getUsuarioId()).isEqualTo(20L);
        assertThat(ficha.getValue().getTelefone()).isEqualTo("11987654321");
        assertThat(ficha.getValue().getEmail()).isEqualTo("joana@email.com");

        assertThat(resposta.id()).isEqualTo(30L);
        assertThat(resposta.usuarioId()).isEqualTo(20L);
    }

    @Test
    void deveGuardarSomenteOHashDaSenhaNoLogin() {
        simularEmpresa();
        simularGravacaoDeLoginComId(20L);
        simularGravacaoDeClienteComId(30L);

        service.autocadastrar(autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA));

        ArgumentCaptor<Usuario> login = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(login.capture());
        assertThat(login.getValue().getSenhaHash()).isNotEqualTo(SENHA).startsWith("$2");
        assertThat(encoder.matches(SENHA, login.getValue().getSenhaHash())).isTrue();
    }

    @Test
    void deveDarNaoEncontradoQuandoOCodigoDaEmpresaNaoExiste() {
        when(empresas.findByCodigo("nao-existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("nao-existe", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("EMPRESA_NAO_ENCONTRADA");

        verifyNoInteractions(usuarios, clientes);
    }

    @Test
    void deveRecusarEmailQueJaTemLoginNaEmpresa() {
        simularEmpresa();
        when(usuarios.existsByEmpresaIdAndEmail(EMPRESA_ID, "joana@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(EmailJaCadastradoException.class);

        verify(usuarios, never()).saveAndFlush(any());
        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void naoDeveLigarAContaNovaAUmaFichaQueARecepcaoJaCriou() {
        simularEmpresa();
        when(clientes.existsByEmpresaIdAndEmail(EMPRESA_ID, "joana@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(EmailJaCadastradoException.class);

        verify(usuarios, never()).saveAndFlush(any());
        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void deveRecusarSenhaComMaisDe72BytesAntesDeGravar() {
        simularEmpresa();

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", "é".repeat(40))))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("72");

        verifyNoInteractions(usuarios, clientes);
    }

    @Test
    void deveRecusarTelefoneInvalidoNoAutocadastro() {
        simularEmpresa();

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "123", "joana@email.com", SENHA)))
                .isInstanceOf(ParametroInvalidoException.class);

        verifyNoInteractions(usuarios, clientes);
    }

    @Test
    void deveTraduzirACorridaDeEmailNoLoginParaEmailJaCadastrado() {
        simularEmpresa();
        when(usuarios.saveAndFlush(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_usuario_empresa_email\""));

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(EmailJaCadastradoException.class);
    }

    @Test
    void deveTraduzirACorridaDeEmailNaFichaParaEmailJaCadastrado() {
        simularEmpresa();
        simularGravacaoDeLoginComId(20L);
        when(clientes.saveAndFlush(any(Cliente.class)))
                .thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_cliente_empresa_email\""));

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(EmailJaCadastradoException.class);
    }

    @Test
    void naoDeveEngolirOutraViolacaoNoAutocadastro() {
        simularEmpresa();
        when(usuarios.saveAndFlush(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("violates check constraint \"ck_usuario_papel\""));

        assertThatThrownBy(() -> service.autocadastrar(
                        autocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com", SENHA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- listar e buscar ----------

    @Test
    void deveListarSoDaEmpresaSemFiltrosOrdenandoPorNome() {
        Cliente joana = cliente(1L, EMPRESA_ID, "Joana", "11987654321", null, null);
        when(clientes.findByEmpresaId(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(joana)));

        PaginaResponse<ClienteResponse> pagina = service.listar(EMPRESA_ID, null, null, 0, 20);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(clientes).findByEmpresaId(eq(EMPRESA_ID), pedido.capture());
        assertThat(pedido.getValue().getPageSize()).isEqualTo(20);
        assertThat(pedido.getValue().getSort().toString()).isEqualTo("nome: ASC,id: ASC");
        assertThat(pagina.conteudo()).extracting(ClienteResponse::nome).containsExactly("Joana");
    }

    @Test
    void deveFiltrarPorAtivoQuandoPedido() {
        when(clientes.findByEmpresaIdAndAtivo(any(), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listar(EMPRESA_ID, false, null, 0, 20);

        verify(clientes).findByEmpresaIdAndAtivo(eq(EMPRESA_ID), eq(false), any(Pageable.class));
        verify(clientes, never()).findByEmpresaId(any(), any());
    }

    @Test
    void deveBuscarPorNomeIgnorandoOsEspacosDasPontas() {
        when(clientes.findByEmpresaIdAndNomeContainingIgnoreCase(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listar(EMPRESA_ID, null, "  joa ", 0, 20);

        verify(clientes).findByEmpresaIdAndNomeContainingIgnoreCase(eq(EMPRESA_ID), eq("joa"), any(Pageable.class));
        verify(clientes, never()).findByEmpresaId(any(), any());
    }

    @Test
    void deveCombinarBuscaEFiltroDeAtivo() {
        when(clientes.findByEmpresaIdAndAtivoAndNomeContainingIgnoreCase(
                        any(), anyBoolean(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.listar(EMPRESA_ID, true, "ana", 0, 20);

        verify(clientes).findByEmpresaIdAndAtivoAndNomeContainingIgnoreCase(
                eq(EMPRESA_ID), eq(true), eq("ana"), any(Pageable.class));
    }

    @Test
    void deveTratarBuscaEmBrancoComoSemBusca() {
        when(clientes.findByEmpresaId(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.listar(EMPRESA_ID, null, "   ", 0, 20);

        verify(clientes).findByEmpresaId(eq(EMPRESA_ID), any(Pageable.class));
    }

    @Test
    void deveRecusarPaginacaoInvalidaAntesDeConsultar() {
        assertThatThrownBy(() -> service.listar(EMPRESA_ID, null, null, 0, 101))
                .isInstanceOf(ParametroInvalidoException.class);

        verifyNoInteractions(clientes);
    }

    @Test
    void deveBuscarDentroDaEmpresaEDarNaoEncontradoParaOutra() {
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(EMPRESA_ID, 5L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("CLIENTE_NAO_ENCONTRADO");
    }

    // ---------- atualizar pela recepção ----------

    @Test
    void deveAtualizarOsCamposEManterOAtivoQuandoNaoVem() {
        Cliente existente = cliente(5L, EMPRESA_ID, "Joana", "11987654321", null, null);
        existente.definirAtivo(false);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(clientes.saveAndFlush(existente)).thenReturn(existente);

        ClienteResponse resposta = service.atualizar(
                EMPRESA_ID, 5L, request("Joana Dias", "(21) 3333-4444", "joana@novo.com", null));

        assertThat(resposta.nome()).isEqualTo("Joana Dias");
        assertThat(resposta.telefone()).isEqualTo("2133334444");
        assertThat(resposta.email()).isEqualTo("joana@novo.com");
        assertThat(resposta.ativo()).isFalse();
    }

    @Test
    void deveRemoverOEmailQuandoOClienteSemLoginMandaEmBranco() {
        Cliente existente = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", null);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(clientes.saveAndFlush(existente)).thenReturn(existente);

        ClienteResponse resposta = service.atualizar(EMPRESA_ID, 5L, request("Joana", "11987654321", "", null));

        assertThat(resposta.email()).isNull();
    }

    @Test
    void deveDeixarOClienteManterOProprioEmailNaAtualizacao() {
        Cliente existente = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", null);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(clientes.existsByEmpresaIdAndEmailAndIdNot(EMPRESA_ID, "joana@email.com", 5L)).thenReturn(false);
        when(clientes.saveAndFlush(existente)).thenReturn(existente);

        ClienteResponse resposta = service.atualizar(
                EMPRESA_ID, 5L, request("Joana", "11987654321", "JOANA@email.com", null));

        assertThat(resposta.email()).isEqualTo("joana@email.com");
    }

    @Test
    void deveRecusarEmailDeOutroClienteNaAtualizacao() {
        Cliente existente = cliente(5L, EMPRESA_ID, "Joana", "11987654321", null, null);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(clientes.existsByEmpresaIdAndEmailAndIdNot(EMPRESA_ID, "maria@email.com", 5L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(
                        EMPRESA_ID, 5L, request("Joana", "11987654321", "maria@email.com", null)))
                .isInstanceOf(ConflitoException.class);

        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void deveDarNaoEncontradoAoAtualizarClienteDeOutraEmpresa() {
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(EMPRESA_ID, 5L, request("Joana", "11987654321", null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void naoDeveMudarOEmailDeQuemTemLogin() {
        Cliente comLogin = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(comLogin));

        assertThatThrownBy(() -> service.atualizar(
                        EMPRESA_ID, 5L, request("Joana", "11987654321", "outro@email.com", null)))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("login");
        assertThatThrownBy(() -> service.atualizar(EMPRESA_ID, 5L, request("Joana", "11987654321", null, null)))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(clientes, never()).saveAndFlush(any());
    }

    @Test
    void deveAcompanharONomeEODesativarDoLoginAoAtualizarAFicha() {
        Cliente comLogin = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        Usuario login = usuario(20L, EMPRESA_ID, "joana@email.com", "hash", Papel.CLIENTE);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(comLogin));
        when(usuarios.findByIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(login));
        when(clientes.saveAndFlush(comLogin)).thenReturn(comLogin);

        ClienteResponse resposta = service.atualizar(
                EMPRESA_ID, 5L, request("Joana Dias", "11987654321", "joana@email.com", false));

        assertThat(resposta.ativo()).isFalse();
        assertThat(login.getNome()).isEqualTo("Joana Dias");
        assertThat(login.isAtivo()).isFalse();
    }

    @Test
    void deveReativarOLoginQuandoAFichaVoltaAoAr() {
        Cliente comLogin = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        comLogin.definirAtivo(false);
        Usuario login = usuario(20L, EMPRESA_ID, "joana@email.com", "hash", Papel.CLIENTE);
        login.definirAtivo(false);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(comLogin));
        when(usuarios.findByIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(login));
        when(clientes.saveAndFlush(comLogin)).thenReturn(comLogin);

        service.atualizar(EMPRESA_ID, 5L, request("Joana", "11987654321", "joana@email.com", true));

        assertThat(login.isAtivo()).isTrue();
    }

    @Test
    void naoDeveProcurarLoginQuandoOClienteNaoTem() {
        Cliente semLogin = cliente(5L, EMPRESA_ID, "Joana", "11987654321", null, null);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(semLogin));
        when(clientes.saveAndFlush(semLogin)).thenReturn(semLogin);

        service.atualizar(EMPRESA_ID, 5L, request("Joana", "11987654321", null, false));

        verifyNoInteractions(usuarios);
    }

    @Test
    void deveFalharAltoSeALigacaoComOLoginEstiverQuebrada() {
        Cliente comLogin = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        when(clientes.findByIdAndEmpresaId(5L, EMPRESA_ID)).thenReturn(Optional.of(comLogin));
        when(usuarios.findByIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(
                        EMPRESA_ID, 5L, request("Joana", "11987654321", "joana@email.com", null)))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---------- o próprio perfil do cliente ----------

    @Test
    void deveDevolverAFichaDoUsuarioDoToken() {
        Cliente ficha = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        when(clientes.findByUsuarioIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(ficha));

        ClienteResponse resposta = service.meuPerfil(EMPRESA_ID, 20L);

        assertThat(resposta.id()).isEqualTo(5L);
        assertThat(resposta.usuarioId()).isEqualTo(20L);
    }

    @Test
    void deveDarNaoEncontradoQuandoOUsuarioNaoTemFicha() {
        when(clientes.findByUsuarioIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.meuPerfil(EMPRESA_ID, 20L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> service.atualizarMeuPerfil(EMPRESA_ID, 20L, perfil("Joana", "11987654321")))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void deveAtualizarNomeETelefoneSemMexerNoEmailNemNoAtivo() {
        Cliente ficha = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        Usuario login = usuario(20L, EMPRESA_ID, "joana@email.com", "hash", Papel.CLIENTE);
        when(clientes.findByUsuarioIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(ficha));
        when(usuarios.findByIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(login));
        when(clientes.saveAndFlush(ficha)).thenReturn(ficha);

        ClienteResponse resposta = service.atualizarMeuPerfil(
                EMPRESA_ID, 20L, perfil(" Joana Dias ", "(11) 3333-4444"));

        assertThat(resposta.nome()).isEqualTo("Joana Dias");
        assertThat(resposta.telefone()).isEqualTo("1133334444");
        assertThat(resposta.email()).isEqualTo("joana@email.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(login.getNome()).isEqualTo("Joana Dias");
    }

    @Test
    void deveRecusarTelefoneInvalidoNoProprioPerfil() {
        Cliente ficha = cliente(5L, EMPRESA_ID, "Joana", "11987654321", "joana@email.com", 20L);
        when(clientes.findByUsuarioIdAndEmpresaId(20L, EMPRESA_ID)).thenReturn(Optional.of(ficha));

        assertThatThrownBy(() -> service.atualizarMeuPerfil(EMPRESA_ID, 20L, perfil("Joana", "123")))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(clientes, never()).saveAndFlush(any());
    }

    // ---------- apoio ----------

    private void simularEmpresa() {
        when(empresas.findByCodigo("studio-aurora")).thenReturn(Optional.of(empresa(EMPRESA_ID, "studio-aurora")));
    }

    private void simularGravacaoDeClienteComId(Long id) {
        when(clientes.saveAndFlush(any(Cliente.class))).thenAnswer(chamada -> {
            Cliente salvo = chamada.getArgument(0);
            ReflectionTestUtils.setField(salvo, "id", id);
            return salvo;
        });
    }

    private void simularGravacaoDeLoginComId(Long id) {
        when(usuarios.saveAndFlush(any(Usuario.class))).thenAnswer(chamada -> {
            Usuario salvo = chamada.getArgument(0);
            ReflectionTestUtils.setField(salvo, "id", id);
            return salvo;
        });
    }

    private static ClienteRequest request(String nome, String telefone, String email, Boolean ativo) {
        return new ClienteRequest(nome, telefone, email, ativo);
    }

    private static PerfilDoClienteRequest perfil(String nome, String telefone) {
        return new PerfilDoClienteRequest(nome, telefone);
    }

    private static CadastroDeClienteRequest autocadastro(
            String codigoEmpresa, String nome, String telefone, String email, String senha) {
        return new CadastroDeClienteRequest(codigoEmpresa, nome, telefone, email, senha);
    }
}
