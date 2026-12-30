-- O token leva este número. Tirar o acesso ou trocar a senha soma 1, e os tokens antigos param de valer.
ALTER TABLE usuario ADD COLUMN versao_da_sessao INTEGER NOT NULL DEFAULT 1;

-- Uma linha por conta ou endereço que tentou há pouco. Fica no banco para valer em todas as instâncias.
CREATE TABLE tentativa (
    chave     TEXT        PRIMARY KEY,
    vezes     INTEGER     NOT NULL,
    expira_em TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_tentativa_expira ON tentativa (expira_em);
