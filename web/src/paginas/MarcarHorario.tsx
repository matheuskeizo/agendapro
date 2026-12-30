import { useNavigate, useSearchParams } from 'react-router'
import { Marcar } from '../componentes/Marcar'

export function MarcarHorario() {
  const navegar = useNavigate()
  // o e-mail de vaga traz o link já com o serviço, o profissional e o dia
  const [pedido] = useSearchParams()
  const dia = pedido.get('dia') ?? ''
  return (
    <div className="estreita">
      <h1>Marcar horário</h1>
      <Marcar servicoInicial={Number(pedido.get('servicoId'))} profissionalInicial={Number(pedido.get('profissionalId'))}
        diaInicial={/^\d{4}-\d{2}-\d{2}$/.test(dia) && !Number.isNaN(Date.parse(dia)) ? dia : undefined}
        aoMarcar={() => navegar('/meus-horarios', { state: { aviso: 'Horário marcado.' } })} />
    </div>
  )
}
