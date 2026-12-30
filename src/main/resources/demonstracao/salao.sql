-- Enche um salão recém-criado, com datas em volta de hoje. Não é migração: roda a cada visita à demonstração.
-- Nada é sorteado: a conta com dia, profissional e vaga espalha os casos, e o resultado é sempre válido.

INSERT INTO usuario (empresa_id, nome, email, senha_hash, papel, criado_em)
SELECT :empresa, nome, email, :senha, papel, :agora
FROM (VALUES ('Ana Souza', 'ana@email.com', 'ADMIN'), ('Dani Rocha', 'dani@email.com', 'RECEPCAO'),
             ('Bia Lima', 'bia@email.com', 'PROFISSIONAL'), ('Joana Dias', 'joana@email.com', 'CLIENTE')
     ) AS v (nome, email, papel);

INSERT INTO servico (empresa_id, nome, duracao_minutos, preco, criado_em)
SELECT :empresa, nome, minutos, preco, :agora
FROM (VALUES ('Corte', 45, 80), ('Escova', 45, 60), ('Coloração', 120, 220), ('Manicure', 45, 45), ('Sobrancelha', 30, 40)
     ) AS v (nome, minutos, preco);

INSERT INTO profissional (empresa_id, nome, usuario_id, criado_em)
SELECT :empresa, v.nome, u.id, :agora
FROM (VALUES (1, 'Bia Lima'), (2, 'Caio Reis'), (3, 'Eva Martins'), (4, 'Lia Campos')) AS v (ordem, nome)
LEFT JOIN usuario u ON u.empresa_id = :empresa AND u.nome = v.nome
ORDER BY v.ordem;

INSERT INTO profissional_servico (empresa_id, profissional_id, servico_id)
SELECT :empresa, p.id, s.id
FROM (VALUES ('Bia Lima', 'Corte'), ('Bia Lima', 'Escova'), ('Bia Lima', 'Coloração'),
             ('Caio Reis', 'Corte'), ('Caio Reis', 'Escova'),
             ('Eva Martins', 'Manicure'), ('Eva Martins', 'Sobrancelha'),
             ('Lia Campos', 'Coloração'), ('Lia Campos', 'Escova'), ('Lia Campos', 'Sobrancelha')
     ) AS v (quem, faz)
JOIN profissional p ON p.empresa_id = :empresa AND p.nome = v.quem
JOIN servico s ON s.empresa_id = :empresa AND s.nome = v.faz;

-- abre todos os dias, para a agenda não estar vazia para quem visita no domingo
INSERT INTO horario_de_trabalho (empresa_id, profissional_id, dia_da_semana, hora_inicio, hora_fim)
SELECT :empresa, p.id, dia, h.inicio, h.fim
FROM profissional p, generate_series(1, 7) AS dia,
     (VALUES (TIME '09:00', TIME '12:30'), (TIME '13:00', TIME '18:00')) AS h (inicio, fim)
WHERE p.empresa_id = :empresa;

INSERT INTO cliente (empresa_id, nome, telefone, email, usuario_id, criado_em)
SELECT :empresa, v.nome, '119000000' || lpad(v.ordem::text, 2, '0'), u.email, u.id, :agora
FROM unnest(ARRAY['Joana Dias', 'Maria Oliveira', 'Paula Nunes', 'Rita Moraes', 'Tiago Alves', 'Clara Pinto', 'Sofia Ramos',
                  'Marina Costa', 'Bruno Teles', 'Helena Prado', 'Igor Matos', 'Lara Freitas', 'Nina Barros', 'Otávio Reis',
                  'Renata Lopes', 'Vera Cunha']) WITH ORDINALITY AS v (nome, ordem)
LEFT JOIN usuario u ON u.empresa_id = :empresa AND u.papel = 'CLIENTE' AND u.nome = v.nome
ORDER BY v.ordem;

-- a folga: Caio sai mais cedo amanhã
INSERT INTO bloqueio (empresa_id, profissional_id, inicio, fim, motivo, criado_em)
SELECT :empresa, id, (:hoje::date + 1 + TIME '15:00') AT TIME ZONE :fuso, (:hoje::date + 1 + TIME '18:00') AT TIME ZONE :fuso,
       'Curso', :agora
FROM profissional WHERE empresa_id = :empresa AND nome = 'Caio Reis';

-- cinco vagas por dia para cada profissional, das quais umas sete em dez ficam ocupadas
INSERT INTO agendamento (empresa_id, profissional_id, cliente_id, servico_id, inicio, fim, preco, status, criado_em, da_espera)
SELECT :empresa, p.id, c.id, s.id, h.inicio, h.fim, s.preco,
       CASE WHEN n.caso % 11 = 0 THEN 'CANCELADO'
            WHEN h.fim > :agora THEN 'AGENDADO'
            WHEN n.caso % 13 = 0 THEN 'FALTOU'
            ELSE 'CONCLUIDO' END,
       least(h.inicio - interval '3 days', :agora::timestamptz - n.caso * interval '7 minutes'),
       n.caso % 12 = 0
FROM generate_series(-45, 10) AS d (dia)
CROSS JOIN (SELECT id, row_number() OVER (ORDER BY id)::int - 1 AS ordem, nome
            FROM profissional WHERE empresa_id = :empresa) p
CROSS JOIN (VALUES (0, TIME '09:00'), (1, TIME '11:00'), (2, TIME '13:00'), (3, TIME '15:00'), (4, TIME '16:30')) AS v (ordem, hora)
CROSS JOIN LATERAL (SELECT (d.dia + 45) * 17 + p.ordem * 7 + v.ordem * 3 + 1 AS caso) n
JOIN (SELECT id, row_number() OVER (ORDER BY id)::int - 1 AS ordem FROM cliente WHERE empresa_id = :empresa) c
  ON c.ordem = ((d.dia + 45) * 5 + p.ordem + v.ordem * 4) % 16
CROSS JOIN LATERAL (
    -- a coloração leva 2 horas e só cabe na primeira e na terceira vaga
    SELECT s.*, row_number() OVER (ORDER BY s.id) - 1 AS ordem, count(*) OVER () AS quantos
    FROM servico s JOIN profissional_servico ps ON ps.servico_id = s.id AND ps.profissional_id = p.id
    WHERE s.duracao_minutos <= 45 OR v.ordem IN (0, 2)) s
CROSS JOIN LATERAL (
    SELECT i.inicio, i.inicio + s.duracao_minutos * interval '1 minute' AS fim
    FROM (SELECT (:hoje::date + d.dia + v.hora + p.ordem * interval '15 minutes') AT TIME ZONE :fuso AS inicio) i) h
WHERE s.ordem = n.caso % s.quantos
  AND n.caso % 10 < 7
  AND NOT (p.nome = 'Caio Reis' AND d.dia = 1 AND v.ordem >= 2);

INSERT INTO espera (empresa_id, cliente_id, profissional_id, servico_id, dia, criada_em)
SELECT :empresa, c.id, p.id, s.id, :hoje::date + 2, :agora
FROM cliente c, profissional p, servico s
WHERE c.empresa_id = :empresa AND c.nome = 'Joana Dias'
  AND p.empresa_id = :empresa AND p.nome = 'Bia Lima'
  AND s.empresa_id = :empresa AND s.nome = 'Corte';

-- o histórico das marcações que ainda vão acontecer, feitas pela recepção
INSERT INTO auditoria (empresa_id, usuario_id, descricao, em)
SELECT :empresa, u.id, format('Marcou %s de %s com %s em %s', s.nome, c.nome, p.nome,
                              to_char(a.inicio AT TIME ZONE :fuso, 'DD/MM/YYYY HH24:MI')), a.criado_em
FROM agendamento a
JOIN servico s ON s.id = a.servico_id JOIN cliente c ON c.id = a.cliente_id JOIN profissional p ON p.id = a.profissional_id
JOIN usuario u ON u.empresa_id = :empresa AND u.papel = 'RECEPCAO'
WHERE a.empresa_id = :empresa AND a.status = 'AGENDADO'
ORDER BY a.criado_em, a.id
