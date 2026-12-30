package com.matheus.agendapro.cliente.service;

import java.time.Clock;
import java.util.List;
import java.time.Instant;
import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auditoria.service.Mudancas;
import com.matheus.agendapro.cliente.dto.CadastroDeClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.dto.NomeDeClienteResponse;
import com.matheus.agendapro.cliente.dto.PerfilDoClienteRequest;
import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.cliente.repository.ClienteRepository;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Telefones;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.EmailJaCadastradoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class ClienteService {

    private static final String RESTRICAO_EMAIL_DO_CLIENTE = "uk_cliente_empresa_email";
    private static final String RESTRICAO_EMAIL_DO_USUARIO = "uk_usuario_empresa_email";

    private final ClienteRepository clientes;
    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder passwordEncoder;
    private final Clock relogio;
    private final AuditoriaService auditoria;

    public ClienteService(
            ClienteRepository clientes,
            UsuarioRepository usuarios,
            EmpresaRepository empresas,
            PasswordEncoder passwordEncoder,
            Clock relogio, AuditoriaService auditoria) {
        this.clientes = clientes;
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.passwordEncoder = passwordEncoder;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    /** Os 10 primeiros clientes ativos com esse trecho no nome. */
    @Transactional(readOnly = true)
    public List<NomeDeClienteResponse> buscarNomes(Long empresaId, String busca) {
        String trecho = busca.strip();
        if (trecho.length() < 2) {
            throw new ParametroInvalidoException("Digite pelo menos 2 letras do nome do cliente.");
        }
        return clientes.findByEmpresaIdAndAtivoAndNomeContainingIgnoreCase(
                        empresaId, true, trecho, PageRequest.of(0, 10, Sort.by("nome", "id")))
                .map(NomeDeClienteResponse::de)
                .getContent();
    }

    /** Cadastro feito pela recepção ou pelo admin: o cliente nasce sem login. */
    @Transactional
    public ClienteResponse cadastrar(Long empresaId, ClienteRequest request) {
        String telefone = Telefones.normalizar(request.telefone());
        String email = emailOuNulo(request.email());
        if (email != null && clientes.existsByEmpresaIdAndEmail(empresaId, email)) {
            throw ConflitoException.emailDeClienteEmUso();
        }
        Cliente novo = new Cliente(empresaId, request.nome().strip(), telefone, email, null, relogio.instant());
        if (request.ativo() != null) {
            novo.definirAtivo(request.ativo());
        }
        ClienteResponse salvo = ClienteResponse.de(salvar(novo));
        auditoria.registrar("Cadastrou o cliente " + salvo.nome());
        return salvo;
    }

    /**
     * Autocadastro: cria o login (papel CLIENTE) e a ficha numa transação só, ou saem os dois ou nenhum.
     * Ainda não há confirmação por e-mail, então a conta nova nunca é ligada a uma ficha que a recepção já
     * criou: quem tenta um e-mail que já está em uso recebe 409.
     */
    @Transactional
    public ClienteResponse autocadastrar(CadastroDeClienteRequest request) {
        Empresa empresa = empresas.findByCodigo(Textos.normalizar(request.codigoEmpresa()))
                .orElseThrow(RecursoNaoEncontradoException::empresa);
        Long empresaId = empresa.getId();
        Senhas.validarTamanho(request.senha());
        String telefone = Telefones.normalizar(request.telefone());
        String email = Textos.normalizar(request.email());
        if (usuarios.existsByEmpresaIdAndEmail(empresaId, email)
                || clientes.existsByEmpresaIdAndEmail(empresaId, email)) {
            throw new EmailJaCadastradoException();
        }

        String nome = request.nome().strip();
        Instant agora = relogio.instant();
        try {
            Usuario login = usuarios.saveAndFlush(new Usuario(
                    empresaId, nome, email, passwordEncoder.encode(request.senha()), Papel.CLIENTE, agora));
            Cliente ficha = clientes.saveAndFlush(new Cliente(empresaId, nome, telefone, email, login.getId(), agora));
            return ClienteResponse.de(ficha);
        } catch (DataIntegrityViolationException e) {
            // corrida entre duas requisições com o mesmo e-mail: os índices únicos do banco desempatam
            if (Restricoes.violou(e, RESTRICAO_EMAIL_DO_USUARIO) || Restricoes.violou(e, RESTRICAO_EMAIL_DO_CLIENTE)) {
                throw new EmailJaCadastradoException();
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ClienteResponse> listar(
            Long empresaId, Boolean ativo, String busca, int pagina, int tamanho) {
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("nome", "id"));
        String termo = busca == null ? "" : busca.strip();
        Page<Cliente> resultado;
        if (termo.isEmpty()) {
            resultado = ativo == null
                    ? clientes.findByEmpresaId(empresaId, pedido)
                    : clientes.findByEmpresaIdAndAtivo(empresaId, ativo, pedido);
        } else {
            resultado = ativo == null
                    ? clientes.findByEmpresaIdAndNomeContainingIgnoreCase(empresaId, termo, pedido)
                    : clientes.findByEmpresaIdAndAtivoAndNomeContainingIgnoreCase(empresaId, ativo, termo, pedido);
        }
        return PaginaResponse.de(resultado.map(ClienteResponse::de));
    }

    @Transactional(readOnly = true)
    public ClienteResponse buscar(Long empresaId, Long id) {
        return ClienteResponse.de(clientes.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::cliente));
    }

    @Transactional
    public ClienteResponse atualizar(Long empresaId, Long id, ClienteRequest request) {
        Cliente cliente = clientes.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::cliente);
        String telefone = Telefones.normalizar(request.telefone());
        String email = emailOuNulo(request.email());
        if (cliente.getUsuarioId() != null && !Objects.equals(email, cliente.getEmail())) {
            // o e-mail da ficha é o do login: mudar só um dos dois deixaria o cliente sem conseguir entrar
            throw new ParametroInvalidoException("O e-mail de um cliente com login não pode ser alterado pela ficha.");
        }
        if (email != null && clientes.existsByEmpresaIdAndEmailAndIdNot(empresaId, email, id)) {
            throw ConflitoException.emailDeClienteEmUso();
        }
        ClienteResponse antes = ClienteResponse.de(cliente);
        cliente.atualizar(request.nome().strip(), telefone, email);
        if (request.ativo() != null) {
            cliente.definirAtivo(request.ativo());
        }
        acompanharLogin(cliente);
        return salvarERegistrar(cliente, antes);
    }

    @Transactional(readOnly = true)
    public ClienteResponse meuPerfil(Long empresaId, Long usuarioId) {
        return ClienteResponse.de(buscarDoUsuario(empresaId, usuarioId));
    }

    @Transactional
    public ClienteResponse atualizarMeuPerfil(Long empresaId, Long usuarioId, PerfilDoClienteRequest request) {
        Cliente cliente = buscarDoUsuario(empresaId, usuarioId);
        ClienteResponse antes = ClienteResponse.de(cliente);
        cliente.atualizar(request.nome().strip(), Telefones.normalizar(request.telefone()), cliente.getEmail());
        acompanharLogin(cliente);
        return salvarERegistrar(cliente, antes);
    }

    private Cliente buscarDoUsuario(Long empresaId, Long usuarioId) {
        return clientes.findByUsuarioIdAndEmpresaId(usuarioId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::cliente);
    }

    /** O login segue a ficha: mesmo nome e, se a ficha for desativada, o cliente deixa de conseguir entrar. */
    private void acompanharLogin(Cliente cliente) {
        if (cliente.getUsuarioId() == null) {
            return;
        }
        Usuario login = usuarios.findByIdAndEmpresaId(cliente.getUsuarioId(), cliente.getEmpresaId())
                .orElseThrow(() -> new IllegalStateException(
                        "O cliente %d aponta para um login que não existe.".formatted(cliente.getId())));
        login.renomear(cliente.getNome());
        login.definirAtivo(cliente.isAtivo());
    }

    private ClienteResponse salvarERegistrar(Cliente cliente, ClienteResponse antes) {
        ClienteResponse depois = ClienteResponse.de(salvar(cliente));
        Mudancas mudancas = new Mudancas()
                .campo("nome", antes.nome(), depois.nome())
                .campo("telefone", antes.telefone(), depois.telefone())
                .campo("e-mail", antes.email(), depois.email())
                .ativo(antes.ativo(), depois.ativo());
        if (!mudancas.vazia()) {
            auditoria.registrar("Alterou o cliente %s: %s".formatted(depois.nome(), mudancas));
        }
        return depois;
    }

    private Cliente salvar(Cliente cliente) {
        try {
            return clientes.saveAndFlush(cliente);
        } catch (DataIntegrityViolationException e) {
            // corrida entre dois pedidos com o mesmo e-mail: o índice único do banco desempata
            if (Restricoes.violou(e, RESTRICAO_EMAIL_DO_CLIENTE)) {
                throw ConflitoException.emailDeClienteEmUso();
            }
            throw e;
        }
    }

    /** E-mail em branco vale como "sem e-mail". */
    private static String emailOuNulo(String email) {
        return email == null || email.isBlank() ? null : Textos.normalizar(email);
    }
}
