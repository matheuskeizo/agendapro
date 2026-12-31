import type { ReactNode } from 'react'
import { Link, NavLink } from 'react-router'
import { acessosDaDemonstracao, type Papel } from '../api'
import { useEu, useSessao } from '../sessao'

const NOME_DO_PAPEL: Record<Papel, string> = {
  ADMIN: 'Administração',
  RECEPCAO: 'Recepção',
  PROFISSIONAL: 'Profissional',
  CLIENTE: 'Cliente',
}

export function Casca({ children }: { children: ReactNode }) {
  const eu = useEu()
  const { sair, verComo } = useSessao()

  return (
    <>
      <a className="pular" href="#conteudo">Pular para o conteúdo</a>
      {acessosDaDemonstracao.ler() && (
        <aside className="faixa-demonstracao" aria-label="Demonstração">
          <span>Demonstração: os dados são fictícios e o salão é só seu.</span>
          <label>
            Ver como{' '}
            <select value={eu.papel} onChange={(e) => void verComo(e.target.value as Papel)}>
              {Object.entries(NOME_DO_PAPEL).map(([papel, nome]) => <option key={papel} value={papel}>{nome}</option>)}
            </select>
          </label>
        </aside>
      )}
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
                  <NavLink to="/historico">Histórico</NavLink>
                </>
              )}
            </>
          )}
        </nav>
        <div className="topo-pessoa">
          <Link to="/minha-conta" title="Minha conta">
            <span>{eu.nome}</span>
            <small>{NOME_DO_PAPEL[eu.papel]}</small>
          </Link>
          <button type="button" className="botao-texto" onClick={sair}>Sair</button>
        </div>
      </header>
      <main id="conteudo">{children}</main>
    </>
  )
}
