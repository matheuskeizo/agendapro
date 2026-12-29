import { useEffect, useState } from 'react'
import { mensagemDe } from './api'

interface Resultado<T> {
  chave: string
  dados?: T
  erro?: string
}

/** Busca de novo quando a chave muda e ignora a resposta atrasada de uma chave antiga. Chave nula não busca. */
export function useBusca<T>(chave: string | null, buscar: () => Promise<T>) {
  const [resultado, setResultado] = useState<Resultado<T> | null>(null)
  const [versao, setVersao] = useState(0)

  useEffect(() => {
    if (chave === null) return
    let atual = true
    buscar().then(
      (dados) => atual && setResultado({ chave, dados }),
      (erro) => atual && setResultado({ chave, erro: mensagemDe(erro) }),
    )
    return () => {
      atual = false
    }
    // buscar muda a cada render; quem diz o que está sendo buscado é a chave
    // oxlint-disable-next-line react-hooks/exhaustive-deps
  }, [chave, versao])

  const daChave = resultado?.chave === chave ? resultado : null
  return {
    dados: daChave?.dados,
    erro: daChave?.erro,
    carregando: chave !== null && !daChave,
    recarregar: () => setVersao((v) => v + 1),
  }
}
