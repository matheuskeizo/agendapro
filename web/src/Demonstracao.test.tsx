import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { guardaDoToken } from './api'
import { abrir, logarComo, rotas } from './servidorFalso'

afterEach(() => vi.unstubAllEnvs())

const acessos = { ADMIN: 't-admin', RECEPCAO: 't-recepcao', PROFISSIONAL: 't-profissional', CLIENTE: 't-cliente' }

function ligar() {
  vi.stubEnv('VITE_DEMONSTRACAO', 'true')
  rotas['GET /actuator/health'] = () => ({ corpo: { status: 'UP' } })
  rotas['POST /demonstracao'] = () => {
    logarComo('ADMIN')
    return { status: 201, corpo: { acessos } }
  }
}

test('o visitante entra sem cadastro e troca de papel', async () => {
  ligar()
  const pessoa = userEvent.setup()
  abrir('/entrar')

  await pessoa.click(screen.getByRole('button', { name: 'Experimentar sem cadastro' }))
  const papel = await screen.findByLabelText('Ver como') as HTMLSelectElement
  expect(papel.value).toBe('ADMIN')
  expect(guardaDoToken.ler()).toBe('t-admin')

  logarComo('CLIENTE')
  await pessoa.selectOptions(papel, 'CLIENTE')
  expect(await screen.findByRole('heading', { name: 'Meus horários' })).toBeTruthy()
  expect(guardaDoToken.ler()).toBe('t-cliente')

  await pessoa.click(screen.getByRole('button', { name: 'Sair' }))
  await screen.findByRole('button', { name: 'Experimentar sem cadastro' })
  expect(sessionStorage.length).toBe(0)
})

test('a API começa a acordar quando a página abre, e a falha aparece', async () => {
  ligar()
  rotas['POST /demonstracao'] = () => ({ status: 502, corpo: null })
  const pessoa = userEvent.setup()
  abrir('/entrar')
  await waitFor(() => expect(fetch).toHaveBeenCalledWith('/api/actuator/health', expect.anything()))

  await pessoa.click(screen.getByRole('button', { name: 'Experimentar sem cadastro' }))

  expect((await screen.findByRole('alert')).textContent).toContain('Tente de novo')
})

test('fora da demonstração nada disso aparece', async () => {
  abrir('/entrar')
  await screen.findByRole('button', { name: 'Entrar' })
  expect(screen.queryByRole('button', { name: /Experimentar/ })).toBeNull()

  abrir('/agenda', 'ADMIN')
  await screen.findByRole('navigation', { name: 'Principal' })
  expect(screen.queryByLabelText('Ver como')).toBeNull()
})
