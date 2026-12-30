import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { App } from './App'
import { guardaDoToken, type Papel } from './api'
import { ProvedorDeSessao } from './sessao'

const SERVICO = { id: 5, nome: 'Corte', duracaoMinutos: 30, preco: 40 }
const BIA = { id: 10, nome: 'Bia Lima', usuarioId: 22, servicoIds: [5] }

type Resposta = { status?: number; corpo: unknown }
let rotas: Record<string, () => Resposta>

const pagina = (conteudo: unknown[]) => ({ corpo: { conteudo, totalPaginas: 1 } })

/** Um servidor falso: responde pela rota, sem a query. */
beforeEach(() => {
  sessionStorage.clear()
  // o jsdom não abre <dialog>
  HTMLDialogElement.prototype.showModal = function () { this.open = true }
  HTMLDialogElement.prototype.close = function () { this.open = false }
  rotas = {
    'GET /servicos': () => pagina([SERVICO]),
    'GET /profissionais': () => pagina([BIA]),
    'GET /profissionais/10/horarios': () => pagina([]),
    'GET /profissionais/10/bloqueios': () => pagina([]),
    'GET /agendamentos': () => pagina([]),
    'GET /espera': () => ({ corpo: [] }),
  }
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url, opcoes) => {
    const chave = `${opcoes?.method ?? 'GET'} ${String(url).replace('/api', '').split('?')[0]}`
    const { status = 200, corpo } = rotas[chave]?.() ?? { status: 404, corpo: { detail: `sem rota: ${chave}` } }
    return new Response(status === 204 ? null : JSON.stringify(corpo), { status })
  })
})
afterEach(cleanup)

function abrir(caminho: string, papel?: Papel) {
  if (papel) {
    guardaDoToken.gravar('token')
    rotas['GET /me'] = () => ({
      corpo: {
        id: 22, nome: 'Pessoa Teste', email: 'p@email.com', papel,
        empresa: { id: 3, codigo: 'studio-aurora', nome: 'Studio Aurora', fusoHorario: 'America/Sao_Paulo' },
      },
    })
  }
  render(<MemoryRouter initialEntries={[caminho]}><ProvedorDeSessao><App /></ProvedorDeSessao></MemoryRouter>)
}

test('sem login, qualquer tela leva para a entrada', async () => {
  abrir('/agenda')
  expect(await screen.findByRole('heading', { name: 'Entrar na agenda' })).toBeTruthy()
})

test('o cliente que tenta abrir a agenda da equipe cai nos próprios horários', async () => {
  abrir('/agenda', 'CLIENTE')
  expect(await screen.findByRole('heading', { name: 'Meus horários' })).toBeTruthy()
})

test.each<Papel>(['ADMIN', 'RECEPCAO', 'PROFISSIONAL'])('%s não entra na tela do cliente', async (papel) => {
  abrir('/meus-horarios', papel)
  expect(await screen.findByRole('heading', { name: 'Bia Lima' })).toBeTruthy()
  expect(screen.queryByRole('heading', { name: 'Meus horários' })).toBeNull()
})

test('token que expira durante o uso volta para a entrada e é apagado', async () => {
  rotas['GET /profissionais'] = () => ({ status: 401, corpo: { codigo: 'NAO_AUTENTICADO', detail: 'expirado' } })
  abrir('/agenda', 'ADMIN')
  expect(await screen.findByRole('heading', { name: 'Entrar na agenda' })).toBeTruthy()
  expect(guardaDoToken.ler()).toBeNull()
})

test('quem perde a disputa pelo horário é avisado e recebe a lista atualizada', async () => {
  let inicios = ['2099-01-05T12:00:00Z', '2099-01-05T12:15:00Z']
  rotas['GET /profissionais/10/horarios-livres'] = () => ({ corpo: { inicios } })
  rotas['POST /agendamentos'] = () => {
    inicios = ['2099-01-05T12:15:00Z']
    return { status: 409, corpo: { codigo: 'HORARIO_OCUPADO', detail: 'ocupado' } }
  }
  const pessoa = userEvent.setup()
  abrir('/marcar', 'CLIENTE')

  await pessoa.click(await screen.findByRole('radio', { name: /Corte/ }))
  await pessoa.click(await screen.findByRole('button', { name: '09:00' }))
  await pessoa.click(screen.getByRole('button', { name: 'Marcar horário' }))

  expect((await screen.findByRole('alert')).textContent).toContain('Alguém marcou esse horário primeiro')
  await vi.waitFor(() => expect(screen.queryByRole('button', { name: '09:00' })).toBeNull())
  expect(screen.getByRole('button', { name: '09:15' })).toBeTruthy()
})

test('dia cheio oferece a lista de espera ao cliente', async () => {
  rotas['GET /profissionais/10/horarios-livres'] = () => ({ corpo: { inicios: [] } })
  rotas['POST /espera'] = () => ({ status: 201, corpo: { id: 1 } })
  const pessoa = userEvent.setup()
  abrir('/marcar?profissionalId=10&servicoId=5&dia=2099-01-05', 'CLIENTE')

  await pessoa.click(await screen.findByRole('button', { name: 'Avise-me se abrir um horário' }))

  expect(await screen.findByText(/Você está na lista de espera/)).toBeTruthy()
  const envio = vi.mocked(fetch).mock.calls.find(([, o]) => o?.method === 'POST')
  expect(JSON.parse(String(envio?.[1]?.body))).toEqual({ profissionalId: 10, servicoId: 5, dia: '2099-01-05' })
})

test('a equipe não vê a lista de espera ao marcar', async () => {
  rotas['GET /profissionais/10/horarios-livres'] = () => ({ corpo: { inicios: [] } })
  const pessoa = userEvent.setup()
  abrir('/agenda', 'ADMIN')
  await pessoa.click(await screen.findByRole('button', { name: 'Marcar horário' }))
  await pessoa.click(await screen.findByRole('radio', { name: /Corte/ }))
  await screen.findByText(/Nenhum horário livre/)
  expect(screen.queryByRole('button', { name: /Avise-me/ })).toBeNull()
})

test('o link do e-mail pede a senha e depois abre no dia da vaga', async () => {
  rotas['GET /profissionais/10/horarios-livres'] = () => ({ corpo: { inicios: ['2099-01-05T12:00:00Z'] } })
  rotas['POST /auth/login'] = () => ({ corpo: { token: 'token' } })
  const pessoa = userEvent.setup()
  abrir('/marcar?profissionalId=10&servicoId=5&dia=2099-01-05', 'CLIENTE')
  cleanup()
  sessionStorage.clear()
  abrir('/marcar?profissionalId=10&servicoId=5&dia=2099-01-05')

  await pessoa.type(await screen.findByLabelText('Código da empresa'), 'studio-aurora')
  await pessoa.type(screen.getByLabelText('E-mail'), 'p@email.com')
  await pessoa.type(screen.getByLabelText('Senha'), 'senha-forte')
  await pessoa.click(screen.getByRole('button', { name: 'Entrar' }))

  expect(await screen.findByRole('button', { name: '09:00' })).toBeTruthy()
  expect(screen.getByText('segunda-feira, 5 de janeiro')).toBeTruthy()
})

test('o cliente vê a própria espera e sai dela', async () => {
  let esperas = [{ id: 7, profissionalId: 10, profissionalNome: 'Bia Lima', servicoId: 5, servicoNome: 'Corte', dia: '2099-01-05' }]
  rotas['GET /espera'] = () => ({ corpo: esperas })
  rotas['DELETE /espera/7'] = () => {
    esperas = []
    return { status: 204, corpo: null }
  }
  const pessoa = userEvent.setup()
  abrir('/meus-horarios', 'CLIENTE')

  await pessoa.click(await screen.findByRole('button', { name: /Sair da lista/ }))

  await vi.waitFor(() => expect(screen.queryByText(/Bia Lima/)).toBeNull())
})

test('o painel mostra o mês e avisa dos horários sem baixa', async () => {
  const numeros = {
    concluidos: 3, faturado: 260.5, previstos: 0, valorPrevisto: 0, semBaixa: 2, faltas: 1, perdidoEmFaltas: 80,
    cancelados: 1, recuperados: 1, valorRecuperado: 120.5,
  }
  rotas['GET /painel'] = () => ({ corpo: { total: numeros, profissionais: [{ id: 10, nome: 'Bia Lima', numeros }] } })
  abrir('/painel', 'ADMIN')

  expect(await screen.findByText('1 falta, 25% dos atendimentos')).toBeTruthy()
  expect(screen.getByText(/2 horários já passaram/)).toBeTruthy()
  expect(screen.getByRole('row', { name: /Bia Lima.*260,50 3 1 1 1/ })).toBeTruthy()
})

test.each<Papel>(['RECEPCAO', 'PROFISSIONAL'])('%s não vê o painel', async (papel) => {
  abrir('/painel', papel)
  await screen.findByRole('heading', { name: 'Bia Lima' })
  expect(screen.queryByRole('link', { name: 'Painel' })).toBeNull()
})
