package com.matheus.agendapro.notificacao.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.matheus.agendapro.config.NotificacaoProperties;
import com.matheus.agendapro.notificacao.model.Notificacao;
import com.matheus.agendapro.notificacao.repository.NotificacaoRepository;

/**
 * Entrega os e-mails da fila, um por transação: a falha de um não desfaz o envio dos outros. Se a aplicação
 * cair entre enviar e gravar, aquele e-mail sai de novo; repetir um aviso é melhor do que perdê-lo.
 */
@Service
public class CarteiroService {

    private static final Logger LOG = LoggerFactory.getLogger(CarteiroService.class);

    private final NotificacaoRepository notificacoes;
    private final JavaMailSender correio;
    private final NotificacaoProperties propriedades;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public CarteiroService(
            NotificacaoRepository notificacoes,
            JavaMailSender correio,
            NotificacaoProperties propriedades,
            PlatformTransactionManager transacoes,
            Clock relogio) {
        this.notificacoes = notificacoes;
        this.correio = correio;
        this.propriedades = propriedades;
        this.transacao = new TransactionTemplate(transacoes);
        this.relogio = relogio;
    }

    public void enviarPendentes() {
        while (Boolean.TRUE.equals(transacao.execute(status -> enviarProxima()))) {
            // cada volta é uma transação; para quando a fila esvazia
        }
    }

    private boolean enviarProxima() {
        Instant agora = relogio.instant();
        Optional<Notificacao> proxima = notificacoes.travarProxima(agora);
        proxima.ifPresent(notificacao -> {
            try {
                correio.send(mensagem(notificacao));
                notificacao.registrarEnvio(agora);
            } catch (MailException e) {
                notificacao.registrarFalha(agora);
                // só o id e o tipo do erro: a mensagem do servidor pode trazer o endereço do cliente
                LOG.warn("Falha ao enviar a notificação {} (tentativa {}): {}",
                        notificacao.getId(), notificacao.getTentativas(), e.getClass().getSimpleName());
            }
        });
        return proxima.isPresent();
    }

    private SimpleMailMessage mensagem(Notificacao notificacao) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(propriedades.remetente());
        mensagem.setTo(notificacao.getDestinatario());
        mensagem.setSubject(notificacao.getAssunto());
        mensagem.setText(notificacao.getTexto());
        return mensagem;
    }
}
