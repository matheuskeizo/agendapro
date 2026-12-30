package com.matheus.agendapro.auth;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.matheus.agendapro.usuario.model.Papel;

/**
 * Lê o usuário, a empresa e o papel do token da requisição. É a única porta de entrada da empresa
 * nos controllers: o que vem no corpo ou na URL nunca decide de que empresa é o dado.
 */
@Component
public class SessaoAtual {

    public static final String CLAIM_EMPRESA = "empresa";
    public static final String CLAIM_PAPEL = "papel";
    public static final String CLAIM_VERSAO = "versao";

    public UsuarioLogado usuario() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || !(autenticacao.getPrincipal() instanceof Jwt jwt)) {
            throw new AuthenticationCredentialsNotFoundException("Nenhum usuário autenticado.");
        }
        Number empresa = jwt.getClaim(CLAIM_EMPRESA);
        String papel = jwt.getClaimAsString(CLAIM_PAPEL);
        if (jwt.getSubject() == null || empresa == null || papel == null) {
            throw new BadCredentialsException("O token não traz os dados do usuário.");
        }
        try {
            return new UsuarioLogado(Long.parseLong(jwt.getSubject()), empresa.longValue(), Papel.valueOf(papel));
        } catch (IllegalArgumentException e) {
            throw new BadCredentialsException("O token traz dados do usuário em formato inválido.", e);
        }
    }
}
