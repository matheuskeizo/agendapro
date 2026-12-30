-- O e-mail de "esqueci a senha" usa a mesma fila dos outros avisos.
ALTER TABLE notificacao DROP CONSTRAINT ck_notificacao_tipo;
ALTER TABLE notificacao ADD CONSTRAINT ck_notificacao_tipo
    CHECK (tipo IN ('CONFIRMACAO', 'REMARCACAO', 'CANCELAMENTO', 'LEMBRETE', 'VAGA', 'SENHA'));
