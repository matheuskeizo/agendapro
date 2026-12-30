import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import type { Papel } from '../api'
import { useEu, useSessao } from '../sessao'

const NOME_DO_PAPEL: Record<Papel, string> = {
  ADMIN: 'Administração',
  RECEPCAO: 'Recepção',
  PROFISSIONAL: 'Profissional',
  CLIENTE: 'Cliente',
}

export function Casca({ children }: { children: ReactNode }) {
  const eu = useEu()
  const { sair } = useSessao()

  return (
    <>
      <a className="pular" href="#conteudo">Pular para o conteúdo</a>
      <header className="topo">
        <strong className="topo-empresa">{eu.empresa.nome}</strong>
        <nav aria-label="Principal">
          {eu.papel === 'CLIENTE' ? (
            <>
              <NavLink to="/meus-horarios">Meus horários</NavLink>
              <NavLink to="/marcar">Marcar horário</NavLink>
            </>
          ) : (
            <>
              <NavLink to="/agenda">Agenda</NavLink>
              {eu.papel === 'PROFISSIONAL' && <NavLink to="/meu-expediente">Meu expediente</NavLink>}
              {eu.papel !== 'PROFISSIONAL' && <NavLink to="/clientes">Clientes</NavLink>}
              {eu.papel === 'ADMIN' && (
                <>
                  <NavLink to="/servicos">Serviços</NavLink>
                  <NavLink to="/equipe">Equipe</NavLink>
                  <NavLink to="/painel">Painel</NavLink>
                </>
              )}
            </>
          )}
        </nav>
        <div className="topo-pessoa">
          <span>
            {eu.nome}
            <small>{NOME_DO_PAPEL[eu.papel]}</small>
          </span>
          <button type="button" className="botao-texto" onClick={sair}>Sair</button>
        </div>
      </header>
      <main id="conteudo">{children}</main>
    </>
  )
}
