package com.matheus.agendapro.shared.excecao;

public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("Código da empresa, e-mail ou senha inválidos.");
    }
}
