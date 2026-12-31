import { useEffect, type ReactNode } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router'
import type { Papel } from './api'
import { Casca } from './componentes/Casca'
import { Agenda } from './paginas/Agenda'
import { Clientes } from './paginas/Clientes'
import { CriarConta } from './paginas/CriarConta'
import { CriarEmpresa } from './paginas/CriarEmpresa'
import { Entrar } from './paginas/Entrar'
import { Equipe } from './paginas/Equipe'
import { EsqueciASenha } from './paginas/EsqueciASenha'
import { FichaDoProfissional } from './paginas/FichaDoProfissional'
import { Historico } from './paginas/Historico'
import { MarcarHorario } from './paginas/MarcarHorario'
import { MeuExpediente } from './paginas/MeuExpediente'
import { MeusHorarios } from './paginas/MeusHorarios'
import { MinhaConta } from './paginas/MinhaConta'
import { NovaSenha } from './paginas/NovaSenha'
import { Painel } from './paginas/Painel'
import { Servicos } from './paginas/Servicos'
import { useSessao } from './sessao'

const EQUIPE: Papel[] = ['ADMIN', 'RECEPCAO', 'PROFISSIONAL']

const TITULOS: Record<string, string> = {
  entrar: 'Entrar', 'criar-conta': 'Criar conta', 'criar-empresa': 'Criar empresa',
  'esqueci-a-senha': 'Esqueci a senha', 'nova-senha': 'Nova senha', agenda: 'Agenda', clientes: 'Clientes',
  servicos: 'Serviços', equipe: 'Equipe', 'meu-expediente': 'Meu expediente', painel: 'Painel',
  historico: 'Histórico', 'minha-conta': 'Minha conta', 'meus-horarios': 'Meus horários', marcar: 'Marcar horário',
}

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
  const { pathname } = useLocation()
  useEffect(() => {
    const titulo = TITULOS[pathname.split('/')[1]]
    document.title = titulo ? `${titulo} | AgendaPro` : 'AgendaPro'
    document.documentElement.scrollTop = 0
  }, [pathname])

  return (
    <Routes>
      <Route path="/entrar" element={<SemLogin><Entrar /></SemLogin>} />
      <Route path="/criar-conta" element={<SemLogin><CriarConta /></SemLogin>} />
      <Route path="/criar-empresa" element={<SemLogin><CriarEmpresa /></SemLogin>} />
      <Route path="/esqueci-a-senha" element={<SemLogin><EsqueciASenha /></SemLogin>} />
      <Route path="/nova-senha" element={<NovaSenha />} />
      <Route path="/agenda" element={<So papeis={EQUIPE}><Agenda /></So>} />
      <Route path="/clientes" element={<So papeis={['ADMIN', 'RECEPCAO']}><Clientes /></So>} />
      <Route path="/servicos" element={<So papeis={['ADMIN']}><Servicos /></So>} />
      <Route path="/equipe" element={<So papeis={['ADMIN']}><Equipe /></So>} />
      <Route path="/equipe/:id" element={<So papeis={['ADMIN']}><FichaDoProfissional /></So>} />
      <Route path="/meu-expediente" element={<So papeis={['PROFISSIONAL']}><MeuExpediente /></So>} />
      <Route path="/painel" element={<So papeis={['ADMIN']}><Painel /></So>} />
      <Route path="/historico" element={<So papeis={['ADMIN']}><Historico /></So>} />
      <Route path="/minha-conta" element={<So papeis={[...EQUIPE, 'CLIENTE']}><MinhaConta /></So>} />
      <Route path="/meus-horarios" element={<So papeis={['CLIENTE']}><MeusHorarios /></So>} />
      <Route path="/marcar" element={<So papeis={['CLIENTE']}><MarcarHorario /></So>} />
      <Route path="*" element={<Navigate to="/entrar" replace />} />
    </Routes>
  )
}
