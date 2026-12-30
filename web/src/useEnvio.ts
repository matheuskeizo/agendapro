import { useState } from 'react'
import { mensagemDe } from './api'

/** O que todo formulário repete: trava o botão durante o envio e mostra o erro da API. */
export function useEnvio() {
  const [erro, setErro] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function enviar(acao: () => Promise<void>) {
    setEnviando(true)
    setErro('')
    try {
      await acao()
    } catch (e) {
      setErro(mensagemDe(e))
    } finally {
      setEnviando(false)
    }
  }

  return { erro, enviando, enviar }
}
