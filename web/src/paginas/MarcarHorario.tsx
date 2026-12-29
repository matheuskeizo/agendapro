import { useNavigate } from 'react-router'
import { Marcar } from '../componentes/Marcar'

export function MarcarHorario() {
  const navegar = useNavigate()
  return (
    <div className="estreita">
      <h1>Marcar horário</h1>
      <Marcar aoMarcar={() => navegar('/meus-horarios', { state: { aviso: 'Horário marcado.' } })} />
    </div>
  )
}
