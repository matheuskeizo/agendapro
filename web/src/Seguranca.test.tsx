import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import type { Papel } from './api'
import { guardaDoToken } from './api'
import { abrir, enviados, pagina, rotas } from './servidorFalso'

async function preencher(atual: string, nova: string, repetida: string) {
  const pessoa = userEvent.setup()
  await pessoa.click(await screen.findByRole('link', { name: /Pessoa Teste/ }))
  await pessoa.type(screen.getByLabelText('Senha atual'), atual)
  await pessoa.type(screen.getByLabelText('Senha nova'), nova)
  await pessoa.type(screen.getByLabelText('Repita a senha nova'), repetida)
  await pessoa.click(screen.getByRole('button', { name: 'Trocar senha' }))
}

test.each<[Papel, string]>([['PROFISSIONAL', '/agenda'], ['CLIENTE', '/meus-horarios']])(
  '%s troca a senha e continua logado com o token novo', async (papel, inicio) => {
    rotas['PUT /me/senha'] = () => ({ corpo: { token: 'token-novo' } })
    abrir(inicio, papel)

    await preencher('senha-antiga', 'senha-nova-456', 'senha-nova-456')

    expect(await screen.findByText(/Senha trocada/)).toBeTruthy()
    expect(guardaDoToken.ler()).toBe('token-novo')
    expect(enviados('PUT', '/me/senha')).toEqual([{ senhaAtual: 'senha-antiga', novaSenha: 'senha-nova-456' }])
    // a senha não fica na tela depois de trocada
    expect((screen.getByLabelText('Senha atual') as HTMLInputElement).value).toBe('')
  })

test('senha repetida diferente nem sai da tela', async () => {
  abrir('/agenda', 'RECEPCAO')

  await preencher('senha-antiga', 'senha-nova-456', 'senha-nova-457')

  expect((await screen.findByRole('alert')).textContent).toContain('não são iguais')
  expect(enviados('PUT', '/me/senha')).toEqual([])
})

test('senha atual errada mostra o aviso e mantém a sessão', async () => {
  rotas['PUT /me/senha'] = () => ({ status: 400, corpo: { codigo: 'PARAMETRO_INVALIDO', detail: 'A senha atual não confere.' } })
  abrir('/agenda', 'ADMIN')

  await preencher('errada', 'senha-nova-456', 'senha-nova-456')

  expect((await screen.findByRole('alert')).textContent).toContain('não confere')
  expect(guardaDoToken.ler()).toBe('token')
})

test('o histórico mostra quem fez o quê, na hora da empresa, e busca', async () => {
  rotas['GET /auditoria'] = () => pagina([
    { id: 2, em: '2026-12-30T01:30:00Z', quem: 'Ana', descricao: 'Tirou o acesso de Caio Reis' },
  ])
  const pessoa = userEvent.setup()
  abrir('/historico', 'ADMIN')

  const linha = await screen.findByText('Tirou o acesso de Caio Reis')
  expect(linha.closest('li')?.textContent).toContain('Ana')
  expect(linha.closest('li')?.textContent).toMatch(/29\/12\/2026.*22:30/)

  rotas['GET /auditoria'] = () => pagina([])
  await pessoa.type(screen.getByLabelText('Buscar no histórico'), 'bia')
  expect(await screen.findByText('Nada encontrado com essa busca.')).toBeTruthy()
})

test('a recepção não vê o histórico', async () => {
  abrir('/historico', 'RECEPCAO')
  await screen.findByRole('navigation', { name: 'Principal' })
  expect(screen.queryByRole('link', { name: 'Histórico' })).toBeNull()
  expect(screen.queryByRole('heading', { name: 'Histórico' })).toBeNull()
})
