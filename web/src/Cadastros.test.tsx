import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import type { Papel } from './api'
import { abrir, BIA, CORTE, enviados, logarComo, pagina, rotas } from './servidorFalso'

test('o admin cadastra um serviço e a lista se atualiza', async () => {
  const servicos = [CORTE]
  rotas['GET /servicos'] = () => pagina(servicos)
  rotas['POST /servicos'] = (novo: typeof CORTE) => {
    servicos.push({ ...novo, id: 6, ativo: true })
    return { status: 201, corpo: servicos[1] }
  }
  const pessoa = userEvent.setup()
  abrir('/servicos', 'ADMIN')

  await pessoa.click(await screen.findByRole('button', { name: 'Novo serviço' }))
  await pessoa.type(screen.getByLabelText('Nome'), 'Escova')
  await pessoa.type(screen.getByLabelText('Duração em minutos'), '45')
  await pessoa.type(screen.getByLabelText('Preço em reais'), '60.50')
  await pessoa.click(screen.getByRole('button', { name: 'Salvar serviço' }))

  expect(await screen.findByRole('button', { name: /Escova.*45 min.*60,50/ })).toBeTruthy()
  expect(enviados('POST', '/servicos')).toEqual([{ nome: 'Escova', duracaoMinutos: 45, preco: 60.5 }])
})

test('nome de serviço repetido deixa a janela aberta com o aviso', async () => {
  rotas['PUT /servicos/5'] = () => ({ status: 409, corpo: { codigo: 'NOME_DE_SERVICO_EM_USO', detail: 'Já existe um serviço com esse nome nesta empresa.' } })
  const pessoa = userEvent.setup()
  abrir('/servicos', 'ADMIN')

  await pessoa.click(await screen.findByRole('button', { name: /Corte/ }))
  await pessoa.click(screen.getByLabelText('Aceitar novas marcações'))
  await pessoa.click(screen.getByRole('button', { name: 'Salvar serviço' }))

  expect((await screen.findByRole('alert')).textContent).toContain('Já existe um serviço')
  expect(enviados('PUT', '/servicos/5')).toEqual([{ nome: 'Corte', duracaoMinutos: 30, preco: 40, ativo: false }])
})

test('o expediente entra em vários dias de uma vez e diz qual dia não coube', async () => {
  rotas['POST /profissionais/10/horarios'] = ({ diaDaSemana }: { diaDaSemana: number }) => diaDaSemana === 3
    ? { status: 409, corpo: { codigo: 'HORARIO_SOBREPOSTO', detail: 'sobreposto' } }
    : { status: 201, corpo: {} }
  const pessoa = userEvent.setup()
  abrir('/equipe/10', 'ADMIN')

  const secao = await screen.findByRole('region', { name: 'Expediente' })
  for (const dia of ['Quinta', 'Sexta']) await pessoa.click(within(secao).getByRole('checkbox', { name: dia }))
  await pessoa.click(within(secao).getByRole('button', { name: 'Adicionar horário' }))

  expect((await within(secao).findByRole('alert')).textContent).toContain('quarta')
  expect(within(secao).getByRole('status').textContent).toContain('segunda, terça')
  expect(enviados('POST', '/profissionais/10/horarios')).toHaveLength(3)
  expect(enviados('POST', '/profissionais/10/horarios')[0]).toEqual({ diaDaSemana: 1, horaInicio: '09:00', horaFim: '18:00' })
})

test('a folga de dias inteiros vai de meia-noite a meia-noite na hora da empresa', async () => {
  rotas['POST /profissionais/10/bloqueios'] = () => ({ status: 201, corpo: {} })
  const pessoa = userEvent.setup()
  abrir('/equipe/10', 'ADMIN')

  const secao = await screen.findByRole('region', { name: 'Folgas e ausências' })
  await pessoa.type(within(secao).getByLabelText('Primeiro dia'), '2099-01-05')
  await pessoa.type(within(secao).getByLabelText('Último dia'), '2099-01-09')
  await pessoa.type(within(secao).getByLabelText('Motivo (opcional)'), 'Férias')
  await pessoa.click(within(secao).getByRole('button', { name: 'Adicionar folga' }))

  await vi.waitFor(() => expect(enviados('POST', '/profissionais/10/bloqueios')).toEqual([
    { inicio: '2099-01-05T03:00:00.000Z', fim: '2099-01-10T03:00:00.000Z', motivo: 'Férias' },
  ]))
})

test('salvar o nome do profissional não desfaz a ligação com o login', async () => {
  rotas['PUT /profissionais/10'] = () => ({ corpo: BIA })
  const pessoa = userEvent.setup()
  abrir('/equipe/10', 'ADMIN')

  const nome = await screen.findByLabelText('Nome')
  await pessoa.clear(nome)
  await pessoa.type(nome, 'Bia L.')
  await pessoa.click(screen.getByRole('button', { name: 'Salvar dados' }))

  await vi.waitFor(() => expect(enviados('PUT', '/profissionais/10')).toEqual([{ nome: 'Bia L.', usuarioId: 22, ativo: true }]))
})

test('criar o login de um profissional já liga os dois', async () => {
  rotas['GET /profissionais'] = () => pagina([{ ...BIA, usuarioId: null }])
  rotas['POST /usuarios'] = () => ({ status: 201, corpo: { id: 40 } })
  rotas['PUT /profissionais/10'] = () => ({ corpo: BIA })
  const pessoa = userEvent.setup()
  abrir('/equipe/10', 'ADMIN')

  const secao = await screen.findByRole('region', { name: 'Login' })
  await pessoa.type(await within(secao).findByLabelText('E-mail'), 'bia@email.com')
  await pessoa.type(within(secao).getByLabelText('Senha inicial'), 'senha-forte')
  await pessoa.click(within(secao).getByRole('button', { name: 'Criar login' }))

  await vi.waitFor(() => expect(enviados('PUT', '/profissionais/10')).toEqual([{ nome: 'Bia Lima', usuarioId: 40 }]))
  expect(enviados('POST', '/usuarios')).toEqual([{ nome: 'Bia Lima', email: 'bia@email.com', senha: 'senha-forte', papel: 'PROFISSIONAL' }])
})

test('o admin tira o acesso de quem saiu da recepção', async () => {
  let ativo = true
  rotas['GET /usuarios'] = () => pagina([{ id: 30, nome: 'Dani Rocha', email: 'dani@email.com', papel: 'RECEPCAO', ativo }])
  rotas['POST /usuarios/30/desativar'] = () => {
    ativo = false
    return { corpo: {} }
  }
  const pessoa = userEvent.setup()
  abrir('/equipe', 'ADMIN')

  await pessoa.click(await screen.findByRole('button', { name: 'Tirar acesso de Dani Rocha' }))

  expect(await screen.findByRole('button', { name: 'Devolver acesso de Dani Rocha' })).toBeTruthy()
})

test('a recepção altera a ficha, mas não o e-mail de quem tem login', async () => {
  const joana = { id: 7, nome: 'Joana Dias', telefone: '11987654321', email: 'joana@email.com', usuarioId: 50, ativo: true }
  rotas['GET /clientes'] = () => pagina([joana])
  rotas['PUT /clientes/7'] = () => ({ corpo: joana })
  const pessoa = userEvent.setup()
  abrir('/clientes', 'RECEPCAO')

  await pessoa.click(await screen.findByRole('button', { name: /Joana Dias.*\(11\) 98765-4321/ }))
  expect((screen.getByLabelText('E-mail (opcional)') as HTMLInputElement).readOnly).toBe(true)
  await pessoa.click(screen.getByRole('button', { name: 'Salvar cliente' }))

  await vi.waitFor(() => expect(enviados('PUT', '/clientes/7')).toEqual([
    { nome: 'Joana Dias', telefone: '11987654321', email: 'joana@email.com', ativo: true },
  ]))
})

test('quem liga pela primeira vez é cadastrado sem sair da marcação', async () => {
  rotas['GET /clientes/nomes'] = () => ({ corpo: [] })
  rotas['POST /clientes'] = () => ({ status: 201, corpo: { id: 8, nome: 'Nina Prado' } })
  const pessoa = userEvent.setup()
  abrir('/agenda', 'RECEPCAO')

  await pessoa.click(await screen.findByRole('button', { name: 'Marcar horário' }))
  await pessoa.type(await screen.findByLabelText('Cliente'), 'Nina Prado')
  await pessoa.click(await screen.findByRole('button', { name: 'Cadastrar cliente novo' }))
  await pessoa.type(screen.getByLabelText('Telefone com DDD'), '11987654321')
  await pessoa.click(screen.getByRole('button', { name: 'Salvar cliente' }))

  expect(await screen.findByRole('button', { name: 'Trocar cliente' })).toBeTruthy()
  expect(enviados('POST', '/clientes')).toEqual([{ nome: 'Nina Prado', telefone: '11987654321', email: '' }])
})

test('criar a empresa sugere o código, entra e mostra os primeiros passos', async () => {
  rotas['POST /empresas'] = () => ({ status: 201, corpo: {} })
  rotas['POST /auth/login'] = () => ({ corpo: { token: 'token' } })
  rotas['GET /profissionais'] = () => pagina([])
  logarComo('ADMIN')
  const pessoa = userEvent.setup()
  abrir('/criar-empresa')

  await pessoa.type(await screen.findByLabelText('Nome da empresa'), 'Salão da Zoé & Cia')
  expect((screen.getByLabelText('Código da empresa') as HTMLInputElement).value).toBe('salao-da-zoe-cia')
  await pessoa.type(screen.getByLabelText('Seu nome'), 'Zoé')
  await pessoa.type(screen.getByLabelText('E-mail'), 'zoe@email.com')
  await pessoa.type(screen.getByLabelText('Senha'), 'senha-forte')
  await pessoa.click(screen.getByRole('button', { name: 'Criar empresa' }))

  expect(await screen.findByRole('link', { name: 'Cadastre os serviços' })).toBeTruthy()
  expect(enviados('POST', '/empresas')).toEqual([{
    nomeEmpresa: 'Salão da Zoé & Cia', codigo: 'salao-da-zoe-cia', fusoHorario: 'America/Sao_Paulo',
    nomeAdmin: 'Zoé', email: 'zoe@email.com', senha: 'senha-forte',
  }])
})

test('quem foi desativado continua na agenda nos dias em que tem horário marcado', async () => {
  rotas['GET /profissionais'] = () => pagina([BIA, { ...BIA, id: 11, nome: 'Caio Reis', ativo: false }, { ...BIA, id: 12, nome: 'Eva Martins', ativo: false }])
  rotas['GET /profissionais/11/horarios'] = () => pagina([])
  rotas['GET /profissionais/11/bloqueios'] = () => pagina([])
  rotas['GET /agendamentos'] = () => pagina([{
    id: 1, profissionalId: 11, profissionalNome: 'Caio Reis', clienteNome: 'Rita', servicoId: 5, servicoNome: 'Corte',
    inicio: '2099-01-05T12:00:00Z', fim: '2099-01-05T12:30:00Z', preco: 40, status: 'AGENDADO',
  }])
  abrir('/agenda', 'RECEPCAO')

  expect(await screen.findByRole('heading', { name: 'Caio Reis (desativado)' })).toBeTruthy()
  expect(screen.queryByRole('heading', { name: /Eva Martins/ })).toBeNull()
})

test('o profissional cuida do próprio expediente', async () => {
  abrir('/meu-expediente', 'PROFISSIONAL')
  expect(await screen.findByRole('region', { name: 'Expediente' })).toBeTruthy()
  expect(screen.getByRole('region', { name: 'Folgas e ausências' })).toBeTruthy()
  expect(screen.queryByRole('region', { name: 'Login' })).toBeNull()
})

test.each<[Papel, string]>([
  ['RECEPCAO', '/servicos'], ['RECEPCAO', '/equipe'], ['RECEPCAO', '/equipe/10'],
  ['PROFISSIONAL', '/servicos'], ['PROFISSIONAL', '/equipe'], ['PROFISSIONAL', '/clientes'],
])('%s que tenta abrir %s volta para a agenda', async (papel, caminho) => {
  abrir(caminho, papel)
  expect(await screen.findByRole('button', { name: 'Marcar horário' })).toBeTruthy()
})
