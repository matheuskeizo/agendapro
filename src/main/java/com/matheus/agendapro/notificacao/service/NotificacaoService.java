package com.matheus.agendapro.notificacao.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.matheus.agendapro.agendamento.model.Agendamento;
import com.matheus.agendapro.agendamento.model.Espera;
import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.cliente.repository.ClienteRepository;
import com.matheus.agendapro.config.NotificacaoProperties;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.notificacao.model.Notificacao;
import com.matheus.agendapro.notificacao.model.TipoDeNotificacao;
import com.matheus.agendapro.notificacao.repository.NotificacaoRepository;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Usuario;

/**
 * Escreve os e-mails e põe na fila, dentro da transação de quem chamou. Não fala com o servidor de e-mail:
 * isso é do CarteiroService. Cliente sem e-mail não recebe nada.
 */
@Service
public class NotificacaoService {

    private static final DateTimeFormatter QUANDO =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM, 'às' HH:mm", Locale.forLanguageTag("pt-BR"));

    private final NotificacaoRepository notificacoes;
    private final EmpresaRepository empresas;
    private final ClienteRepository clientes;
    private final ProfissionalRepository profissionais;
    private final ServicoRepository servicos;
    private final NotificacaoProperties propriedades;
    private final Clock relogio;

    public NotificacaoService(
            NotificacaoRepository notificacoes,
            EmpresaRepository empresas,
            ClienteRepository clientes,
            ProfissionalRepository profissionais,
            ServicoRepository servicos,
            NotificacaoProperties propriedades,
            Clock relogio) {
        this.notificacoes = notificacoes;
        this.empresas = empresas;
        this.clientes = clientes;
        this.profissionais = profissionais;
        this.servicos = servicos;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    public void confirmar(Agendamento agendamento) {
        sobre(agendamento, TipoDeNotificacao.CONFIRMACAO, "Horário confirmado", "Seu horário está marcado:");
    }

    public void avisarRemarcacao(Agendamento agendamento) {
        sobre(agendamento, TipoDeNotificacao.REMARCACAO, "Horário remarcado", "Seu horário mudou. Agora é:");
    }

    public void avisarCancelamento(Agendamento agendamento) {
        sobre(agendamento, TipoDeNotificacao.CANCELAMENTO, "Horário cancelado", "Este horário foi cancelado:");
    }

    public void lembrar(Agendamento agendamento) {
        sobre(agendamento, TipoDeNotificacao.LEMBRETE, "Lembrete do seu horário", "Seu horário está chegando:");
    }

    public void avisarVaga(Espera espera, Instant inicio) {
        String link = "%s/marcar?profissionalId=%d&servicoId=%d&dia=%s".formatted(
                propriedades.enderecoDoSite(), espera.getProfissionalId(), espera.getServicoId(), espera.getDia());
        enfileirar(TipoDeNotificacao.VAGA, espera.getEmpresaId(), espera.getClienteId(), espera.getProfissionalId(),
                espera.getServicoId(), null, inicio, "Abriu um horário", "Abriu um horário no dia que você queria:",
                "O horário não fica reservado: quem marcar primeiro fica com ele.\n" + link);
    }

    /** O código vai depois do #, que o navegador não manda para o servidor: não aparece em log de acesso. */
    public void enviarLinkDeSenha(Usuario usuario, Empresa empresa, String codigo) {
        String texto = """
                Olá, %s!

                Para criar uma senha nova, abra este link. Ele vale por 1 hora e só funciona uma vez:
                %s/nova-senha#%s

                Se você não pediu, ignore este e-mail: a sua senha continua a mesma.

                %s
                """.formatted(usuario.getNome(), propriedades.enderecoDoSite(), codigo, empresa.getNome());
        notificacoes.save(new Notificacao(empresa.getId(), TipoDeNotificacao.SENHA, usuario.getEmail(), null, null,
                "Criar uma senha nova", texto, relogio.instant()));
    }

    private void sobre(Agendamento agendamento, TipoDeNotificacao tipo, String assunto, String abertura) {
        enfileirar(tipo, agendamento.getEmpresaId(), agendamento.getClienteId(), agendamento.getProfissionalId(),
                agendamento.getServicoId(), agendamento.getId(), agendamento.getInicio(), assunto, abertura,
                "Para ver, remarcar ou cancelar: " + propriedades.enderecoDoSite() + "/meus-horarios");
    }

    private void enfileirar(
            TipoDeNotificacao tipo, Long empresaId, Long clienteId, Long profissionalId, Long servicoId,
            Long agendamentoId, Instant inicio, String assunto, String abertura, String fechamento) {
        Cliente cliente = clientes.findByIdAndEmpresaId(clienteId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::cliente);
        if (cliente.getEmail() == null) {
            return;
        }
        Empresa empresa = empresas.findById(empresaId).orElseThrow(RecursoNaoEncontradoException::empresa);
        String servico = servicos.findByIdAndEmpresaId(servicoId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::servico).getNome();
        String profissional = profissionais.findByIdAndEmpresaId(profissionalId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::profissional).getNome();

        String texto = """
                Olá, %s!

                %s
                %s com %s
                %s

                %s

                %s
                """.formatted(cliente.getNome(), abertura, servico, profissional,
                QUANDO.format(inicio.atZone(ZoneId.of(empresa.getFusoHorario()))), fechamento, empresa.getNome());
        notificacoes.save(new Notificacao(
                empresaId, tipo, cliente.getEmail(), agendamentoId, inicio, assunto, texto, relogio.instant()));
    }
}
