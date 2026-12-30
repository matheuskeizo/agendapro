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

    public static ConflitoException horarioOcupado() {
        return new ConflitoException(
                "HORARIO_OCUPADO", "Horário ocupado", "Esse horário não está mais livre. Escolha outro.");
    }

    public static ConflitoException antecedenciaMinima() {
        return new ConflitoException(
                "ANTECEDENCIA_MINIMA", "Antecedência mínima",
                "Está muito em cima da hora para cancelar ou remarcar por aqui. Fale com a recepção.");
    }

    public static ConflitoException agendamentoEncerrado() {
        return new ConflitoException(
                "AGENDAMENTO_ENCERRADO", "Agendamento encerrado",
                "Esse agendamento já foi cancelado ou encerrado e não pode mais mudar.");
    }

    public static ConflitoException agendamentoNaoIniciado() {
        return new ConflitoException(
                "AGENDAMENTO_NAO_INICIADO", "Agendamento não iniciado",
                "Só dá para concluir ou marcar falta depois do horário de início.");
    }

    public static ConflitoException bloqueioSobreAgendamento() {
        return new ConflitoException(
                "BLOQUEIO_SOBRE_AGENDAMENTO", "Bloqueio sobre agendamento",
                "Já existe agendamento nesse período. Cancele ou remarque antes de bloquear.");
    }

    public static ConflitoException jaNaEspera() {
        return new ConflitoException(
                "JA_NA_ESPERA", "Já na lista de espera", "Você já está na lista de espera deste dia.");
    }

    public String getCodigo() {
        return codigo;
    }

    public String getTitulo() {
        return titulo;
    }
}
