import { useEffect } from 'react'
import { api } from '../api'
import { useSessao } from '../sessao'
import { useEnvio } from '../useEnvio'

/** Entrada da demonstração pública: cria um salão só para o visitante. */
export function Experimentar() {
  const { experimentar } = useSessao()
  const { erro, enviando, enviar } = useEnvio()

  // a API gratuita dorme sem uso; ela começa a acordar enquanto a pessoa lê a página
  useEffect(() => {
    api.buscar('/actuator/health').catch(() => {})
  }, [])

  return (
    <section className="experimentar">
      <h1>Veja funcionando</h1>
      <p>Um salão fictício só para você, com a agenda cheia. Dá para ver como dono, recepção, profissional ou cliente.</p>
      <button type="button" className="botao" disabled={enviando} onClick={() => enviar(experimentar)}>
        {enviando ? 'Montando o salão…' : 'Experimentar sem cadastro'}
      </button>
      {enviando && <p className="aviso-calmo" role="status">Se ninguém entrou há pouco, o servidor está acordando. Pode levar cerca de 1 minuto.</p>}
      {erro && <p className="erro" role="alert">{erro}</p>}
    </section>
  )
}
