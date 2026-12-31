import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { guardaDoToken } from './api'
import { abrir, enviados, rotas } from './servidorFalso'

test('quando a sessão expira, a entrada explica o motivo', async () => {
  rotas['GET /profissionais'] = () => ({ status: 401, corpo: { codigo: 'NAO_AUTENTICADO', detail: 'expirado' } })
  abrir('/agenda', 'ADMIN')
  expect(await screen.findByText(/Sua sessão terminou/)).toBeTruthy()
})

test('quem sai por conta própria não vê aviso de sessão', async () => {
  const pessoa = userEvent.setup()
  abrir('/agenda', 'ADMIN')
  await pessoa.click(await screen.findByRole('button', { name: 'Sair' }))
  await screen.findByRole('heading', { name: 'Entrar na agenda' })
  expect(screen.queryByText(/Sua sessão terminou/)).toBeNull()
})

test('servidor fora do ar ao recarregar não desconecta ninguém', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    guardaDoToken.gravar('token')
    rotas['GET /me'] = () => ({ status: 503, corpo: null })
    abrir('/agenda')
    await vi.advanceTimersByTimeAsync(100)
    expect(guardaDoToken.ler()).toBe('token')

    abrir('/agenda', 'ADMIN')
    await vi.advanceTimersByTimeAsync(3_000)
    expect((await screen.findAllByRole('heading', { name: 'Bia Lima' })).length).toBeGreaterThan(0)
  } finally {
    vi.useRealTimers()
  }
})

test('o link do salão já traz o código preenchido', async () => {
  rotas['POST /auth/cadastro'] = () => ({ status: 201, corpo: {} })
  const pessoa = userEvent.setup()
  abrir('/criar-conta?empresa=studio-aurora')
  await pessoa.type(await screen.findByLabelText('Nome'), 'Joana Dias')
  await pessoa.type(screen.getByLabelText('Telefone com DDD'), '11987654321')
  await pessoa.type(screen.getByLabelText('E-mail'), 'j@email.com')
  await pessoa.type(screen.getByLabelText('Senha'), 'senha-forte')
  await pessoa.click(screen.getByRole('button', { name: 'Criar conta' }))
  await vi.waitFor(() => expect(enviados('POST', '/auth/cadastro')[0]).toMatchObject({ codigoEmpresa: 'studio-aurora' }))
})

test('a recepção copia o link do salão para mandar ao cliente', async () => {
  const pessoa = userEvent.setup()
  abrir('/clientes', 'RECEPCAO')
  await pessoa.click(await screen.findByRole('button', { name: 'Copiar link de cadastro' }))
  expect(await screen.findByText(/Link copiado/)).toBeTruthy()
  expect(await navigator.clipboard.readText()).toBe(`${location.origin}/criar-conta?empresa=studio-aurora`)
})

test('cada tela tem o próprio título na aba', async () => {
  abrir('/clientes', 'ADMIN')
  await screen.findByRole('heading', { name: 'Clientes' })
  expect(document.title).toBe('Clientes | AgendaPro')
})
