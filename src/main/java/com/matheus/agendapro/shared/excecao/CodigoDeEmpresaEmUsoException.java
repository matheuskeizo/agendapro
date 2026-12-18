package com.matheus.agendapro.shared.excecao;

public class CodigoDeEmpresaEmUsoException extends RuntimeException {

    public CodigoDeEmpresaEmUsoException() {
        super("Já existe uma empresa com este código. Escolha outro.");
    }
}
