import { createContext, use, useEffect, useState, type ReactNode } from 'react'
import { api, guardaDoToken, type Eu } from './api'

interface Sessao {
  /** undefined enquanto confere o token guardado; null sem login. */
  eu: Eu | null | undefined
  entrar: (codigoEmpresa: string, email: string, senha: string) => Promise<void>
  sair: () => void
}

const Contexto = createContext<Sessao | null>(null)

export function ProvedorDeSessao({ children }: { children: ReactNode }) {
  const [eu, setEu] = useState<Eu | null | undefined>(() => (guardaDoToken.ler() ? undefined : null))

  function sair() {
    guardaDoToken.apagar()
    setEu(null)
  }

  useEffect(() => {
    guardaDoToken.quandoExpirar(sair)
    if (guardaDoToken.ler()) api.buscar<Eu>('/me').then(setEu, sair)
  }, [])

  async function entrar(codigoEmpresa: string, email: string, senha: string) {
    const { token } = await api.enviar<{ token: string }>('/auth/login', { codigoEmpresa, email, senha })
    guardaDoToken.gravar(token)
    setEu(await api.buscar<Eu>('/me'))
  }

  return <Contexto value={{ eu, entrar, sair }}>{children}</Contexto>
}

// oxlint-disable-next-line react/only-export-components
export function useSessao(): Sessao {
  const sessao = use(Contexto)
  if (!sessao) throw new Error('useSessao fora do ProvedorDeSessao')
  return sessao
}

/** Para telas que só existem com alguém logado (a rota protegida garante). */
// oxlint-disable-next-line react/only-export-components
export function useEu(): Eu {
  const { eu } = useSessao()
  if (!eu) throw new Error('Tela protegida aberta sem login')
  return eu
}
