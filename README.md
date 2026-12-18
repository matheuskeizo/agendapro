# AgendaPro

Sistema de agendamentos para salões e clínicas, feito para estudar Java, Spring Boot e React. Cada empresa cadastra serviços, profissionais e horários, e os clientes marcam, remarcam e cancelam. Várias empresas usam o mesmo sistema sem ver os dados umas das outras.

> Projeto de estudo, sem fins comerciais. Todos os dados são fictícios.

## Andamento

- [x] Fase 0: planejamento e base
- [ ] Fase 1: empresas, usuários e login
- [ ] Fase 2: cadastros (serviços, profissionais, horários)
- [ ] Fase 3: agendamento sem conflito
- [ ] Fase 4: isolamento entre empresas e auditoria
- [ ] Fase 5: notificações por e-mail
- [ ] Fase 6: front-end em React
- [ ] Fase 7: acabamento (CI, README final, demo)

## O que o projeto quer mostrar

- **Agendamento sem conflito.** Duas pessoas tentando o mesmo horário ao mesmo tempo: só uma consegue, e quem garante é o banco (restrição de exclusão do PostgreSQL), com teste de concorrência.
- **Isolamento entre empresas.** Todas dividem o mesmo banco. Uma suíte de testes tenta ler, alterar e apagar dados de uma empresa usando o token de outra.
- **Papéis e permissões.** Admin da empresa, profissional, recepção e cliente, cada um com o que pode fazer.
- **Interface completa** em React, com calendário, cadastros e relatórios.

## Stack

Java 25, Spring Boot 4.1, Maven, PostgreSQL 17 com Flyway, Docker Compose e Testcontainers. Entram nas próximas fases: Spring Security com JWT, e-mail (Mailpit no desenvolvimento) e React com TypeScript.

## Pré-requisitos

- JDK 25
- Maven 3.9 ou superior (o IntelliJ já traz um)
- Docker com Docker Compose

## Como rodar

```bash
cp .env.example .env
```

Edite o `.env` e troque a senha do banco. Depois:

```bash
docker compose up -d
mvn spring-boot:run
```

Confira em <http://localhost:8081/actuator/health>. Deve responder `{"status":"UP"}`.

As portas padrão (5433, 8081, 8026 e 1026) são diferentes das do FinTrack de propósito, para os dois projetos rodarem juntos.

## Testes

```bash
mvn verify
```

Os testes de integração (`*IT`) sobem a aplicação contra um PostgreSQL de verdade em container, então o Docker precisa estar ligado.

## Papéis e permissões

Proposta inicial, ainda sujeita a ajuste nas fases 1 e 2.

| Ação | Admin da empresa | Profissional | Recepção | Cliente |
| --- | --- | --- | --- | --- |
| Gerenciar empresa e usuários | Sim | Não | Não | Não |
| Cadastrar serviços | Sim | Não | Não | Não |
| Cadastrar profissionais | Sim | Não | Não | Não |
| Definir horários de trabalho | Todos | Só os seus | Não | Não |
| Ver a agenda | De todos | Só a sua | De todos | Só os seus agendamentos |
| Criar agendamento | Sim | Na própria agenda | Para qualquer cliente | Só para si |
| Cancelar ou remarcar | Sim | Na própria agenda | Sim | Só os seus, respeitando a antecedência mínima |
| Ver relatórios | Sim | Não | Não | Não |
| Ver o log de auditoria | Sim | Não | Não | Não |

## Modelo de dados

Rascunho da Fase 0. Toda tabela, menos `empresa`, carrega também `empresa_id` (omitido no desenho para não poluir).

```mermaid
erDiagram
    EMPRESA ||--o{ USUARIO : tem
    EMPRESA ||--o{ SERVICO : oferece
    EMPRESA ||--o{ PROFISSIONAL : emprega
    EMPRESA ||--o{ CLIENTE : atende
    USUARIO |o--o| PROFISSIONAL : "pode ser"
    USUARIO |o--o| CLIENTE : "pode ter login"
    PROFISSIONAL }o--o{ SERVICO : executa
    PROFISSIONAL ||--o{ HORARIO_DE_TRABALHO : define
    PROFISSIONAL ||--o{ BLOQUEIO : tem
    PROFISSIONAL ||--o{ AGENDAMENTO : atende
    CLIENTE ||--o{ AGENDAMENTO : marca
    SERVICO ||--o{ AGENDAMENTO : "é agendado em"
    AGENDAMENTO ||--o{ NOTIFICACAO : gera
    USUARIO ||--o{ LOG_DE_AUDITORIA : gera

    EMPRESA {
        bigint id PK
        varchar nome
        varchar fuso_horario
    }
    USUARIO {
        bigint id PK
        bigint empresa_id FK
        varchar email
        varchar senha_hash
        varchar papel "ADMIN, PROFISSIONAL, RECEPCAO ou CLIENTE"
    }
    SERVICO {
        bigint id PK
        bigint empresa_id FK
        varchar nome
        int duracao_minutos
        numeric preco
    }
    AGENDAMENTO {
        bigint id PK
        bigint empresa_id FK
        bigint profissional_id FK
        bigint cliente_id FK
        bigint servico_id FK
        timestamptz inicio
        timestamptz fim
        varchar status "AGENDADO, CONCLUIDO, CANCELADO ou FALTOU"
    }
```

## Decisões

| Tema | Decisão | Por quê |
| --- | --- | --- |
| Multiempresa | Um banco e um schema para todas, separadas por `empresa_id` | Simples de operar e de testar. O risco é esquecer um filtro, e por isso existe a suíte de isolamento (fase 4) |
| Quem é a empresa da requisição | Vem do token JWT, nunca do corpo nem da URL | O que o cliente envia, ele pode forjar |
| Conflito de horário | Garantido no banco por restrição de exclusão (`btree_gist`), além da checagem na aplicação | Só validar na aplicação falha quando duas requisições chegam juntas |
| Intervalos | O início conta e o fim não | 10h00 às 10h30 e 10h30 às 11h00 convivem |
| Horários | `TIMESTAMPTZ`, com fuso por empresa | "9h" depende de onde a empresa fica |
| Duração | Definida por serviço | Deixa o cálculo de horários livres interessante |
| Cliente | Pode ter login próprio ou ser cadastrado só pela recepção | Mais realista, e custa pouco |
| Fora do escopo | Redis, WebSocket e microsserviços | Nenhum problema do projeto pede isso |

## Estrutura

```text
.
├── docker-compose.yml     PostgreSQL e Mailpit
├── .env.example           modelo das variáveis (o .env não vai pro Git)
└── src/
    ├── main/java/         código da API (com.matheus.agendapro)
    ├── main/resources/    application.yml e migrações Flyway (db/migration)
    └── test/              testes (integração em integracao/)
```
