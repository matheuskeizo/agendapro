package com.matheus.agendapro.cliente.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.cliente.dto.ClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.dto.NomeDeClienteResponse;
import com.matheus.agendapro.cliente.dto.PerfilDoClienteRequest;
import com.matheus.agendapro.cliente.service.ClienteService;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/**
 * Admin e recepção cuidam das fichas; o cliente só enxerga e edita a própria, em /clientes/me
 * (as regras por papel estão no SegurancaConfig). A empresa e o usuário saem sempre do token.
 */
@RestController
@RequestMapping("/clientes")
public class ClienteController {

    private final ClienteService service;
    private final SessaoAtual sessao;

    public ClienteController(ClienteService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponse cadastrar(@Valid @RequestBody ClienteRequest request) {
        return service.cadastrar(sessao.usuario().empresaId(), request);
    }

    @GetMapping
    public PaginaResponse<ClienteResponse> listar(
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(required = false) String busca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), ativo, busca, pagina, tamanho);
    }

    /** Para marcar um horário. O profissional também usa, por isso não traz telefone nem e-mail. */
    @GetMapping("/nomes")
    public List<NomeDeClienteResponse> buscarNomes(@RequestParam String busca) {
        return service.buscarNomes(sessao.usuario().empresaId(), busca);
    }

    @GetMapping("/me")
    public ClienteResponse meuPerfil() {
        UsuarioLogado quem = sessao.usuario();
        return service.meuPerfil(quem.empresaId(), quem.id());
    }

    @PutMapping("/me")
    public ClienteResponse atualizarMeuPerfil(@Valid @RequestBody PerfilDoClienteRequest request) {
        UsuarioLogado quem = sessao.usuario();
        return service.atualizarMeuPerfil(quem.empresaId(), quem.id(), request);
    }

    @GetMapping("/{id}")
    public ClienteResponse buscar(@PathVariable Long id) {
        return service.buscar(sessao.usuario().empresaId(), id);
    }

    @PutMapping("/{id}")
    public ClienteResponse atualizar(@PathVariable Long id, @Valid @RequestBody ClienteRequest request) {
        return service.atualizar(sessao.usuario().empresaId(), id, request);
    }
}
