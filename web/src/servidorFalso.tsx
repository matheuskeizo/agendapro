import { cleanup, render } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, vi } from 'vitest'
import { App } from './App'
import { guardaDoToken, type Papel } from './api'
import { ProvedorDeSessao } from './sessao'

export const CORTE = { id: 5, nome: 'Corte', duracaoMinutos: 30, preco: 40, ativo: true }
export const BIA = { id: 10, nome: 'Bia Lima', usuarioId: 22 as number | null, ativo: true, servicoIds: [5] }

type Resposta = { status?: number; corpo: unknown }
/** Cada teste troca as rotas que precisa. A chave é "MÉTODO /caminho", sem a query. */
export let rotas: Record<string, (corpo: never) => Resposta>

export const pagina = (conteudo: unknown[]) => ({ corpo: { conteudo, totalPaginas: 1 } })

beforeEach(() => {
  sessionStorage.clear()
  // o jsdom não abre <dialog>
  HTMLDialogElement.prototype.showModal = function () { this.open = true }
  HTMLDialogElement.prototype.close = function () { this.open = false }
  rotas = {
    'GET /servicos': () => pagina([CORTE]),
    'GET /profissionais': () => pagina([BIA]),
    'GET /profissionais/10/horarios': () => pagina([]),
    'GET /profissionais/10/bloqueios': () => pagina([]),
    'GET /agenda': () => ({ corpo: { expedientes: [], bloqueios: [] } }),
    'GET /usuarios': () => pagina([]),
    'GET /clientes': () => pagina([]),
    'GET /agendamentos': () => pagina([]),
    'GET /espera': () => ({ corpo: [] }),
  }
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url, opcoes) => {
    const chave = `${opcoes?.method ?? 'GET'} ${String(url).replace('/api', '').split('?')[0]}`
    const enviado = opcoes?.body ? JSON.parse(String(opcoes.body)) : undefined
    const { status = 200, corpo } = rotas[chave]?.(enviado as never) ?? { status: 404, corpo: { detail: `sem rota: ${chave}` } }
    return new Response(status === 204 ? null : JSON.stringify(corpo), { status })
  })
})
afterEach(cleanup)

/** Os corpos que a tela mandou para a rota, na ordem. */
export function enviados(metodo: string, caminho: string): unknown[] {
  return vi.mocked(fetch).mock.calls
    .filter(([url, o]) => o?.method === metodo && url === `/api${caminho}`)
    .map(([, o]) => (o?.body ? JSON.parse(String(o.body)) : undefined))
}

export function logarComo(papel: Papel) {
  rotas['GET /me'] = () => ({
    corpo: {
      id: 22, nome: 'Pessoa Teste', email: 'p@email.com', papel,
      empresa: { id: 3, codigo: 'studio-aurora', nome: 'Studio Aurora', fusoHorario: 'America/Sao_Paulo' },
    },
  })
}

export function abrir(caminho: string, papel?: Papel) {
  if (papel) {
    guardaDoToken.gravar('token')
    logarComo(papel)
  }
  render(<MemoryRouter initialEntries={[caminho]}><ProvedorDeSessao><App /></ProvedorDeSessao></MemoryRouter>)
}
