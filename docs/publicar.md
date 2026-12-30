# Publicar a demonstração

As telas e a API ficam no Render e o banco no Neon, os dois no plano gratuito. O Render lê tudo do `render.yaml`.

O banco gratuito do próprio Render não serve: ele expira em 30 dias.

## 1. Banco no Neon

1. Crie a conta em <https://neon.com> e um projeto com **PostgreSQL 17**, na região **AWS US East 1 (N. Virginia)**, a mesma da API.
2. Em **Connect**, desligue **Connection pooling** e anote o host, o banco, o usuário e a senha.

## 2. API e telas no Render

1. Crie a conta em <https://render.com> entrando com o GitHub.
2. Se for publicar uma cópia, troque antes os nomes no `render.yaml`: eles são únicos no Render inteiro.
3. Em **New > Blueprint**, escolha o repositório `agendapro`.
4. O Render pede três valores. Eles ficam só lá, nunca no Git:

| Variável | Valor |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/BANCO?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | o usuário do Neon |
| `SPRING_DATASOURCE_PASSWORD` | a senha do Neon |

O `JWT_SECRET` é gerado pelo Render.

## 3. Conferir

1. **Antes de abrir as telas**, veja no painel o endereço da API. Ele precisa ser exatamente `https://agendapro-matheuskeizo-api.onrender.com`. Se for outro, troque o destino de `/api/*` no `render.yaml`: com o endereço errado, os logins iriam para o servidor de outra pessoa.
2. Abra o endereço das telas e clique em **Experimentar sem cadastro**.

## O que esperar

- **A API dorme** depois de 15 minutos sem visitas. Com 0,1 de CPU em container local, ela levou 59 segundos para subir (eram 112 antes do cache de inicialização do `Dockerfile`).
- **Nenhum e-mail sai** da demonstração. Ela é aberta, e qualquer pessoa poderia escrever o endereço de outra.
- **Os salões criados não são apagados.** Cada visita ocupa cerca de 290 KB, então 1 GB guarda umas 3 mil. Se encher, recrie o banco no Neon e reinicie a API.
