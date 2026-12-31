import { act, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { abrir, BIA, pagina, rotas } from './servidorFalso'

const CAIO = { id: 11, nome: 'Caio Reis', usuarioId: null, ativo: true, servicoIds: [5] }
// 5 de janeiro de 2099 é uma segunda
const marcado = (id: number, profissionalId: number, clienteNome: string, dia: string) => ({
  id, profissionalId, profissionalNome: 'x', clienteNome, servicoId: 5, servicoNome: 'Corte',
  inicio: `${dia}T12:00:00Z`, fim: `${dia}T12:30:00Z`, preco: 40, status: 'AGENDADO',
})

function equipeDeDois() {
  rotas['GET /profissionais'] = () => pagina([BIA, CAIO])
  rotas['GET /agendamentos'] = () => pagina([
    marcado(1, 10, 'Joana Dias', '2099-01-05'), marcado(2, 10, 'Rita Moraes', '2099-01-07'),
    marcado(3, 11, 'Bruno Teles', '2099-01-07'),
  ])
}

const pedidos = () => vi.mocked(fetch).mock.calls.map(([url]) => String(url))

test('a agenda pede a equipe inteira de uma vez, e não profissional por profissional', async () => {
  equipeDeDois()
  abrir('/agenda?dia=2099-01-05', 'ADMIN')
  await screen.findByRole('heading', { name: 'Caio Reis' })
  expect(pedidos()).toContain('/api/agenda?de=2099-01-05&ate=2099-01-05')
  expect(pedidos().filter((url) => /profissionais\/\d/.test(url))).toEqual([])
})

test('a semana mostra os sete dias de um profissional por vez', async () => {
  equipeDeDois()
  const pessoa = userEvent.setup()
  abrir('/agenda?dia=2099-01-05', 'ADMIN')
  await pessoa.click(await screen.findByRole('button', { name: 'Semana' }))

  expect(await screen.findByRole('button', { name: /Rita Moraes/ })).toBeTruthy()
  expect(screen.getByRole('button', { name: /Joana Dias/ })).toBeTruthy()
  expect(screen.queryByRole('button', { name: /Bruno Teles/ })).toBeNull()
  expect(within(screen.getByRole('region', { name: /Agenda da semana/ })).getAllByRole('heading')).toHaveLength(7)
  expect(pedidos()).toContain('/api/agenda?de=2099-01-05&ate=2099-01-11')

  await pessoa.selectOptions(screen.getByLabelText('Agenda de'), 'Caio Reis')
  expect(await screen.findByRole('button', { name: /Bruno Teles/ })).toBeTruthy()
  expect(screen.queryByRole('button', { name: /Rita Moraes/ })).toBeNull()
})

test('dia inválido no endereço abre em hoje', async () => {
  abrir('/agenda?dia=2099-99-99', 'ADMIN')
  await screen.findByRole('heading', { name: 'Bia Lima' })
  expect(screen.getByRole('button', { name: 'Hoje' }).hasAttribute('disabled')).toBe(true)
})

test('a agenda aberta se atualiza sozinha e uma falha passageira não apaga o que está na tela', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    rotas['GET /agendamentos'] = () => pagina([])
    abrir('/agenda?dia=2099-01-05', 'ADMIN')
    await screen.findByRole('heading', { name: 'Bia Lima' })

    rotas['GET /agendamentos'] = () => pagina([marcado(1, 10, 'Joana Dias', '2099-01-05')])
    await act(() => vi.advanceTimersByTimeAsync(60_000))
    expect(await screen.findByRole('button', { name: /Joana Dias/ })).toBeTruthy()

    rotas['GET /agendamentos'] = () => ({ status: 500, corpo: { detail: 'fora do ar' } })
    await act(() => vi.advanceTimersByTimeAsync(60_000))
    expect(await screen.findByText(/fora do ar/)).toBeTruthy()
    expect(screen.getByRole('button', { name: /Joana Dias/ })).toBeTruthy()
  } finally {
    vi.useRealTimers()
  }
})
