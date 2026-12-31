import { createContext, use, useEffect, useState, type ReactNode } from 'react'
import { acessosDaDemonstracao, api, ErroDaApi, guardaDoToken, type Eu, type Papel } from './api'

interface Sessao {
  /** undefined enquanto confere o token guardado; null sem login. */
  eu: Eu | null | undefined
  entrar: (codigoEmpresa: string, email: string, senha: string) => Promise<void>
  experimentar: () => Promise<void>
  verComo: (papel: Papel) => Promise<void>
  /** A última sessão acabou sozinha, sem a pessoa sair. */
  expirou: boolean
  sair: () => void
}

const Contexto = createContext<Sessao | null>(null)

export function ProvedorDeSessao({ children }: { children: ReactNode }) {
  const [eu, setEu] = useState<Eu | null | undefined>(() => (guardaDoToken.ler() ? undefined : null))

  const [expirou, setExpirou] = useState(false)

  function sair() {
    guardaDoToken.apagar()
    setEu(null)
    setExpirou(false)
  }

  useEffect(() => {
    guardaDoToken.quandoExpirar(() => {
      sair()
      setExpirou(true)
    })
    let novaTentativa: ReturnType<typeof setTimeout>
    function conferir() {
      if (!guardaDoToken.ler()) return
      // servidor fora do ar não é motivo para desconectar: o 401 já saiu por quandoExpirar
      api.buscar<Eu>('/me').then(setEu, (erro) => {
        if (!(erro instanceof ErroDaApi && erro.status === 401)) novaTentativa = setTimeout(conferir, 3_000)
      })
    }
    conferir()
    return () => clearTimeout(novaTentativa)
  }, [])

  async function entrar(codigoEmpresa: string, email: string, senha: string) {
    const { token } = await api.enviar<{ token: string }>('/auth/login', { codigoEmpresa, email, senha })
    guardaDoToken.gravar(token)
    setEu(await api.buscar<Eu>('/me'))
  }

  async function experimentar() {
    const { acessos } = await api.enviar<{ acessos: Record<Papel, string> }>('/demonstracao')
    acessosDaDemonstracao.gravar(acessos)
    guardaDoToken.gravar(acessos.ADMIN)
    setEu(await api.buscar<Eu>('/me'))
  }

  async function verComo(papel: Papel) {
    const acessos = acessosDaDemonstracao.ler()
    if (!acessos) return
    guardaDoToken.gravar(acessos[papel])
    // fecha a tela aberta: ela ainda mostra o que o papel anterior podia ver
    setEu(undefined)
    await api.buscar<Eu>('/me').then(setEu, sair)
  }

  return <Contexto value={{ eu, expirou, entrar, experimentar, verComo, sair }}>{children}</Contexto>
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
