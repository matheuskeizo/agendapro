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
  rotas = {
    'GET /servicos': () => pagina([SERVICO]),
    'GET /profissionais': () => pagina([BIA]),
    'GET /profissionais/10/horarios': () => pagina([]),
    'GET /profissionais/10/bloqueios': () => pagina([]),
    'GET /agendamentos': () => pagina([]),
  }
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url, opcoes) => {
    const chave = `${opcoes?.method ?? 'GET'} ${String(url).replace('/api', '').split('?')[0]}`
    const { status = 200, corpo } = rotas[chave]?.() ?? { status: 404, corpo: { detail: `sem rota: ${chave}` } }
    return new Response(JSON.stringify(corpo), { status })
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
