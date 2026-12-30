package com.matheus.agendapro.notificacao.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.PlatformTransactionManager;

import com.matheus.agendapro.config.NotificacaoProperties;
import com.matheus.agendapro.notificacao.model.Notificacao;
import com.matheus.agendapro.notificacao.model.TipoDeNotificacao;
import com.matheus.agendapro.notificacao.repository.NotificacaoRepository;

class CarteiroServiceTest {

    private static final Instant AGORA = Instant.parse("2027-01-04T12:00:00Z");

    private final NotificacaoRepository notificacoes = mock(NotificacaoRepository.class);
    private final JavaMailSender correio = mock(JavaMailSender.class);
    private final CarteiroService carteiro = new CarteiroService(notificacoes, correio,
            new NotificacaoProperties("agenda@email.com", "http://localhost:5173", Duration.ofHours(24)),
            mock(PlatformTransactionManager.class), Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void deveGuardarParaTentarMaisTardeQuandoOCorreioFalha() {
        Notificacao aviso = new Notificacao(
                3L, TipoDeNotificacao.VAGA, "joana@email.com", null, null, "Assunto", "Texto", AGORA);
        when(notificacoes.travarProxima(AGORA)).thenReturn(Optional.of(aviso), Optional.of(aviso), Optional.empty());
        doThrow(new MailSendException("fora do ar")).when(correio).send(any(SimpleMailMessage.class));

        carteiro.enviarPendentes();

        assertThat(aviso.getEnviadaEm()).isNull();
        assertThat(aviso.getTentativas()).isEqualTo(2);
        // espera 2 minutos depois da primeira falha e 4 depois da segunda
        assertThat(aviso.getProximaTentativaEm()).isEqualTo(AGORA.plus(Duration.ofMinutes(4)));
    }
}
