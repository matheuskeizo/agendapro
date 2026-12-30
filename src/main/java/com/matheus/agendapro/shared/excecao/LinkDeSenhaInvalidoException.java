package com.matheus.agendapro.shared.excecao;

public class LinkDeSenhaInvalidoException extends RuntimeException {

    public LinkDeSenhaInvalidoException() {
        super("Este link já foi usado ou venceu. Peça outro em \"Esqueci a senha\".");
    }
}
