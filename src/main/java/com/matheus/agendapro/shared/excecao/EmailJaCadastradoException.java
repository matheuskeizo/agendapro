package com.matheus.agendapro.shared.excecao;

public class EmailJaCadastradoException extends RuntimeException {

    public EmailJaCadastradoException() {
        super("Já existe um usuário com este e-mail nesta empresa.");
    }
}
