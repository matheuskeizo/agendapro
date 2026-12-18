# AgendaPro

Sistema de agendamentos para salões e clínicas, feito para estudar Java, Spring Boot e React. Cada empresa cadastra serviços, profissionais e horários, e os clientes marcam, remarcam e cancelam. Várias empresas usam o mesmo sistema sem ver os dados umas das outras.

> Projeto de estudo, sem fins comerciais. Todos os dados são fictícios.

## Andamento

- [x] Fase 0: planejamento e base
- [x] Fase 1: empresas, usuários e login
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

Java 25, Spring Boot 4.1, Maven, PostgreSQL 17 com Flyway, Spring Security com JWT, Docker Compose e Testcontainers. Entram nas próximas fases: e-mail (Mailpit no desenvolvimento) e React com TypeScript.

## Pré-requisitos

- JDK 25
- Maven 3.9 ou superior (o IntelliJ já traz um)
- Docker com Docker Compose

## Como rodar

```bash
cp .env.example .env
```

Edite o `.env` e troque duas coisas: a senha do banco e o `JWT_SECRET`, que assina os tokens de login. O valor de exemplo é curto de propósito: a aplicação se recusa a subir com um segredo de menos de 32 caracteres. Para gerar um:

```bash
openssl rand -base64 48
```

Depois:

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

## API (Fase 1)

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /empresas` | Qualquer pessoa | Cria a empresa e o primeiro admin dela |
| `POST /auth/login` | Qualquer pessoa | Troca código da empresa, e-mail e senha por um token |
| `GET /me` | Qualquer usuário logado | Mostra quem é você e a sua empresa |
| `POST /usuarios` | Admin | Cadastra um profissional ou alguém da recepção na própria empresa |
| `GET /usuarios` | Admin | Lista os usuários da própria empresa (`?pagina=0&tamanho=20`, máximo 100) |

Um passeio completo pela API:

```bash
# 1. cria a empresa e o admin
curl -s -X POST localhost:8081/empresas -H 'Content-Type: application/json' -d '{
  "nomeEmpresa": "Studio Aurora", "codigo": "studio-aurora", "fusoHorario": "America/Sao_Paulo",
  "nomeAdmin": "Ana Souza", "email": "ana@email.com", "senha": "senha-forte-123"
}'

# 2. entra e guarda o token
TOKEN=$(curl -s -X POST localhost:8081/auth/login -H 'Content-Type: application/json' -d '{
  "codigoEmpresa": "studio-aurora", "email": "ana@email.com", "senha": "senha-forte-123"
}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

# 3. usa o token
curl -s localhost:8081/me -H "Authorization: Bearer $TOKEN"
```

### Como o login funciona

- O usuário se identifica com **código da empresa + e-mail + senha**. O mesmo e-mail pode existir em duas empresas, porque a mesma pessoa pode ter conta em dois salões.
- Código e e-mail são guardados e comparados em minúsculas, sem espaços nas pontas.
- A senha é guardada só como hash BCrypt, e o BCrypt só lê 72 bytes, então senhas maiores são recusadas no cadastro.
- O token dura 1 hora e leva o id do usuário (`sub`), a empresa (`empresa`) e o papel (`papel`). Os controllers pegam a empresa sempre do token, nunca do corpo nem da URL.
- Empresa inexistente, e-mail inexistente, senha errada e usuário inativo recebem a mesma resposta (401 `CREDENCIAIS_INVALIDAS`), e todos gastam o mesmo tempo de BCrypt. Quem tenta não descobre quais empresas e e-mails existem.
- As regras por papel ficam no filtro de segurança (`SegurancaConfig`), num lugar só: `/usuarios` é só do admin.

Limitações conhecidas: o token vale até expirar (não há refresh nem revogação), e ainda não existe rota para desativar um usuário.

### Erros

Todo erro vem como `application/problem+json`, com um `codigo` estável para o front-end tratar.

| Status | `codigo` | Quando |
| --- | --- | --- |
| 400 | `DADOS_INVALIDOS` | Campos faltando ou fora do formato (a lista vem em `erros`) |
| 400 | `CORPO_INVALIDO` | Corpo ausente, JSON quebrado ou valor de formato inválido |
| 400 | `PARAMETRO_INVALIDO` | Paginação fora do limite, fuso horário inexistente, papel que a rota não cria |
| 401 | `CREDENCIAIS_INVALIDAS` | Login recusado |
| 401 | `NAO_AUTENTICADO` | Token ausente, inválido ou expirado |
| 403 | `ACESSO_NEGADO` | Token válido, mas o papel não pode usar a rota |
| 404 | `USUARIO_NAO_ENCONTRADO` | O usuário do token não existe mais |
| 409 | `CODIGO_DE_EMPRESA_EM_USO` | Já existe empresa com esse código |
| 409 | `EMAIL_JA_CADASTRADO` | Já existe usuário com esse e-mail nesta empresa |
| 500 | `ERRO_INTERNO` | Falha inesperada (o detalhe vai só para o log) |

## Papéis e permissões

Proposta inicial, ainda sujeita a ajuste na fase 2. Por enquanto só a primeira linha existe: o admin gerencia os usuários e os outros papéis são barrados em `/usuarios`.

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

`empresa` e `usuario` já existem (migração V2); o resto é o rascunho da Fase 0. Toda tabela, menos `empresa`, carrega também `empresa_id` (omitido no desenho para não poluir).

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
        varchar codigo UK
        varchar nome
        varchar fuso_horario
    }
    USUARIO {
        bigint id PK
        bigint empresa_id FK
        varchar nome
        varchar email "único dentro da empresa"
        varchar senha_hash
        varchar papel "ADMIN, PROFISSIONAL, RECEPCAO ou CLIENTE"
        boolean ativo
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
| Filtro por empresa | Explícito: todo método de repositório recebe o `empresaId` | Fácil de ler e de testar. A alternativa automática do Hibernate esconde o filtro; fica para avaliar na fase 4, conferindo antes se ela cobre SQL nativo |
| Login | Código da empresa + e-mail + senha | O e-mail só é único dentro da empresa |
| Falha de login | Sempre a mesma resposta e o mesmo custo de BCrypt | Não revela quais empresas e e-mails existem |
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
    ├── main/java/         código da API (com.matheus.agendapro): auth, empresa, usuario, config, shared
    ├── main/resources/    application.yml e migrações Flyway (db/migration)
    └── test/              testes (integração em integracao/)
```
