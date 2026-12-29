import { useState } from 'react'
import { Link, useLocation } from 'react-router'
import { api, NOME_DO_STATUS, type Agendamento } from '../api'
import { DetalheDoAgendamento } from '../componentes/DetalheDoAgendamento'
import { escreverDia, hojeEm, hora, somarDias } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

export function MeusHorarios() {
  const fuso = useEu().empresa.fusoHorario
  const hoje = hojeEm(fuso)
  const local = useLocation()
  const [aberto, setAberto] = useState<Agendamento | null>(null)
  const [aviso, setAviso] = useState<string>(local.state?.aviso ?? '')

  const meus = useBusca('meus', () =>
    api.todos<Agendamento>(`/agendamentos?de=${somarDias(hoje, -365)}&ate=${somarDias(hoje, 365)}`))

  const [agora] = useState(() => new Date())
  const proximos = meus.dados?.filter((a) => a.status === 'AGENDADO' && new Date(a.fim) > agora) ?? []
  const anteriores = meus.dados?.filter((a) => !proximos.includes(a)).reverse() ?? []

  return (
    <div className="estreita">
      <h1>Meus horários</h1>
      <p className="aviso-feito" role="status">{aviso}</p>
      {meus.erro && <p className="erro">{meus.erro} <button type="button" className="botao-texto" onClick={meus.recarregar}>Tentar de novo</button></p>}
      {meus.carregando && <p className="aviso-calmo">Carregando seus horários…</p>}

      {meus.dados && proximos.length === 0 && (
        <p className="vazio">Você não tem horário marcado. <Link className="botao" to="/marcar">Marcar horário</Link></p>
      )}
      <Lista itens={proximos} fuso={fuso} aoAbrir={setAberto} />

      {anteriores.length > 0 && (
        <>
          <h2>Anteriores e cancelados</h2>
          <Lista itens={anteriores} fuso={fuso} aoAbrir={setAberto} />
        </>
      )}

      {aberto && (
        <DetalheDoAgendamento agendamento={aberto} aoFechar={() => setAberto(null)}
          aoMudar={(mensagem) => { setAberto(null); setAviso(mensagem); meus.recarregar() }} />
      )}
    </div>
  )
}

function Lista({ itens, fuso, aoAbrir }: { itens: Agendamento[]; fuso: string; aoAbrir: (a: Agendamento) => void }) {
  return (
    <ul className="lista">
      {itens.map((a) => {
        const dia = hojeEm(fuso, new Date(a.inicio))
        return (
          <li key={a.id}>
            <button type="button" data-status={a.status} onClick={() => aoAbrir(a)}>
              <span className="lista-data"><b>{Number(dia.slice(8))}</b>{escreverDia(dia, { month: 'short' }).replace('.', '')}</span>
              <span className="lista-texto">
                <b>{a.servicoNome}</b>
                <span>{escreverDia(dia, { weekday: 'long' })}, {hora(a.inicio, fuso)}, com {a.profissionalNome}</span>
              </span>
              {a.status !== 'AGENDADO' && <small>{NOME_DO_STATUS[a.status]}</small>}
            </button>
          </li>
        )
      })}
    </ul>
  )
}
