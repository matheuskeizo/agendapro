import { useCallback, useEffect, useRef, useState } from 'react'
import { mensagemDe } from './api'

interface Resultado<T> {
  chave: string
  dados?: T
  erro?: string
}

/**
 * Busca de novo quando a chave muda e ignora a resposta atrasada de uma chave antiga. Chave nula não busca.
 * atraso segura a busca enquanto a pessoa digita; a primeira sai na hora.
 */
export function useBusca<T>(chave: string | null, buscar: () => Promise<T>, atraso = 0) {
  const [resultado, setResultado] = useState<Resultado<T> | null>(null)
  const [versao, setVersao] = useState(0)
  const chaveAnterior = useRef<string | null>(null)

  useEffect(() => {
    if (chave === null) return
    let atual = true
    const digitando = chaveAnterior.current !== null && chaveAnterior.current !== chave
    chaveAnterior.current = chave
    const iniciar = () => buscar().then(
      (dados) => atual && setResultado({ chave, dados }),
      // a falha ao atualizar não apaga o que já estava na tela
      (erro) => atual && setResultado((r) => ({ chave, dados: r?.chave === chave ? r.dados : undefined, erro: mensagemDe(erro) })),
    )
    const espera = digitando && atraso > 0 ? setTimeout(iniciar, atraso) : void iniciar()
    return () => {
      atual = false
      clearTimeout(espera)
    }
    // buscar muda a cada render; quem diz o que está sendo buscado é a chave
    // oxlint-disable-next-line react-hooks/exhaustive-deps
  }, [chave, versao])

  const recarregar = useCallback(() => setVersao((v) => v + 1), [])
  const daChave = resultado?.chave === chave ? resultado : null
  return {
    dados: daChave?.dados,
    erro: daChave?.erro,
    carregando: chave !== null && !daChave,
    recarregar,
  }
}
