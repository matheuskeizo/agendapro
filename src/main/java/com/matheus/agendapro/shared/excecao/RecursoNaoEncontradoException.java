package com.matheus.agendapro.shared.excecao;

/**
 * Serve também para dado de outra empresa: quem pede um id que não é da sua empresa recebe o mesmo
 * 404 de quem pede um id que nunca existiu.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

    private final String codigo;
    private final String titulo;

    private RecursoNaoEncontradoException(String codigo, String titulo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
        this.titulo = titulo;
    }

    public static RecursoNaoEncontradoException servico() {
        return new RecursoNaoEncontradoException("SERVICO_NAO_ENCONTRADO", "Serviço não encontrado", "Serviço não encontrado.");
    }

    public static RecursoNaoEncontradoException profissional() {
        return new RecursoNaoEncontradoException(
                "PROFISSIONAL_NAO_ENCONTRADO", "Profissional não encontrado", "Profissional não encontrado.");
    }

    public static RecursoNaoEncontradoException horario() {
        return new RecursoNaoEncontradoException(
                "HORARIO_NAO_ENCONTRADO", "Horário não encontrado", "Horário de trabalho não encontrado.");
    }

    public static RecursoNaoEncontradoException bloqueio() {
        return new RecursoNaoEncontradoException(
                "BLOQUEIO_NAO_ENCONTRADO", "Bloqueio não encontrado", "Bloqueio não encontrado.");
    }

    public static RecursoNaoEncontradoException cliente() {
        return new RecursoNaoEncontradoException(
                "CLIENTE_NAO_ENCONTRADO", "Cliente não encontrado", "Cliente não encontrado.");
    }

    public static RecursoNaoEncontradoException agendamento() {
        return new RecursoNaoEncontradoException(
                "AGENDAMENTO_NAO_ENCONTRADO", "Agendamento não encontrado", "Agendamento não encontrado.");
    }

    public static RecursoNaoEncontradoException espera() {
        return new RecursoNaoEncontradoException(
                "ESPERA_NAO_ENCONTRADA", "Espera não encontrada", "Você não está nessa lista de espera.");
    }

    public static RecursoNaoEncontradoException empresa() {
        return new RecursoNaoEncontradoException(
                "EMPRESA_NAO_ENCONTRADA", "Empresa não encontrada", "Não existe empresa com esse código.");
    }

    public String getCodigo() {
        return codigo;
    }

    public String getTitulo() {
        return titulo;
    }
}
