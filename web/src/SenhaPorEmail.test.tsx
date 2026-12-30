import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { abrir, enviados, rotas } from './servidorFalso'

afterEach(() => vi.unstubAllEnvs())

test('pede o link sem dizer se a conta existe', async () => {
  rotas['POST /auth/esqueci-a-senha'] = () => ({ status: 202, corpo: null })
  const pessoa = userEvent.setup()
  abrir('/entrar')

  await pessoa.click(screen.getByRole('link', { name: 'Esqueci a senha' }))
  await pessoa.type(screen.getByLabelText('Código da empresa'), 'studio-aurora')
  await pessoa.type(screen.getByLabelText('E-mail'), 'ana@email.com')
  await pessoa.click(screen.getByRole('button', { name: 'Enviar link' }))

  expect((await screen.findByRole('status')).textContent).toContain('Se essa conta existir')
  expect(enviados('POST', '/auth/esqueci-a-senha')).toEqual([{ codigoEmpresa: 'studio-aurora', email: 'ana@email.com' }])
})

test('cria a senha nova com o código que veio no link', async () => {
  rotas['POST /auth/nova-senha'] = () => ({ status: 204, corpo: null })
  const pessoa = userEvent.setup()
  abrir('/nova-senha#abc.def')

  await pessoa.type(screen.getByLabelText('Senha nova'), 'senha-nova-456')
  await pessoa.type(screen.getByLabelText('Repita a senha nova'), 'senha-nova-457')
  await pessoa.click(screen.getByRole('button', { name: 'Criar senha' }))
  expect((await screen.findByRole('alert')).textContent).toContain('não são iguais')

  await pessoa.clear(screen.getByLabelText('Repita a senha nova'))
  await pessoa.type(screen.getByLabelText('Repita a senha nova'), 'senha-nova-456')
  await pessoa.click(screen.getByRole('button', { name: 'Criar senha' }))

  expect(await screen.findByText(/Senha criada/)).toBeTruthy()
  expect(enviados('POST', '/auth/nova-senha')).toEqual([{ codigo: 'abc.def', novaSenha: 'senha-nova-456' }])
})

test('na demonstração, que não envia e-mail, o link não aparece', () => {
  vi.stubEnv('VITE_DEMONSTRACAO', 'true')
  abrir('/entrar')
  expect(screen.queryByRole('link', { name: 'Esqueci a senha' })).toBeNull()
})
