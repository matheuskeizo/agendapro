-- precisa pra restrição de exclusão dos agendamentos (fase 3): sem ela o gist não compara "profissional = X"
CREATE EXTENSION IF NOT EXISTS btree_gist;
