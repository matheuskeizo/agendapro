package com.matheus.agendapro.notificacao.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.matheus.agendapro.notificacao.model.Notificacao;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long> {

    /**
     * A próxima da fila, travada até o fim da transação. SKIP LOCKED: dois carteiros ao mesmo tempo pegam
     * e-mails diferentes, sem repetir nem esperar. Depois de 10 falhas (cerca de 17 horas), desiste.
     */
    @Query(nativeQuery = true, value = """
            SELECT * FROM notificacao
            WHERE enviada_em IS NULL AND tentativas < 10 AND proxima_tentativa_em <= :agora
            ORDER BY proxima_tentativa_em, id
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """)
    Optional<Notificacao> travarProxima(@Param("agora") Instant agora);
}
