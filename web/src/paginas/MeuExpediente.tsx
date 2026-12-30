import { api, corDoProfissional, type Profissional } from '../api'
import { Expediente } from '../componentes/Expediente'
import { Folgas } from '../componentes/Folgas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

export function MeuExpediente() {
  const eu = useEu()
  const equipe = useBusca('equipe', () => api.todos<Profissional>('/profissionais'))
  const minha = equipe.dados?.find((p) => p.usuarioId === eu.id)

  return (
    <div className="cadastro">
      <h1>Meu expediente</h1>
      {equipe.erro && <p className="erro">{equipe.erro}</p>}
      {equipe.dados && !minha && <p className="aviso-calmo">Seu login ainda não está ligado a uma agenda. Peça à administração para fazer a ligação.</p>}
      {equipe.dados && minha && (
        <>
          <Expediente profissionalId={minha.id} cor={corDoProfissional(equipe.dados, minha.id)} />
          <Folgas profissionalId={minha.id} />
        </>
      )}
    </div>
  )
}
