package com.matheus.agendapro.demonstracao.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auth.service.TokenService;
import com.matheus.agendapro.demonstracao.dto.DemonstracaoResponse;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

/**
 * Cria um salão fictício só para um visitante. Vai direto por SQL porque os services recusam marcar no passado,
 * e sem passado o painel ficaria vazio. As restrições do banco continuam valendo.
 */
// shortcut: os salões criados nunca são apagados (o histórico não aceita DELETE); recriar o banco se ele encher
@Service
public class DemonstracaoService {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final JdbcClient banco;
    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final TokenService tokens;
    private final PasswordEncoder encoder;
    private final Clock relogio;
    private final String[] comandos;

    public DemonstracaoService(
            JdbcClient banco,
            EmpresaRepository empresas,
            UsuarioRepository usuarios,
            TokenService tokens,
            PasswordEncoder encoder,
            Clock relogio,
            @Value("classpath:demonstracao/salao.sql") Resource salao) throws IOException {
        this.banco = banco;
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.encoder = encoder;
        this.relogio = relogio;
        this.comandos = salao.getContentAsString(StandardCharsets.UTF_8).split(";\\s*\\n");
    }

    @Transactional
    public DemonstracaoResponse criar() {
        Instant agora = relogio.instant();
        String codigo = "demo-" + UUID.randomUUID().toString().substring(0, 13);
        Long empresaId = empresas.saveAndFlush(new Empresa(codigo, "Studio Aurora", FUSO.getId(), agora)).getId();
        // ninguém recebe esta senha: o visitante entra só pelos tokens
        String senha = encoder.encode(UUID.randomUUID().toString());
        for (String comando : comandos) {
            banco.sql(comando)
                    .param("empresa", empresaId)
                    .param("senha", senha)
                    .param("fuso", FUSO.getId())
                    .param("hoje", LocalDate.ofInstant(agora, FUSO))
                    .param("agora", agora.atOffset(ZoneOffset.UTC))
                    .update();
        }
        Map<Papel, String> acessos = new EnumMap<>(Papel.class);
        usuarios.findByEmpresaId(empresaId, Pageable.unpaged())
                .forEach(usuario -> acessos.put(usuario.getPapel(), tokens.emitir(usuario).token()));
        return new DemonstracaoResponse(acessos);
    }
}
