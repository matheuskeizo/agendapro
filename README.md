# AgendaPro

[![CI](https://github.com/matheuskeizo/agendapro/actions/workflows/ci.yml/badge.svg)](https://github.com/matheuskeizo/agendapro/actions/workflows/ci.yml)

Agendamento online para salões, clínicas e estúdios.

**[Experimente online](https://agendapro-matheuskeizo.onrender.com)**: clique em *Experimentar sem cadastro* e receba um salão fictício só seu. A hospedagem é gratuita e dorme sem visitas, então o primeiro acesso pode levar cerca de um minuto.

**O problema:** quem marca horário por WhatsApp e caderno acaba colocando duas pessoas no mesmo horário e perde dinheiro quando alguém cancela em cima da hora.

**O que o AgendaPro faz:** mostra só os horários realmente livres, impede a marcação em dobro mesmo com duas pessoas clicando ao mesmo tempo e dá a cada pessoa da equipe só o acesso de que ela precisa. Várias empresas usam o mesmo sistema sem ver os dados umas das outras.

![Duas clientes clicam no mesmo horário ao mesmo tempo: uma fica com ele e a outra recebe a lista atualizada](docs/img/disputa.gif)

*Duas clientes, em navegadores separados, clicam em 13:15 ao mesmo tempo. Uma fica com o horário; a outra é avisada e já recebe a lista atualizada.*

![Agenda do dia, com uma coluna e uma cor por profissional](docs/img/agenda.png)

![Agenda da semana de um profissional](docs/img/semana.png)

![Painel do dono: faturado, recuperado pela lista de espera e perdido em faltas no mês](docs/img/painel.png)

![Expediente da semana na ficha do profissional](docs/img/expediente.png)

![Histórico: quem alterou o quê, do mais novo para o mais antigo](docs/img/historico.png)

> Projeto de portfólio, com dados fictícios.

## Destaques

- **Nunca marca em dobro.** Quem garante é o PostgreSQL, com uma restrição de exclusão, e não só um `if` na aplicação. Um teste solta 8 requisições juntas para o mesmo horário, 10 vezes: sempre uma recebe 201 e sete recebem 409.
- **O horário que vaga volta para a agenda.** Alguém cancelou, ou uma folga foi removida? Quem estava na lista de espera daquele dia recebe um e-mail com o link, e o primeiro a marcar fica com o horário.
- **O dono vê o resultado em dinheiro.** O painel mostra, mês a mês, o que entrou, o que se perdeu em faltas e o que a lista de espera recuperou.
- **Nenhum aviso se perde.** O e-mail entra na fila na mesma transação do agendamento. Com o servidor de e-mail fora do ar, a marcação funciona e o aviso sai depois.
- **O teste prova o que diz.** Retirando a restrição do banco, o teste da disputa falha nas 10 repetições.
- **Isolamento entre empresas.** Todas dividem o mesmo banco. Um teste pega da própria aplicação todas as rotas com id e tenta cada uma com o token de outra empresa: a resposta é 404, como se não existisse, e nada muda no banco. Uma rota nova que fique fora da lista quebra o teste.
- **Acesso cortado na hora.** Quem é desligado da equipe cai na requisição seguinte, mesmo com o sistema aberto. Trocar a senha desconecta os outros aparelhos.
- **Dá para saber quem mexeu.** O histórico conta quem marcou, remarcou, mudou preço ou tirou acesso, e nem o banco aceita editar ou apagar uma linha.
- **Do zero à primeira marcação pela tela.** Criar a empresa, cadastrar serviços e equipe, definir o expediente e marcar, sem chamar a API na mão.
- **Quatro papéis.** Admin, profissional, recepção e cliente, com cada permissão conferida por teste.

## Andamento

- [x] Empresas, usuários e login com JWT
- [x] Serviços, profissionais, horários de trabalho e bloqueios
- [x] Clientes, com autocadastro
- [x] Agendamento sem conflito e CI
- [x] Interface em React: entrada, agenda do dia, marcar, remarcar e cancelar
- [x] Telas de cadastro: empresa, serviços, equipe, expediente, folgas e clientes
- [x] Segurança: acesso cortado na hora, troca de senha, limite de tentativas, histórico de alterações e isolamento em todas as rotas
- [x] E-mails, lembretes e lista de espera, para preencher o horário que vagou
- [x] Agenda da semana, atualização automática e link de cadastro para mandar aos clientes
- [x] Painel do dono: faturado, faltas, cancelamentos e horários recuperados
- [x] Demonstração online

## Stack

Java 25, Spring Boot 4.1, Maven, PostgreSQL 17 com Flyway, Spring Security com JWT, Docker Compose e Testcontainers. Na interface, React 19 com TypeScript, Vite, React Router e Vitest. E-mail com Spring Mail, e Mailpit no desenvolvimento.

## Pré-requisitos

- JDK 25
- Maven 3.9 ou superior (o IntelliJ já traz um)
- Docker com Docker Compose
- Node.js 22.22 ou superior, para a interface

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

Em outro terminal, suba a interface e abra <http://localhost:5173>:

```bash
cd web
npm install
npm run demo   # opcional: cria um salão fictício com equipe, clientes e agenda cheia
npm run dev
```

O `npm run demo` usa só a API e mostra no fim os logins de cada papel.

Os e-mails caem no Mailpit, uma caixa de entrada falsa: <http://localhost:8026>. Para enviar de verdade, preencha as variáveis `SMTP_*` do `.env`.

As portas padrão (5433, 8081, 8026 e 1026) são diferentes das do FinTrack de propósito, para os dois projetos rodarem juntos.

## Demonstração pública

Com `DEMONSTRACAO=true` na API e `VITE_DEMONSTRACAO=true` nas telas, a entrada ganha o botão **Experimentar sem cadastro**. Cada visitante recebe um salão fictício só dele, com datas em volta de hoje, e alterna entre dono, recepção, profissional e cliente. Assim ninguém estraga a demonstração do outro. Desligada, que é o padrão, a rota `POST /demonstracao` responde 404.

O passo a passo para publicar está em [docs/publicar.md](docs/publicar.md).

## Testes

```bash
mvn verify
```

Os testes de integração (`*IT`) sobem a aplicação contra um PostgreSQL e um Mailpit de verdade, em containers, então o Docker precisa estar ligado. O GitHub Actions roda o mesmo comando a cada push.

Os de concorrência ficam em `ConcorrenciaDeAgendamentoIT`. Os da interface rodam com `npm test`, dentro de `web/`.

## API

Fase 1:

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /empresas` | Qualquer pessoa | Cria a empresa e o primeiro admin dela |
| `POST /auth/login` | Qualquer pessoa | Troca código da empresa, e-mail e senha por um token |
| `POST /auth/esqueci-a-senha` | Qualquer pessoa | Envia por e-mail o link para criar uma senha nova. Responde 202 exista a conta ou não |
| `POST /auth/nova-senha` | Quem tem o link | Cria a senha nova (`codigo` e `novaSenha`) |
| `GET /me` | Qualquer usuário logado | Mostra quem é você e a sua empresa |
| `PUT /me/senha` | Qualquer usuário logado | Troca a própria senha (`senhaAtual` e `novaSenha`) e devolve um token novo |
| `POST /usuarios` | Admin | Cadastra um profissional ou alguém da recepção na própria empresa |
| `GET /usuarios` | Admin | Lista os usuários da própria empresa (`?papel=RECEPCAO` opcional, `?pagina=0&tamanho=20`, máximo 100) |
| `POST /usuarios/{id}/desativar`, `/ativar` | Admin | Tira ou devolve o acesso de um profissional ou da recepção |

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
| `GET /profissionais/{id}/bloqueios` | Admin, recepção ou o próprio profissional | Lista folgas e ausências (`?de=` e `&ate=`, juntos, filtram o período) |
| `POST`, `DELETE /profissionais/{id}/bloqueios[/{bloqueioId}]` | Admin ou o próprio profissional | Cria e remove bloqueios |

Fase 3A (clientes). A empresa sai sempre do token, menos no autocadastro, que ainda não tem token e informa o código da empresa no corpo.

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `POST /auth/cadastro` | Qualquer pessoa | O cliente cria a própria conta (código da empresa, nome, telefone, e-mail e senha) e já fica com ficha |
| `POST /clientes` | Admin ou recepção | Cadastra um cliente sem login (nome e telefone obrigatórios, e-mail opcional) |
| `GET /clientes` | Admin ou recepção | Lista (`?busca=` por nome, `?ativo=true`, paginado) |
| `GET /clientes/nomes?busca=mar` | Admin, recepção ou profissional | Até 10 clientes ativos, só id e nome, para escolher quem será atendido |
| `GET /clientes/{id}` | Admin ou recepção | Busca uma ficha |
| `PUT /clientes/{id}` | Admin ou recepção | Altera a ficha; `"ativo": false` desativa (não existe apagar) |
| `GET /clientes/me`, `PUT /clientes/me` | O próprio cliente | Vê e altera nome e telefone da própria ficha |

Agendamentos (fase 3B). Os quatro papéis usam as mesmas rotas, e cada um alcança só o que lhe cabe.

| Método e rota | Quem acessa | O que faz |
| --- | --- | --- |
| `GET /profissionais/{id}/horarios-livres?servicoId=1&dia=2027-01-04` | Qualquer usuário logado | Lista os inícios livres do dia, no fuso da empresa |
| `POST /agendamentos` | Todos | Marca. A equipe informa o `clienteId`; o cliente marca só para si, e o profissional, só na própria agenda |
| `GET /agendamentos?de=2027-01-04&ate=2027-01-10` | Todos | Lista o período (`&profissionalId=` opcional, paginado). Profissional e cliente recebem só os seus |
| `GET /agendamentos/{id}` | Todos | Busca um agendamento |
| `POST /agendamentos/{id}/cancelar` | Todos | Cancela e libera o horário |
| `POST /agendamentos/{id}/remarcar` | Todos | Muda o início (`{"inicio": "..."}`) |
| `POST /agendamentos/{id}/concluir`, `/faltou` | Admin, recepção ou o próprio profissional | Encerra o atendimento, depois do horário de início |
| `POST /espera` | Cliente | Entra na lista de espera (`profissionalId`, `servicoId` e `dia`) |
| `GET /espera` | Cliente | Lista as próprias esperas, de hoje em diante |
| `DELETE /espera/{id}` | Cliente | Sai da lista |
| `GET /agenda?de=2026-12-28&ate=2027-01-03` | Admin, recepção ou o próprio profissional | Expediente e bloqueios da equipe no período, até 31 dias. O profissional só recebe os seus |
| `GET /painel?de=2026-12-01&ate=2026-12-31` | Admin | Números do período, no total e por profissional |
| `GET /auditoria?busca=bia` | Admin | Histórico de quem fez o quê, do mais novo para o mais antigo (`busca` opcional, paginado) |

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

# 8. a cliente vê os horários livres de uma segunda-feira e marca às 9h (use uma segunda que ainda não passou)
curl -s "localhost:8081/profissionais/1/horarios-livres?servicoId=1&dia=2027-01-04" -H "Authorization: Bearer $TOKEN_CLIENTE"
curl -s -X POST localhost:8081/agendamentos -H "Authorization: Bearer $TOKEN_CLIENTE" -H 'Content-Type: application/json' \
  -d '{"profissionalId": 1, "servicoId": 1, "inicio": "2027-01-04T09:00:00-03:00"}'

# 9. a recepção tenta o mesmo horário para outra pessoa e recebe 409 HORARIO_OCUPADO
curl -s -X POST localhost:8081/agendamentos -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"profissionalId": 1, "servicoId": 1, "clienteId": 2, "inicio": "2027-01-04T09:00:00-03:00"}'
```

### Regras dos cadastros

- **Serviço:** o nome é único dentro da empresa, sem diferenciar maiúsculas de minúsculas ("Corte" e "corte" são o mesmo). Duração de 5 a 720 minutos, preço de 0 para cima com até 2 casas. Não se apaga, só se desativa, porque os agendamentos apontam para ele.
- **Profissional:** tem registro próprio e login opcional. Quando há `usuarioId`, o usuário precisa ser da mesma empresa, ter papel `PROFISSIONAL` e não estar ligado a outro profissional. Na atualização, mandar `usuarioId` em branco desfaz o vínculo e `ativo` em branco mantém o que já está.
- **Serviços do profissional:** `PUT .../servicos` define o conjunto inteiro (lista vazia tira todos). Só a diferença é gravada.
- **Horário de trabalho:** dia da semana de 1 (segunda) a 7 (domingo), horas `HH:mm` na hora local da empresa, início antes do fim. Dois horários do mesmo profissional no mesmo dia não podem se sobrepor, mas podem encostar (09:00 às 12:00 e 12:00 às 14:00). Quem barra é o banco, além da checagem na aplicação. O fim máximo é 23:59, porque `24:00` não existe em `HH:mm`.
- **Bloqueio:** `inicio` e `fim` precisam do deslocamento de fuso (`-03:00` ou `Z`), são guardados como instantes em UTC e o início vem antes do fim. Bloqueios podem se cruzar. Não podem cobrir um horário já agendado: 409 até o agendamento ser cancelado ou remarcado.
- **Só a própria agenda:** o profissional cria e apaga horários e bloqueios apenas do registro ligado ao seu login. Em agenda de colega, 403. Em agenda de profissional sem login, só o admin.

### Regras dos clientes

- **Ficha:** nome e telefone são obrigatórios, o e-mail é opcional (em branco vale como sem e-mail). O telefone é guardado só com os dígitos: "(11) 98765-4321" vira `11987654321`. Aceita DDD mais 8 ou 9 dígitos (10 ou 11 no total), e o DDD não começa com zero.
- **E-mail:** quando existe, é único entre os clientes da empresa, sem diferenciar maiúsculas de minúsculas. Quem não tem e-mail não entra na regra.
- **Duas formas de existir:** a recepção cadastra o cliente sem login, ou o próprio cliente se cadastra em `POST /auth/cadastro`, que cria o login (papel `CLIENTE`) e a ficha na mesma transação, ou saem os dois ou nenhum.
- **Autocadastro não assume ficha existente.** Ainda não há confirmação de e-mail, e ligar pela simples digitação de um e-mail deixaria qualquer pessoa tomar a ficha de outra. Então um e-mail que já está em uso, em login ou em ficha, recebe 409 `EMAIL_JA_CADASTRADO`. Consequência conhecida: quem a recepção já cadastrou com e-mail não consegue se autocadastrar com ele.
- **Quem tem login:** o e-mail da ficha é o do login e não muda pela ficha (400). O nome acompanha nos dois lugares. Desativar a ficha desativa o login (e reativar reativa), e o cliente é desconectado na hora.
- **Só desativa, não apaga:** os agendamentos apontam para o cliente.
- **Busca por nome** sem diferenciar maiúsculas, e `%` ou `_` na busca valem como caracteres comuns.
- **Rota pública:** o autocadastro é a única rota de escrita em que a empresa vem do corpo (o código) e não do token. Código que não existe responde 404 `EMPRESA_NAO_ENCONTRADA`. Cada endereço de rede cria no máximo 20 contas a cada 15 minutos.

### Regras dos agendamentos

- **Só dentro do expediente**, para todos os papéis. Para atender fora dele, o admin ou o profissional ajusta o expediente antes.
- **Grade de 15 minutos**, contada do início de cada expediente. O serviço precisa caber inteiro em um mesmo expediente.
- **O início conta e o fim não:** 10:00 às 10:30 e 10:30 às 11:00 convivem. Só o cancelado libera o horário.
- **Duração e preço são copiados na marcação.** Mudar o serviço depois não altera o que já foi combinado, nem ao remarcar.
- **Antecedência:** o cliente cancela ou remarca até 2 horas antes (`agendapro.agendamento.antecedencia-minima`). Ao remarcar, conta o horário antigo. A equipe não tem esse limite.
- **Bloqueio** não entra por cima de um horário já agendado.
- **O profissional vê só o nome do cliente** na agenda, sem telefone nem e-mail.
- **Mudar o expediente** ou desativar um cadastro não mexe no que já está marcado.

### Como o horário fica com uma pessoa só

1. **Aplicação:** confere o expediente, os bloqueios e os agendamentos, e recusa cedo com uma mensagem clara.
2. **Banco:** se duas requisições passam juntas pela conferência, a restrição `ex_agendamento_sem_sobreposicao` deixa só uma gravar. Às vezes as duas ficam esperando uma pela outra e o PostgreSQL encerra uma por deadlock. Nos dois casos, quem perde recebe 409 `HORARIO_OCUPADO`.
3. **Trava para os bloqueios:** a restrição só enxerga a tabela de agendamentos. Por isso, quem agenda pega uma trava compartilhada na linha do profissional e quem bloqueia pega a exclusiva: um espera o outro.

### Regras dos avisos e da lista de espera

- **Quando sai e-mail:** ao marcar, remarcar e cancelar, um lembrete 24 horas antes e quando abre uma vaga. Cliente sem e-mail não recebe nada.
- **Lembrete uma vez só** por horário. Quem marca com menos de 24 horas já recebeu a confirmação e não ganha lembrete.
- **A vaga não fica reservada.** Todos os que esperam por aquele dia e cabem no período são avisados e marcam pelo caminho normal, onde o banco decide quem chegou primeiro.
- **O que abre vaga:** cancelar, remarcar e apagar um bloqueio, mesmo de vários dias. Ampliar o expediente ainda não avisa ninguém.
- **Sai da lista** quem marca o que esperava. Se tinha sido avisado de uma vaga, o agendamento fica com `da_espera`: é o horário recuperado.

### O que cada número do painel conta

- **Faturado:** a soma dos atendimentos concluídos, com o preço combinado na marcação.
- **Perdido em faltas:** a soma dos que viraram falta. A porcentagem compara as faltas com concluídos mais faltas.
- **Recuperado:** horários marcados por quem recebeu o aviso de vaga, menos os que depois foram cancelados ou viraram falta. O concluído também está no faturado, então os dois não se somam.
- **Ainda por vir:** agendados que não terminaram.
- **Sem baixa:** já passaram e ninguém marcou como concluído ou falta. A tela avisa, porque eles ficam fora das outras contas.

O dia é sempre o da empresa, e o que vale é o início do atendimento.

### Como o e-mail sai

1. O texto entra na tabela `notificacao` na mesma transação do agendamento. Se um não vale, o outro também não.
2. A cada 5 segundos, uma tarefa pega um e-mail por vez com `FOR UPDATE SKIP LOCKED`: duas instâncias da aplicação não mandam o mesmo.
3. Se o envio falha, tenta de novo em 2, 4, 8 minutos e assim por diante, até 10 vezes.

Limite conhecido: se a aplicação cair entre enviar e gravar que enviou, aquele e-mail sai repetido. Repetir um aviso é melhor do que perdê-lo.

### Como o login funciona

- O usuário se identifica com **código da empresa + e-mail + senha**. O mesmo e-mail pode existir em duas empresas, porque a mesma pessoa pode ter conta em dois salões.
- Código e e-mail são guardados e comparados em minúsculas, sem espaços nas pontas.
- A senha é guardada só como hash BCrypt, e o BCrypt só lê 72 bytes, então senhas maiores são recusadas no cadastro.
- O token dura 1 hora e leva o id do usuário (`sub`), a empresa (`empresa`), o papel (`papel`) e a versão da sessão (`versao`). Os controllers pegam a empresa sempre do token, nunca do corpo nem da URL.
- Empresa inexistente, e-mail inexistente, senha errada e usuário inativo recebem a mesma resposta (401 `CREDENCIAIS_INVALIDAS`), e todos gastam o mesmo tempo de BCrypt. Quem tenta não descobre quais empresas e e-mails existem.
- As regras por papel e rota ficam no filtro de segurança (`SegurancaConfig`), num lugar só. O que depende do dado (o profissional só mexe na própria agenda) fica no service, em `AcessoAoProfissional`.

- **A sessão cai na hora.** A cada requisição, a API confere no banco se o usuário está ativo e se a versão do token é a atual. Tirar o acesso ou trocar a senha soma 1 à versão, e os tokens antigos param de valer. Reativar a pessoa não os traz de volta.
- **Trocar a senha** pede a senha atual, para um computador esquecido aberto não bastar para tomar a conta.
- **Esqueci a senha:** o link vale por 1 hora e funciona uma vez. O código é assinado e leva a versão da sessão: trocada a senha, a versão muda e o link morre, sem precisar de uma tabela de códigos. Ele não serve como token de login, vai depois do `#` para não cair em log de acesso e é apagado da fila depois do envio. Cada conta recebe no máximo 3 a cada 15 minutos.
- **Limite de tentativas:** 10 erros na mesma conta (empresa + e-mail) pedem uma espera de até 15 minutos, com 429 `MUITAS_TENTATIVAS` e o cabeçalho `Retry-After`. Vale igual para conta que não existe, senão o limite revelaria quais existem. Há também um teto por endereço de rede: 100 logins, 20 cadastros de cliente, 20 de empresa, 20 pedidos de link, 20 senhas novas pelo link e 30 salões de demonstração. A contagem fica no PostgreSQL e sobe antes de conferir a senha, então chutes simultâneos não escapam.

Limitações conhecidas: quem souber o código da empresa e o e-mail de alguém consegue travar o login dessa pessoa por até 15 minutos (quem já está logado continua, e criar uma senha nova pelo e-mail destrava). Atrás de um proxy, o endereço de rede só é o verdadeiro se o proxy mandar `X-Forwarded-For` a partir da rede interna.

### O que entra no histórico

- Cadastros e alterações de serviços, profissionais, clientes e logins da equipe; expediente e bloqueios; marcar, remarcar, cancelar, concluir e registrar falta; e troca de senha.
- A linha é gravada na mesma transação da mudança: ou ficam as duas, ou nenhuma. O que foi recusado não entra, e salvar sem mudar nada também não.
- Telefone, e-mail e motivo de folga não aparecem, só que mudaram. O histórico não se apaga, então não pode virar uma segunda cópia dos dados pessoais.
- Um gatilho no banco recusa `UPDATE` e `DELETE` na tabela.

Ficam de fora a criação da empresa, o autocadastro do cliente, a lista de espera e as tentativas de login.

### Erros

Todo erro vem como `application/problem+json`, com um `codigo` estável para o front-end tratar.

| Status | `codigo` | Quando |
| --- | --- | --- |
| 400 | `DADOS_INVALIDOS` | Campos faltando ou fora do formato (a lista vem em `erros`) |
| 400 | `CORPO_INVALIDO` | Corpo ausente, JSON quebrado ou valor de formato inválido |
| 400 | `LINK_DE_SENHA_INVALIDO` | O link de senha nova já foi usado, venceu ou não é válido |
| 400 | `PARAMETRO_INVALIDO` | Parâmetro obrigatório ausente, horário que já passou ou fora do expediente, serviço que o profissional não executa, cadastro desativado, paginação fora do limite, id ou filtro com tipo errado, fuso horário inexistente, papel que a rota não cria nem desativa, usuário ou serviço que não existe na empresa, início depois do fim, telefone fora do padrão, e-mail de cliente com login alterado pela ficha |
| 401 | `CREDENCIAIS_INVALIDAS` | Login recusado |
| 401 | `NAO_AUTENTICADO` | Token ausente, inválido ou expirado, ou sessão encerrada |
| 403 | `ACESSO_NEGADO` | Token válido, mas o papel não pode usar a rota |
| 404 | `USUARIO_NAO_ENCONTRADO` | O usuário do token não existe mais, ou não há usuário com esse id na sua empresa |
| 404 | `SERVICO_NAO_ENCONTRADO`, `PROFISSIONAL_NAO_ENCONTRADO`, `HORARIO_NAO_ENCONTRADO`, `BLOQUEIO_NAO_ENCONTRADO`, `CLIENTE_NAO_ENCONTRADO`, `AGENDAMENTO_NAO_ENCONTRADO`, `ESPERA_NAO_ENCONTRADA` | Não existe com esse id na sua empresa (inclui os que são de outra empresa) |
| 404 | `EMPRESA_NAO_ENCONTRADA` | No autocadastro, não existe empresa com o código informado |
| 409 | `CODIGO_DE_EMPRESA_EM_USO` | Já existe empresa com esse código |
| 409 | `EMAIL_JA_CADASTRADO` | Já existe usuário (ou, no autocadastro, cliente) com esse e-mail nesta empresa |
| 409 | `EMAIL_DE_CLIENTE_EM_USO` | Já existe outro cliente com esse e-mail nesta empresa |
| 409 | `NOME_DE_SERVICO_EM_USO` | Já existe serviço com esse nome nesta empresa |
| 409 | `USUARIO_JA_VINCULADO` | O usuário já está ligado a outro profissional |
| 409 | `HORARIO_SOBREPOSTO` | O horário se sobrepõe a outro do mesmo profissional no mesmo dia |
| 409 | `HORARIO_OCUPADO` | O horário já está agendado ou bloqueado, ou alguém marcou primeiro |
| 409 | `BLOQUEIO_SOBRE_AGENDAMENTO` | O bloqueio cobriria um horário já agendado |
| 409 | `ANTECEDENCIA_MINIMA` | O cliente tentou cancelar ou remarcar em cima da hora |
| 409 | `AGENDAMENTO_ENCERRADO` | O agendamento já foi cancelado, concluído ou marcado como falta |
| 409 | `AGENDAMENTO_NAO_INICIADO` | Tentativa de concluir ou marcar falta antes do início |
| 409 | `JA_NA_ESPERA` | O cliente já está na lista de espera daquele dia |
| 429 | `MUITAS_TENTATIVAS` | Muitos erros de senha na conta ou pedidos demais do mesmo endereço; `Retry-After` diz quantos segundos esperar |
| 500 | `ERRO_INTERNO` | Falha inesperada (o detalhe vai só para o log) |

## Papéis e permissões

A primeira tabela já está valendo e é conferida por testes (`SegurancaConfigTest` cobre cada papel em cada rota, e `PermissoesDaAgendaIT`, `ClientesIT` e `AgendamentosIT` rodam com token de verdade). Quem não pode recebe 403, e quem é de outra empresa recebe 404.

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
| Ver a agenda | De todos | Só a sua | De todos | Só os seus agendamentos |
| Criar agendamento | Sim | Na própria agenda | Para qualquer cliente | Só para si |
| Cancelar ou remarcar | Sim | Na própria agenda | Sim | Só os seus, até 2 horas antes |
| Concluir ou marcar falta | Sim | Na própria agenda | Sim | Não |
| Entrar na lista de espera | Não | Não | Não | Só para si |
| Ver o painel | Sim | Não | Não | Não |
| Ver o histórico | Sim | Não | Não | Não |
| Criar a própria conta | Rota pública (`POST /auth/cadastro`) | | | |

O profissional não vê fichas de clientes (telefone e e-mail são dado pessoal). Ele vê só o nome, na própria agenda e na busca para marcar um horário.

## Modelo de dados

`empresa` e `usuario` existem desde a V2; `servico`, `profissional`, `profissional_servico`, `horario_de_trabalho` e `bloqueio` vieram na V3, `cliente` na V4 `agendamento` na V5, `notificacao` e `espera` na V6, `auditoria` na V7 e `tentativa` na V8. Toda tabela, menos `empresa` e `tentativa`, carrega também `empresa_id` (omitido no desenho para não poluir).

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
    CLIENTE ||--o{ ESPERA : "espera vaga"
    PROFISSIONAL ||--o{ ESPERA : "é esperado em"
    SERVICO ||--o{ ESPERA : "é esperado em"
    AGENDAMENTO |o--o{ NOTIFICACAO : gera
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
        timestamptz fim "sem sobreposição por profissional"
        numeric preco "copiado do serviço na marcação"
        varchar status "AGENDADO, CONCLUIDO, CANCELADO ou FALTOU"
        boolean da_espera "marcado depois de um aviso de vaga"
    }
    ESPERA {
        bigint id PK
        bigint cliente_id FK
        bigint profissional_id FK
        bigint servico_id FK
        date dia "no fuso da empresa"
        timestamptz avisada_em
    }
    NOTIFICACAO {
        bigint id PK
        bigint agendamento_id FK "vazio no aviso de vaga"
        varchar tipo
        varchar destinatario
        int tentativas
        timestamptz enviada_em "vazio enquanto está na fila"
    }
```

## Decisões

| Tema | Decisão | Por quê |
| --- | --- | --- |
| Multiempresa | Um banco e um schema para todas, separadas por `empresa_id` | Simples de operar e de testar. O risco é esquecer um filtro, e por isso existe a suíte de isolamento |
| Quem é a empresa da requisição | Vem do token JWT, nunca do corpo nem da URL | O que o cliente envia, ele pode forjar |
| Filtro por empresa | Explícito: todo método de repositório recebe o `empresaId` | Fácil de ler e de testar. A alternativa automática do Hibernate esconde o filtro; fica para avaliar na fase 4, conferindo antes se ela cobre SQL nativo |
| Login | Código da empresa + e-mail + senha | O e-mail só é único dentro da empresa |
| Falha de login | Sempre a mesma resposta e o mesmo custo de BCrypt | Não revela quais empresas e e-mails existem |
| Conflito de horário | Garantido no banco por restrição de exclusão (`btree_gist`), além da checagem na aplicação | Só validar na aplicação falha quando duas requisições chegam juntas |
| Bloqueio contra agendamento | Trava na linha do profissional: compartilhada para agendar, exclusiva para bloquear | A restrição de exclusão não compara duas tabelas |
| Intervalos | O início conta e o fim não | 10h00 às 10h30 e 10h30 às 11h00 convivem |
| Horários | `TIMESTAMPTZ`, com fuso por empresa | "9h" depende de onde a empresa fica |
| Duração | Definida por serviço | Deixa o cálculo de horários livres interessante |
| Profissional | Registro próprio, com login opcional | Tem profissional que não usa o sistema, e a agenda dele precisa existir do mesmo jeito |
| Dado de outra empresa | 404, nunca 403 | 403 confirmaria que o id existe. A resposta é igual à de um id que não existe |
| Duas camadas de permissão | Papel e rota no `SegurancaConfig`; "só a própria agenda" no service | A primeira regra não precisa do banco, a segunda depende do dado |
| Ligações entre tabelas | Chaves estrangeiras compostas `(id, empresa_id)` | O banco recusa ligar um horário de uma empresa a um profissional de outra, mesmo que a aplicação erre |
| Apagar | Serviço e profissional se desativam; horário e bloqueio se apagam | Os agendamentos apontam para serviço e profissional |
| Horário de trabalho | `TIME` na hora local da empresa; bloqueio em `TIMESTAMPTZ` | O expediente se repete toda semana na hora do relógio, a folga é um momento específico |
| Cliente | Pode ter login próprio (autocadastro) ou ser cadastrado só pela recepção | Mais realista, e custa pouco |
| Autocadastro | Rota pública que cria login `CLIENTE` e ficha numa transação e nunca assume uma ficha existente | Sem confirmação por e-mail, ligar pelo e-mail deixaria alguém tomar a ficha (e o histórico) de outra pessoa. |
| Ficha de cliente | Só admin e recepção; o cliente só a própria, em `/clientes/me` | Telefone e e-mail são dado pessoal, e o profissional só precisa do nome na agenda |
| Login segue a ficha | Desativar a ficha desativa o login; o e-mail do login não muda pela ficha | Um cliente desativado não pode continuar entrando, e e-mail e login divergentes o deixariam sem acesso |
| Telefone | Só dígitos, 10 ou 11, DDD sem zero à frente | Um formato só no banco, e a tela formata como quiser |
| Cancelamento pelo cliente | Mínimo de 2 horas de antecedência; admin e recepção cancelam a qualquer hora | Dá tempo de oferecer o horário a outra pessoa |
| E-mail | Fila no próprio PostgreSQL, gravada com o agendamento | Enviar dentro da requisição prenderia a marcação ao servidor de e-mail. Uma fila separada seria mais um serviço para operar |
| Lista de espera | Avisa todos e não reserva a vaga | Reservar por alguns minutos deixaria o horário parado se a pessoa não visse o e-mail |
| Painel | Uma consulta SQL com `count(*) FILTER`, por `JdbcClient` | O banco soma; a aplicação não carrega os agendamentos do mês para a memória |
| Sessão | Token JWT com uma versão conferida no banco a cada requisição | Custa uma busca pela chave primária. Em troca, quem perde o acesso cai na hora, e não quando o token vence |
| Limite de tentativas | Contagem no PostgreSQL, numa instrução só | Em memória, cada instância teria a sua contagem, e reiniciar zeraria tudo |
| Histórico | Frase pronta, gravada pelo service na mesma transação | O dono lê sem traduzir. Um gatilho genérico por tabela guardaria colunas, não o que a pessoa fez |
| Fora do escopo | Redis, WebSocket e microsserviços | Nenhum problema do projeto pede isso |

### Decisões da interface

| Tema | Decisão | Por quê |
| --- | --- | --- |
| Esconder por papel | A tela leva cada papel ao seu lugar, mas quem protege é a API | Qualquer pessoa pode chamar a API sem passar pela tela |
| Onde fica o token | `sessionStorage` | Sobrevive ao recarregar e some ao fechar a aba. Um script malicioso na página conseguiria ler, e por isso o token vale no máximo 1 hora |
| Agenda aberta o dia todo | Busca de novo a cada minuto, só com a aba visível | Os clientes marcam sozinhos, e a recepção não pode trabalhar com a tela velha. WebSocket seria uma peça a mais para o mesmo resultado |
| Falha ao atualizar | Mostra o erro e mantém o que já estava na tela | Uma queda de um minuto não pode apagar a agenda da frente de quem atende |
| Dia e visão no endereço | `/agenda?dia=...&visao=semana` | Recarregar a página não perde o lugar |
| Um arquivo de JavaScript só | Sem dividir por tela | Medido: dividir pouparia 10 kB de 97 kB, em troca de até cinco downloads a mais por tela |
| Fuso | Dia e hora sempre os da empresa, nunca os do computador | Quem viaja não pode ver a agenda deslocada |
| CORS | Não é liberado: no desenvolvimento, o Vite repassa `/api` para a API | Menos uma porta aberta |
| Profissional desativado | Continua na agenda nos dias em que tem alguém marcado | Se a coluna sumisse, a equipe esqueceria um cliente que vem |
| Expediente em vários dias | A tela manda um pedido por dia e diz quais entraram e quais já tinham horário | A regra de sobreposição é por dia, e um dia ocupado não deve impedir os outros |
| Perder a disputa | A tela decide pelo `codigo` do erro, avisa e atualiza a lista | Quem perdeu continua de onde estava |

## Estrutura

```text
.
├── docker-compose.yml     PostgreSQL e Mailpit
├── .env.example           modelo das variáveis (o .env não vai pro Git)
├── Dockerfile             imagem da API
├── render.yaml            publicação no Render
├── web/                   interface em React (telas em src/paginas, dados de demonstração em scripts/)
└── src/
    ├── main/java/         código da API (com.matheus.agendapro): auth, empresa, usuario, servico, profissional, agenda, cliente, agendamento, notificacao, painel, auditoria, demonstracao, config, shared
    ├── main/resources/    application.yml e migrações Flyway (db/migration)
    └── test/              testes (integração em integracao/)
```
