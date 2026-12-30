import type { ReactNode } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router'
import type { Papel } from './api'
import { Casca } from './componentes/Casca'
import { Agenda } from './paginas/Agenda'
import { CriarConta } from './paginas/CriarConta'
import { Entrar } from './paginas/Entrar'
import { MarcarHorario } from './paginas/MarcarHorario'
import { MeusHorarios } from './paginas/MeusHorarios'
import { Painel } from './paginas/Painel'
import { useSessao } from './sessao'

const EQUIPE: Papel[] = ['ADMIN', 'RECEPCAO', 'PROFISSIONAL']

const inicioDe = (papel: Papel) => (papel === 'CLIENTE' ? '/meus-horarios' : '/agenda')

/** Só conforto: leva cada papel à tela certa. Quem protege os dados é a API. */
function So({ papeis, children }: { papeis: Papel[]; children: ReactNode }) {
  const { eu } = useSessao()
  const { pathname, search } = useLocation()
  if (eu === undefined) return <p className="aguarde">Abrindo…</p>
  // guarda a tela pedida: quem chega pelo link do e-mail volta para ela depois de entrar
  if (eu === null) return <Navigate to="/entrar" replace state={{ destino: pathname + search }} />
  if (!papeis.includes(eu.papel)) return <Navigate to={inicioDe(eu.papel)} replace />
  return <Casca>{children}</Casca>
}

function SemLogin({ children }: { children: ReactNode }) {
  const { eu } = useSessao()
  const destino: string | undefined = useLocation().state?.destino
  if (eu === undefined) return <p className="aguarde">Abrindo…</p>
  return eu ? <Navigate to={destino ?? inicioDe(eu.papel)} replace /> : children
}

export function App() {
  return (
    <Routes>
      <Route path="/entrar" element={<SemLogin><Entrar /></SemLogin>} />
      <Route path="/criar-conta" element={<SemLogin><CriarConta /></SemLogin>} />
      <Route path="/agenda" element={<So papeis={EQUIPE}><Agenda /></So>} />
      <Route path="/painel" element={<So papeis={['ADMIN']}><Painel /></So>} />
      <Route path="/meus-horarios" element={<So papeis={['CLIENTE']}><MeusHorarios /></So>} />
      <Route path="/marcar" element={<So papeis={['CLIENTE']}><MarcarHorario /></So>} />
      <Route path="*" element={<Navigate to="/entrar" replace />} />
    </Routes>
  )
}
