import { useEffect, useState, type CSSProperties } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, corDoProfissional, NOME_DO_STATUS, type Agendamento, type Bloqueio, type Expediente, type Profissional } from '../api'
import { DetalheDoAgendamento } from '../componentes/DetalheDoAgendamento'
import { Janela } from '../componentes/Janela'
import { Marcar } from '../componentes/Marcar'
import { Semana } from '../componentes/Semana'
import { diaDaSemana, diaValido, escreverDia, hojeEm, hora, minutosDaHora, minutosNoDia, semanaDe } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

const PIXELS_POR_MINUTO = 1.7
const ATUALIZAR_A_CADA = 60_000

type DoProfissional<T> = T & { profissionalId: number }

/** Uma coluna é um profissional num dia: na visão do dia muda o profissional; na da semana, o dia. */
interface Coluna {
  chave: string
  titulo: string
  dia: string
  cor: string
  expedientes: Expediente[]
  bloqueios: Bloqueio[]
  agendamentos: Agendamento[]
}

export function Agenda() {
  const eu = useEu()
  const fuso = eu.empresa.fusoHorario
  // no endereço, para recarregar a página sem perder o lugar
  const [lugar, setLugar] = useSearchParams()
  const [agora, setAgora] = useState(() => new Date())
  const [aberto, setAberto] = useState<Agendamento | null>(null)
  const [marcando, setMarcando] = useState(false)
  const [aviso, setAviso] = useState('')

  const hoje = hojeEm(fuso, agora)
  const pedido = lugar.get('dia')
  const dia = diaValido(pedido) ? pedido : hoje
  const naSemana = lugar.get('visao') === 'semana'
  const dias = naSemana ? semanaDe(dia) : [dia]

  const agenda = useBusca(`${dias[0]}/${dias.at(-1)}`, () => carregar(dias[0], dias.at(-1)!))
  const { recarregar } = agenda

  // a recepção deixa a agenda aberta o dia todo, e os clientes marcam sozinhos enquanto isso
  useEffect(() => {
    function atualizar() {
      if (document.visibilityState !== 'visible') return
      setAgora(new Date())
      recarregar()
    }
    const relogio = setInterval(atualizar, ATUALIZAR_A_CADA)
    document.addEventListener('visibilitychange', atualizar)
    return () => {
      clearInterval(relogio)
      document.removeEventListener('visibilitychange', atualizar)
    }
  }, [recarregar])

  function ir(mudancas: Record<string, string>) {
    setLugar((atual) => ({ ...Object.fromEntries(atual), ...mudancas }), { replace: true })
    setAviso('')
  }

  function mudou(mensagem: string) {
    setAberto(null)
    setMarcando(false)
    setAviso(mensagem)
    recarregar()
  }

  const profissionais = agenda.dados?.profissionais ?? []
  const agendamentos = agenda.dados?.agendamentos ?? []
  const visiveis = profissionais
    .filter((p) => eu.papel !== 'PROFISSIONAL' || p.usuarioId === eu.id)
    // quem foi desativado ainda aparece quando tem alguém marcado, para ninguém ser esquecido
    .filter((p) => p.ativo || agendamentos.some((a) => a.profissionalId === p.id && a.status !== 'CANCELADO'))
  const escolhido = visiveis.find((p) => p.id === Number(lugar.get('profissional'))) ?? visiveis[0]
  const mostrados = naSemana ? visiveis.filter((p) => p === escolhido) : visiveis

  const colunas = mostrados.flatMap((p) => dias.map((d): Coluna => ({
    chave: `${p.id}/${d}`,
    titulo: naSemana ? escreverDia(d, { weekday: 'short', day: 'numeric' }).replace('.', '') : p.nome + (p.ativo ? '' : ' (desativado)'),
    dia: d,
    // pela equipe inteira, para o profissional ver a mesma cor que a recepção vê
    cor: corDoProfissional(profissionais, p.id),
    expedientes: agenda.dados?.expedientes.filter((e) => e.profissionalId === p.id && e.diaDaSemana === diaDaSemana(d)) ?? [],
    bloqueios: agenda.dados?.bloqueios.filter((b) => b.profissionalId === p.id && cruza(b, d, fuso)) ?? [],
    agendamentos: agendamentos.filter((a) => a.profissionalId === p.id && a.status !== 'CANCELADO' && hojeEm(fuso, new Date(a.inicio)) === d),
  })))
  const doPeriodo = agendamentos.filter((a) => mostrados.some((p) => p.id === a.profissionalId))
  const cancelados = doPeriodo.filter((a) => a.status === 'CANCELADO').length

  return (
    <div className="agenda">
      <div className="agenda-topo">
        <div>
          <h1>{naSemana ? escreverSemana(dias[0], dias[6]) : escreverDia(dia, { weekday: 'long', day: 'numeric', month: 'long' })}</h1>
          <p>{agenda.dados ? resumo(doPeriodo.length - cancelados, cancelados) : ' '}</p>
        </div>
        <button type="button" className="botao" onClick={() => setMarcando(true)}>Marcar horário</button>
      </div>

      <div className="agenda-navegacao">
        <Semana rotulo="Dia da agenda" dia={dia} hoje={hoje} aoTrocar={(d) => ir({ dia: d })} />
        <button type="button" className="botao-claro" disabled={dia === hoje} onClick={() => ir({ dia: hoje })}>Hoje</button>
        <input type="date" aria-label="Ir para a data" value={dia} onChange={(e) => e.target.value && ir({ dia: e.target.value })} />
        <div className="alternar" role="group" aria-label="Visão">
          <button type="button" aria-pressed={!naSemana} onClick={() => ir({ visao: 'dia' })}>Dia</button>
          <button type="button" aria-pressed={naSemana} onClick={() => ir({ visao: 'semana' })}>Semana</button>
        </div>
        {naSemana && eu.papel !== 'PROFISSIONAL' && escolhido && (
          <label className="agenda-de">
            Agenda de{' '}
            <select value={escolhido.id} onChange={(e) => ir({ profissional: e.target.value })}>
              {visiveis.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
            </select>
          </label>
        )}
      </div>

      <p className="aviso-feito" role="status">{aviso}</p>
      {agenda.erro && <p className="erro">{agenda.erro} <button type="button" className="botao-texto" onClick={recarregar}>Tentar de novo</button></p>}
      {agenda.carregando && <p className="aviso-calmo">Carregando a agenda…</p>}
      {agenda.dados && visiveis.length === 0 && eu.papel === 'ADMIN' && <PrimeirosPassos />}
      {agenda.dados && visiveis.length === 0 && eu.papel !== 'ADMIN' && (
        <p className="aviso-calmo">
          {eu.papel === 'PROFISSIONAL'
            ? 'Seu login ainda não está ligado a uma agenda. Peça à administração para fazer a ligação.'
            : 'Ainda não há profissionais cadastrados. Quem cadastra é a administração.'}
        </p>
      )}
      {colunas.length > 0 && (
        <Quadro rotulo={naSemana ? `Agenda da semana de ${escolhido.nome}` : 'Agenda do dia por profissional'}
          fuso={fuso} agora={agora} colunas={colunas} aoAbrir={setAberto} />
      )}

      {aberto && <DetalheDoAgendamento agendamento={aberto} aoFechar={() => setAberto(null)} aoMudar={mudou} />}
      {marcando && (
        <Janela titulo="Marcar horário" aoFechar={() => setMarcando(false)}>
          <Marcar diaInicial={dia} aoMarcar={(novo) => {
            ir({ dia: hojeEm(fuso, new Date(novo.inicio)) })
            mudou(`Horário de ${novo.clienteNome} marcado às ${hora(novo.inicio, fuso)} com ${novo.profissionalNome}.`)
          }} />
        </Janela>
      )}
    </div>
  )
}

function PrimeirosPassos() {
  return (
    <section className="primeiros-passos" aria-labelledby="primeiros-passos">
      <h2 id="primeiros-passos">Três passos para abrir a agenda</h2>
      <ol>
        <li><Link to="/servicos">Cadastre os serviços</Link>, com a duração e o preço de cada um.</li>
        <li><Link to="/equipe">Cadastre a equipe</Link> e marque quais serviços cada pessoa faz.</li>
        <li>Na ficha de cada profissional, defina o expediente. É dele que saem os horários livres.</li>
      </ol>
    </section>
  )
}

function Quadro({ rotulo, fuso, agora, colunas, aoAbrir }: {
  rotulo: string
  fuso: string
  agora: Date
  colunas: Coluna[]
  aoAbrir: (a: Agendamento) => void
}) {
  const extremos = colunas.flatMap((c) => [
    ...c.expedientes.flatMap((e) => [minutosDaHora(e.horaInicio), minutosDaHora(e.horaFim)]),
    ...c.agendamentos.flatMap((a) => [minutosNoDia(a.inicio, c.dia, fuso), minutosNoDia(a.fim, c.dia, fuso)]),
  ])
  const abre = extremos.length ? Math.floor(Math.min(...extremos) / 60) * 60 : 9 * 60
  const fecha = extremos.length ? Math.ceil(Math.max(...extremos) / 60) * 60 : 18 * 60
  const horas = Array.from({ length: (fecha - abre) / 60 + 1 }, (_, i) => abre + i * 60)

  /** Posição na coluna, sem passar das bordas (um bloqueio de férias atravessa dias). */
  function posicao(de: number, ate: number): CSSProperties {
    const topo = Math.max(de, abre)
    const base = Math.min(ate, fecha)
    return { top: (topo - abre) * PIXELS_POR_MINUTO, height: Math.max(0, base - topo) * PIXELS_POR_MINUTO }
  }

  return (
    <div className="quadro" tabIndex={0} role="region" aria-label={rotulo}>
      <div className="quadro-grade" style={{ '--colunas': colunas.length, '--hora': `${60 * PIXELS_POR_MINUTO}px` } as CSSProperties}>
        <div className="quadro-canto" />
        {colunas.map((c) => <h2 key={c.chave} className={`quadro-nome ${c.cor}`}>{c.titulo}</h2>)}

        <div className="quadro-horas" style={{ height: (fecha - abre) * PIXELS_POR_MINUTO }}>
          {horas.map((m) => (
            <span key={m} style={{ top: (m - abre) * PIXELS_POR_MINUTO }}>{String(m / 60).padStart(2, '0')}:00</span>
          ))}
        </div>
        {colunas.map(({ chave, cor, dia, expedientes, bloqueios, agendamentos }) => {
          const minutoAtual = minutosNoDia(agora, dia, fuso)
          return (
            <div key={chave} className={`quadro-coluna ${cor}`}>
              {expedientes.map((e) => (
                <div key={e.id} className="expediente" style={posicao(minutosDaHora(e.horaInicio), minutosDaHora(e.horaFim))} />
              ))}
              {expedientes.length === 0 && <p className="sem-expediente">Não atende neste dia</p>}
              {bloqueios.map((b) => (
                <div key={b.id} className="bloqueio" style={posicao(minutosNoDia(b.inicio, dia, fuso), minutosNoDia(b.fim, dia, fuso))}>
                  {b.motivo ?? 'Bloqueado'}
                </div>
              ))}
              {agendamentos.map((a) => {
                const [de, ate] = [minutosNoDia(a.inicio, dia, fuso), minutosNoDia(a.fim, dia, fuso)]
                return (
                  <button key={a.id} type="button" className="ficha" data-status={a.status} data-curta={ate - de < 30 || undefined}
                    onClick={() => aoAbrir(a)} style={posicao(de, ate)}>
                    <b>{a.clienteNome}</b>
                    <span>
                      {hora(a.inicio, fuso)} {a.servicoNome}
                      {a.status !== 'AGENDADO' && ` (${NOME_DO_STATUS[a.status].toLowerCase()})`}
                    </span>
                  </button>
                )
              })}
              {minutoAtual > abre && minutoAtual < fecha && <div className="agora" style={{ top: (minutoAtual - abre) * PIXELS_POR_MINUTO }} />}
            </div>
          )
        })}
      </div>
    </div>
  )
}

async function carregar(de: string, ate: string) {
  const [profissionais, agendamentos, fundo] = await Promise.all([
    api.todos<Profissional>('/profissionais'),
    api.todos<Agendamento>(`/agendamentos?de=${de}&ate=${ate}`),
    api.buscar<{ expedientes: DoProfissional<Expediente>[]; bloqueios: DoProfissional<Bloqueio>[] }>(`/agenda?de=${de}&ate=${ate}`),
  ])
  return { profissionais, agendamentos, ...fundo }
}

function cruza(bloqueio: Bloqueio, dia: string, fuso: string): boolean {
  return minutosNoDia(bloqueio.inicio, dia, fuso) < 1440 && minutosNoDia(bloqueio.fim, dia, fuso) > 0
}

/** "5 a 11 de janeiro" ou "29 de dezembro a 4 de janeiro" */
function escreverSemana(de: string, ate: string): string {
  const mesmoMes = de.slice(0, 7) === ate.slice(0, 7)
  return `${escreverDia(de, mesmoMes ? { day: 'numeric' } : { day: 'numeric', month: 'long' })} a ${escreverDia(ate, { day: 'numeric', month: 'long' })}`
}

function resumo(ativos: number, cancelados: number): string {
  if (ativos + cancelados === 0) return 'Nenhum horário marcado.'
  const marcados = `${ativos} ${ativos === 1 ? 'horário marcado' : 'horários marcados'}`
  return cancelados ? `${marcados}, ${cancelados} ${cancelados === 1 ? 'cancelado' : 'cancelados'}.` : `${marcados}.`
}
