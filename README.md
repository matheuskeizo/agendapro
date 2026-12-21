# AgendaPro

Sistema de agendamentos para salões e clínicas, feito para estudar Java, Spring Boot e React. Cada empresa cadastra serviços, profissionais e horários, e os clientes marcam, remarcam e cancelam. Várias empresas usam o mesmo sistema sem ver os dados umas das outras.

> Projeto de estudo, sem fins comerciais. Todos os dados são fictícios.

## Andamento

- [x] Fase 0: planejamento e base
- [x] Fase 1: empresas, usuários e login
- [x] Fase 2: cadastros (serviços, profissionais, horários e bloqueios)
- [x] Fase 3A: clientes (ficha, autocadastro e login do cliente)
- [ ] Fase 3B: agendamento sem conflito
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

## API

Fase 1:

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /empresas` | Qualquer pessoa | Cria a empresa e o primeiro admin dela |
| `POST /auth/login` | Qualquer pessoa | Troca código da empresa, e-mail e senha por um token |
| `GET /me` | Qualquer usuário logado | Mostra quem é você e a sua empresa |
| `POST /usuarios` | Admin | Cadastra um profissional ou alguém da recepção na própria empresa |
| `GET /usuarios` | Admin | Lista os usuários da própria empresa (`?pagina=0&tamanho=20`, máximo 100) |

Fase 2 (cadastros). Em toda rota que tem `{profissionalId}`, um profissional de outra empresa responde 404, igual a um id que não existe.

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /servicos` | Admin | Cadastra um serviço (nome, duração em minutos de 5 a 720, preço) |
| `GET /servicos`, `GET /servicos/{id}` | Qualquer usuário logado | Lista (`?ativo=true`, paginado) e busca |
| `PUT /servicos/{id}` | Admin | Altera o serviço; `"ativo": false` desativa (não existe apagar) |
| `POST /profissionais` | Admin | Cadastra um profissional, com ou sem login (`usuarioId` opcional) |
| `GET /profissionais`, `GET /profissionais/{id}` | Qualquer usuário logado | Lista (`?ativo=true`, paginado) e busca, já com os `servicoIds` |
| `PUT /profissionais/{id}` | Admin | Altera nome, vínculo com o login e `ativo` |
| `PUT /profissionais/{id}/servicos` | Admin | Define o conjunto de serviços que o profissional executa |
| `GET /profissionais/{id}/horarios` | Qualquer usuário logado | Lista os horários de trabalho |
| `POST`, `DELETE /profissionais/{id}/horarios[/{horarioId}]` | Admin ou o próprio profissional | Cria e remove horários de trabalho |
| `GET /profissionais/{id}/bloqueios` | Admin, recepção ou o próprio profissional | Lista folgas e ausências |
| `POST`, `DELETE /profissionais/{id}/bloqueios[/{bloqueioId}]` | Admin ou o próprio profissional | Cria e remove bloqueios |

Fase 3A (clientes). A empresa sai sempre do token, menos no autocadastro, que ainda não tem token e informa o código da empresa no corpo.

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /auth/cadastro` | Qualquer pessoa | O cliente cria a própria conta (código da empresa, nome, telefone, e-mail e senha) e já fica com ficha |
| `POST /clientes` | Admin ou recepção | Cadastra um cliente sem login (nome e telefone obrigatórios, e-mail opcional) |
| `GET /clientes` | Admin ou recepção | Lista (`?busca=` por nome, `?ativo=true`, paginado) |
| `GET /clientes/{id}` | Admin ou recepção | Busca uma ficha |
| `PUT /clientes/{id}` | Admin ou recepção | Altera a ficha; `"ativo": false` desativa (não existe apagar) |
| `GET /clientes/me`, `PUT /clientes/me` | O próprio cliente | Vê e altera nome e telefone da própria ficha |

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

# 4. cadastra um serviço e um profissional, e liga os dois (troque os ids pelos que vierem nas respostas)
curl -s -X POST localhost:8081/servicos -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nome": "Corte feminino", "duracaoMinutos": 60, "preco": 80.00}'
curl -s -X POST localhost:8081/profissionais -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nome": "Bia Lima"}'
curl -s -X PUT localhost:8081/profissionais/1/servicos -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"servicoIds": [1]}'

# 5. segunda-feira (dia 1) das 9h às 12h, e uma folga em hora de Brasília
curl -s -X POST localhost:8081/profissionais/1/horarios -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"diaDaSemana": 1, "horaInicio": "09:00", "horaFim": "12:00"}'
curl -s -X POST localhost:8081/profissionais/1/bloqueios -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"inicio": "2026-12-24T09:00:00-03:00", "fim": "2026-12-24T18:00:00-03:00", "motivo": "Consulta"}'

# 6. um cliente cria a própria conta, entra e vê a própria ficha
curl -s -X POST localhost:8081/auth/cadastro -H 'Content-Type: application/json' -d '{
  "codigoEmpresa": "studio-aurora", "nome": "Joana Dias", "telefone": "(11) 98765-4321",
  "email": "joana@email.com", "senha": "senha-forte-123"
}'
TOKEN_CLIENTE=$(curl -s -X POST localhost:8081/auth/login -H 'Content-Type: application/json' -d '{
  "codigoEmpresa": "studio-aurora", "email": "joana@email.com", "senha": "senha-forte-123"
}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s localhost:8081/clientes/me -H "Authorization: Bearer $TOKEN_CLIENTE"

# 7. o admin cadastra um cliente sem login e busca por nome (o cliente logado levaria 403 aqui)
curl -s -X POST localhost:8081/clientes -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nome": "Maria Souza", "telefone": "(11) 3333-4444"}'
curl -s "localhost:8081/clientes?busca=maria" -H "Authorization: Bearer $TOKEN"
```

### Regras dos cadastros

- **Serviço:** o nome é único dentro da empresa, sem diferenciar maiúsculas de minúsculas ("Corte" e "corte" são o mesmo). Duração de 5 a 720 minutos, preço de 0 para cima com até 2 casas. Não se apaga, só se desativa, porque os agendamentos da Fase 3B vão apontar para ele.
- **Profissional:** tem registro próprio e login opcional. Quando há `usuarioId`, o usuário precisa ser da mesma empresa, ter papel `PROFISSIONAL` e não estar ligado a outro profissional. Na atualização, mandar `usuarioId` em branco desfaz o vínculo e `ativo` em branco mantém o que já está.
- **Serviços do profissional:** `PUT .../servicos` define o conjunto inteiro (lista vazia tira todos). Só a diferença é gravada.
- **Horário de trabalho:** dia da semana de 1 (segunda) a 7 (domingo), horas `HH:mm` na hora local da empresa, início antes do fim. Dois horários do mesmo profissional no mesmo dia não podem se sobrepor, mas podem encostar (09:00 às 12:00 e 12:00 às 14:00). Quem barra é o banco, além da checagem na aplicação. O fim máximo é 23:59, porque `24:00` não existe em `HH:mm`.
- **Bloqueio:** `inicio` e `fim` precisam do deslocamento de fuso (`-03:00` ou `Z`), são guardados como instantes em UTC e o início vem antes do fim. Bloqueios podem se cruzar. O conflito com agendamentos já marcados só passa a valer na Fase 3B, quando os agendamentos existirem.
- **Só a própria agenda:** o profissional cria e apaga horários e bloqueios apenas do registro ligado ao seu login. Em agenda de colega, 403. Em agenda de profissional sem login, só o admin.

### Regras dos clientes

- **Ficha:** nome e telefone são obrigatórios, o e-mail é opcional (em branco vale como sem e-mail). O telefone é guardado só com os dígitos: "(11) 98765-4321" vira `11987654321`. Aceita DDD mais 8 ou 9 dígitos (10 ou 11 no total), e o DDD não começa com zero.
- **E-mail:** quando existe, é único entre os clientes da empresa, sem diferenciar maiúsculas de minúsculas. Quem não tem e-mail não entra na regra.
- **Duas formas de existir:** a recepção cadastra o cliente sem login, ou o próprio cliente se cadastra em `POST /auth/cadastro`, que cria o login (papel `CLIENTE`) e a ficha na mesma transação, ou saem os dois ou nenhum.
- **Autocadastro não assume ficha existente.** Ainda não há confirmação por e-mail (Fase 5), e ligar pela simples digitação de um e-mail deixaria qualquer pessoa tomar a ficha de outra. Então um e-mail que já está em uso, em login ou em ficha, recebe 409 `EMAIL_JA_CADASTRADO`. Consequência conhecida: quem a recepção já cadastrou com e-mail não consegue se autocadastrar com ele.
- **Quem tem login:** o e-mail da ficha é o do login e não muda pela ficha (400). O nome acompanha nos dois lugares. Desativar a ficha desativa o login (e reativar reativa), e o cliente passa a receber 401 no login. O token que ele já tem vale até expirar.
- **Só desativa, não apaga:** os agendamentos da Fase 3B vão apontar para o cliente.
- **Busca por nome** sem diferenciar maiúsculas, e `%` ou `_` na busca valem como caracteres comuns.
- **Rota pública:** o autocadastro é a única rota de escrita em que a empresa vem do corpo (o código) e não do token. Código que não existe responde 404 `EMPRESA_NAO_ENCONTRADA`. Ainda não há limite de tentativas por IP (Fase 7).

### Como o login funciona

- O usuário se identifica com **código da empresa + e-mail + senha**. O mesmo e-mail pode existir em duas empresas, porque a mesma pessoa pode ter conta em dois salões.
- Código e e-mail são guardados e comparados em minúsculas, sem espaços nas pontas.
- A senha é guardada só como hash BCrypt, e o BCrypt só lê 72 bytes, então senhas maiores são recusadas no cadastro.
- O token dura 1 hora e leva o id do usuário (`sub`), a empresa (`empresa`) e o papel (`papel`). Os controllers pegam a empresa sempre do token, nunca do corpo nem da URL.
- Empresa inexistente, e-mail inexistente, senha errada e usuário inativo recebem a mesma resposta (401 `CREDENCIAIS_INVALIDAS`), e todos gastam o mesmo tempo de BCrypt. Quem tenta não descobre quais empresas e e-mails existem.
- As regras por papel e rota ficam no filtro de segurança (`SegurancaConfig`), num lugar só. O que depende do dado (o profissional só mexe na própria agenda) fica no service, em `AcessoAoProfissional`.

Limitações conhecidas: o token vale até expirar (não há refresh nem revogação, e desativar um cliente não derruba o token que ele já tem), e ainda não existe rota para desativar um usuário da equipe.

### Erros

Todo erro vem como `application/problem+json`, com um `codigo` estável para o front-end tratar.

| Status | `codigo` | Quando |
| --- | --- | --- |
| 400 | `DADOS_INVALIDOS` | Campos faltando ou fora do formato (a lista vem em `erros`) |
| 400 | `CORPO_INVALIDO` | Corpo ausente, JSON quebrado ou valor de formato inválido |
| 400 | `PARAMETRO_INVALIDO` | Paginação fora do limite, id ou filtro com tipo errado, fuso horário inexistente, papel que a rota não cria, usuário ou serviço que não existe na empresa, início depois do fim, telefone fora do padrão, e-mail de cliente com login alterado pela ficha |
| 401 | `CREDENCIAIS_INVALIDAS` | Login recusado |
| 401 | `NAO_AUTENTICADO` | Token ausente, inválido ou expirado |
| 403 | `ACESSO_NEGADO` | Token válido, mas o papel não pode usar a rota |
| 404 | `USUARIO_NAO_ENCONTRADO` | O usuário do token não existe mais |
| 404 | `SERVICO_NAO_ENCONTRADO`, `PROFISSIONAL_NAO_ENCONTRADO`, `HORARIO_NAO_ENCONTRADO`, `BLOQUEIO_NAO_ENCONTRADO`, `CLIENTE_NAO_ENCONTRADO` | Não existe com esse id na sua empresa (inclui os que são de outra empresa) |
| 404 | `EMPRESA_NAO_ENCONTRADA` | No autocadastro, não existe empresa com o código informado |
| 409 | `CODIGO_DE_EMPRESA_EM_USO` | Já existe empresa com esse código |
| 409 | `EMAIL_JA_CADASTRADO` | Já existe usuário (ou, no autocadastro, cliente) com esse e-mail nesta empresa |
| 409 | `EMAIL_DE_CLIENTE_EM_USO` | Já existe outro cliente com esse e-mail nesta empresa |
| 409 | `NOME_DE_SERVICO_EM_USO` | Já existe serviço com esse nome nesta empresa |
| 409 | `USUARIO_JA_VINCULADO` | O usuário já está ligado a outro profissional |
| 409 | `HORARIO_SOBREPOSTO` | O horário se sobrepõe a outro do mesmo profissional no mesmo dia |
| 500 | `ERRO_INTERNO` | Falha inesperada (o detalhe vai só para o log) |

## Papéis e permissões

A primeira tabela já está valendo e é conferida por testes (`SegurancaConfigTest` cobre cada papel em cada rota, e `PermissoesDaAgendaIT` e `ClientesIT` rodam com token de verdade). Quem não pode recebe 403, e quem é de outra empresa recebe 404.

| Ação | Admin da empresa | Profissional | Recepção | Cliente |
| --- | --- | --- | --- | --- |
| Gerenciar usuários | Sim | Não | Não | Não |
| Cadastrar e alterar serviços e profissionais | Sim | Não | Não | Não |
| Ver serviços, profissionais e horários de trabalho | Sim | Sim | Sim | Sim |
| Criar e apagar horários de trabalho | De todos | Só os seus | Não | Não |
| Criar e apagar bloqueios | De todos | Só os seus | Não | Não |
| Ver bloqueios | De todos | Só os seus | De todos | Não |
| Cadastrar e alterar fichas de clientes | Sim | Não | Sim | Só a própria (nome e telefone) |
| Ver fichas de clientes | Todas | Não | Todas | Só a própria |
| Criar a própria conta | Rota pública (`POST /auth/cadastro`) | | | |

O profissional não vê fichas de clientes (telefone e e-mail são dado pessoal). Na Fase 3B ele vai ver só o nome do cliente dentro da própria agenda.

Ainda não existe (Fase 3B em diante), mantido como proposta:

| Ação | Admin da empresa | Profissional | Recepção | Cliente |
| --- | --- | --- | --- | --- |
| Ver a agenda | De todos | Só a sua | De todos | Só os seus agendamentos |
| Criar agendamento | Sim | Na própria agenda | Para qualquer cliente | Só para si |
| Cancelar ou remarcar | Sim | Na própria agenda | Sim | Só os seus, respeitando a antecedência mínima |
| Ver relatórios | Sim | Não | Não | Não |
| Ver o log de auditoria | Sim | Não | Não | Não |

## Modelo de dados

`empresa` e `usuario` existem desde a V2; `servico`, `profissional`, `profissional_servico`, `horario_de_trabalho` e `bloqueio` vieram na V3, e `cliente` na V4. Agendamento, notificação e auditoria ainda são rascunho. Toda tabela, menos `empresa`, carrega também `empresa_id` (omitido no desenho para não poluir).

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
        varchar nome "único na empresa, sem diferenciar caixa"
        int duracao_minutos "de 5 a 720"
        numeric preco
        boolean ativo
    }
    PROFISSIONAL {
        bigint id PK
        bigint empresa_id FK
        varchar nome
        bigint usuario_id FK "opcional, no máximo um profissional por usuário"
        boolean ativo
    }
    HORARIO_DE_TRABALHO {
        bigint id PK
        bigint empresa_id FK
        bigint profissional_id FK
        smallint dia_da_semana "1 (segunda) a 7 (domingo)"
        time hora_inicio
        time hora_fim "sem sobreposição no mesmo dia"
    }
    BLOQUEIO {
        bigint id PK
        bigint empresa_id FK
        bigint profissional_id FK
        timestamptz inicio
        timestamptz fim
        varchar motivo "opcional"
    }
    CLIENTE {
        bigint id PK
        bigint empresa_id FK
        varchar nome
        varchar telefone "só dígitos, 10 ou 11"
        varchar email "opcional, único na empresa quando existe"
        bigint usuario_id FK "opcional: o login do cliente"
        boolean ativo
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
| Profissional | Registro próprio, com login opcional | Tem profissional que não usa o sistema, e a agenda dele precisa existir do mesmo jeito |
| Dado de outra empresa | 404, nunca 403 | 403 confirmaria que o id existe. A resposta é igual à de um id que não existe |
| Duas camadas de permissão | Papel e rota no `SegurancaConfig`; "só a própria agenda" no service | A primeira regra não precisa do banco, a segunda depende do dado |
| Ligações entre tabelas | Chaves estrangeiras compostas `(id, empresa_id)` | O banco recusa ligar um horário de uma empresa a um profissional de outra, mesmo que a aplicação erre |
| Apagar | Serviço e profissional se desativam; horário e bloqueio se apagam | Agendamentos futuros vão apontar para serviço e profissional |
| Horário de trabalho | `TIME` na hora local da empresa; bloqueio em `TIMESTAMPTZ` | O expediente se repete toda semana na hora do relógio, a folga é um momento específico |
| Cliente | Pode ter login próprio (autocadastro) ou ser cadastrado só pela recepção | Mais realista, e custa pouco |
| Autocadastro | Rota pública que cria login `CLIENTE` e ficha numa transação e nunca assume uma ficha existente | Sem confirmação por e-mail, ligar pelo e-mail deixaria alguém tomar a ficha (e o histórico) de outra pessoa. A confirmação entra na Fase 5 |
| Ficha de cliente | Só admin e recepção; o cliente só a própria, em `/clientes/me` | Telefone e e-mail são dado pessoal, e o profissional só precisa do nome na agenda |
| Login segue a ficha | Desativar a ficha desativa o login; o e-mail do login não muda pela ficha | Um cliente desativado não pode continuar entrando, e e-mail e login divergentes o deixariam sem acesso |
| Telefone | Só dígitos, 10 ou 11, DDD sem zero à frente | Um formato só no banco, e a tela formata como quiser |
| Cancelamento pelo cliente | Mínimo de 2 horas de antecedência; admin e recepção cancelam a qualquer hora | Regra de negócio confirmada para a Fase 3B |
| Fora do escopo | Redis, WebSocket e microsserviços | Nenhum problema do projeto pede isso |

## Estrutura

```text
.
├── docker-compose.yml     PostgreSQL e Mailpit
├── .env.example           modelo das variáveis (o .env não vai pro Git)
└── src/
    ├── main/java/         código da API (com.matheus.agendapro): auth, empresa, usuario, servico, profissional, agenda, cliente, config, shared
    ├── main/resources/    application.yml e migrações Flyway (db/migration)
    └── test/              testes (integração em integracao/)
```
