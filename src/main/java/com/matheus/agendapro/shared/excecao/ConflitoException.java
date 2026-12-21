package com.matheus.agendapro.shared.excecao;

/** Pedido válido que esbarra em algo que já existe: vira 409. */
public class ConflitoException extends RuntimeException {

    private final String codigo;
    private final String titulo;

    private ConflitoException(String codigo, String titulo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
        this.titulo = titulo;
    }

    public static ConflitoException nomeDeServicoEmUso() {
        return new ConflitoException(
                "NOME_DE_SERVICO_EM_USO", "Nome de serviço em uso", "Já existe um serviço com esse nome nesta empresa.");
    }

    public static ConflitoException usuarioJaVinculado() {
        return new ConflitoException(
                "USUARIO_JA_VINCULADO", "Usuário já vinculado", "Esse usuário já está vinculado a outro profissional.");
    }

    public static ConflitoException horarioSobreposto() {
        return new ConflitoException(
                "HORARIO_SOBREPOSTO", "Horário sobreposto",
                "Esse intervalo se sobrepõe a outro horário do profissional no mesmo dia.");
    }

    public static ConflitoException emailDeClienteEmUso() {
        return new ConflitoException(
                "EMAIL_DE_CLIENTE_EM_USO", "E-mail de cliente em uso",
                "Já existe um cliente com esse e-mail nesta empresa.");
    }

    public String getCodigo() {
        return codigo;
    }

    public String getTitulo() {
        return titulo;
    }
}
