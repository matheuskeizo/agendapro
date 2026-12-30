import { useState, type CSSProperties } from 'react'
import { Link } from 'react-router'
import { api, corDoProfissional, NOME_DO_STATUS, type Agendamento, type Bloqueio, type Expediente, type Pagina, type Profissional } from '../api'
import { DetalheDoAgendamento } from '../componentes/DetalheDoAgendamento'
import { Janela } from '../componentes/Janela'
import { Marcar } from '../componentes/Marcar'
import { diaDaSemana, escreverDia, hojeEm, hora, minutosDaHora, minutosNoDia, semanaDe, somarDias } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

const PIXELS_POR_MINUTO = 1.7

interface Coluna {
  profissional: Profissional
  cor: string
  expedientes: Expediente[]
  bloqueios: Bloqueio[]
}

export function Agenda() {
  const eu = useEu()
  const fuso = eu.empresa.fusoHorario
  const hoje = hojeEm(fuso)
  const [dia, setDia] = useState(hoje)
  const [aberto, setAberto] = useState<Agendamento | null>(null)
  const [marcando, setMarcando] = useState(false)
  const [aviso, setAviso] = useState('')

  const agenda = useBusca(dia, () => carregarDia(dia, eu.papel === 'PROFISSIONAL' ? eu.id : null))

  function trocarDia(novo: string) {
    if (!novo) return
    setDia(novo)
    setAviso('')
  }

  function mudou(mensagem: string) {
    setAberto(null)
    setMarcando(false)
    setAviso(mensagem)
    agenda.recarregar()
  }

  const ativos = agenda.dados?.agendamentos.filter((a) => a.status !== 'CANCELADO') ?? []

  return (
    <div className="agenda">
      <div className="agenda-topo">
        <div>
          <h1>{escreverDia(dia, { weekday: 'long', day: 'numeric', month: 'long' })}</h1>
          <p>{agenda.dados ? resumo(ativos.length, agenda.dados.agendamentos.length - ativos.length) : ' '}</p>
        </div>
        <button type="button" className="botao" onClick={() => setMarcando(true)}>Marcar horário</button>
      </div>

      <div className="agenda-navegacao">
        <div className="semana" role="group" aria-label="Dia da agenda">
          <button type="button" className="semana-passo" aria-label="Semana anterior" onClick={() => trocarDia(somarDias(dia, -7))}>‹</button>
          {semanaDe(dia).map((d) => (
            <button key={d} type="button" className="semana-dia" aria-pressed={d === dia} data-hoje={d === hoje || undefined}
              aria-label={escreverDia(d, { weekday: 'long', day: 'numeric', month: 'long' })} onClick={() => trocarDia(d)}>
              <span>{escreverDia(d, { weekday: 'short' }).replace('.', '')}</span>
              <b>{Number(d.slice(8))}</b>
            </button>
          ))}
          <button type="button" className="semana-passo" aria-label="Próxima semana" onClick={() => trocarDia(somarDias(dia, 7))}>›</button>
        </div>
        <button type="button" className="botao-claro" disabled={dia === hoje} onClick={() => trocarDia(hoje)}>Hoje</button>
        <input type="date" aria-label="Ir para a data" value={dia} onChange={(e) => trocarDia(e.target.value)} />
      </div>

      <p className="aviso-feito" role="status">{aviso}</p>
      {agenda.erro && <p className="erro">{agenda.erro} <button type="button" className="botao-texto" onClick={agenda.recarregar}>Tentar de novo</button></p>}
      {agenda.carregando && <p className="aviso-calmo">Carregando a agenda…</p>}
      {agenda.dados?.colunas.length === 0 && eu.papel === 'ADMIN' && <PrimeirosPassos />}
      {agenda.dados?.colunas.length === 0 && eu.papel !== 'ADMIN' && (
        <p className="aviso-calmo">
          {eu.papel === 'PROFISSIONAL'
            ? 'Seu login ainda não está ligado a uma agenda. Peça à administração para fazer a ligação.'
            : 'Ainda não há profissionais cadastrados. Quem cadastra é a administração.'}
        </p>
      )}
      {!!agenda.dados?.colunas.length && (
        <Quadro dia={dia} fuso={fuso} colunas={agenda.dados.colunas} agendamentos={ativos} aoAbrir={setAberto} />
      )}

      {aberto && <DetalheDoAgendamento agendamento={aberto} aoFechar={() => setAberto(null)} aoMudar={mudou} />}
      {marcando && (
        <Janela titulo="Marcar horário" aoFechar={() => setMarcando(false)}>
          <Marcar diaInicial={dia} aoMarcar={(novo) => {
            setDia(hojeEm(fuso, new Date(novo.inicio)))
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

function Quadro({ dia, fuso, colunas, agendamentos, aoAbrir }: {
  dia: string
  fuso: string
  colunas: Coluna[]
  agendamentos: Agendamento[]
  aoAbrir: (a: Agendamento) => void
}) {
  const extremos = [
    ...colunas.flatMap((c) => c.expedientes.flatMap((e) => [minutosDaHora(e.horaInicio), minutosDaHora(e.horaFim)])),
    ...agendamentos.flatMap((a) => [minutosNoDia(a.inicio, dia, fuso), minutosNoDia(a.fim, dia, fuso)]),
  ]
  const abre = extremos.length ? Math.floor(Math.min(...extremos) / 60) * 60 : 9 * 60
  const fecha = extremos.length ? Math.ceil(Math.max(...extremos) / 60) * 60 : 18 * 60
  const horas = Array.from({ length: (fecha - abre) / 60 + 1 }, (_, i) => abre + i * 60)
  const [abertoEm] = useState(() => new Date())
  const agora = minutosNoDia(abertoEm, dia, fuso)

  /** Posição na coluna, sem passar das bordas (um bloqueio de férias atravessa dias). */
  function posicao(de: number, ate: number): CSSProperties {
    const topo = Math.max(de, abre)
    const base = Math.min(ate, fecha)
    return { top: (topo - abre) * PIXELS_POR_MINUTO, height: Math.max(0, base - topo) * PIXELS_POR_MINUTO }
  }

  return (
    <div className="quadro" tabIndex={0} role="region" aria-label="Agenda do dia por profissional">
      <div className="quadro-grade" style={{ '--colunas': colunas.length, '--hora': `${60 * PIXELS_POR_MINUTO}px` } as CSSProperties}>
        <div className="quadro-canto" />
        {colunas.map(({ profissional, cor }) => (
          <h2 key={profissional.id} className={`quadro-nome ${cor}`}>{profissional.nome}{!profissional.ativo && ' (desativado)'}</h2>
        ))}

        <div className="quadro-horas" style={{ height: (fecha - abre) * PIXELS_POR_MINUTO }}>
          {horas.map((m) => (
            <span key={m} style={{ top: (m - abre) * PIXELS_POR_MINUTO }}>{String(m / 60).padStart(2, '0')}:00</span>
          ))}
        </div>
        {colunas.map(({ profissional, cor, expedientes, bloqueios }) => (
          <div key={profissional.id} className={`quadro-coluna ${cor}`}>
            {expedientes.map((e) => (
              <div key={e.id} className="expediente" style={posicao(minutosDaHora(e.horaInicio), minutosDaHora(e.horaFim))} />
            ))}
            {expedientes.length === 0 && <p className="sem-expediente">Não atende neste dia</p>}
            {bloqueios.map((b) => (
              <div key={b.id} className="bloqueio" style={posicao(minutosNoDia(b.inicio, dia, fuso), minutosNoDia(b.fim, dia, fuso))}>
                {b.motivo ?? 'Bloqueado'}
              </div>
            ))}
            {agendamentos.filter((a) => a.profissionalId === profissional.id).map((a) => (
              <button key={a.id} type="button" className="ficha" data-status={a.status} onClick={() => aoAbrir(a)}
                style={posicao(minutosNoDia(a.inicio, dia, fuso), minutosNoDia(a.fim, dia, fuso))}>
                <b>{a.clienteNome}</b>
                <span>
                  {hora(a.inicio, fuso)} {a.servicoNome}
                  {a.status !== 'AGENDADO' && ` (${NOME_DO_STATUS[a.status].toLowerCase()})`}
                </span>
              </button>
            ))}
            {agora > abre && agora < fecha && <div className="agora" style={{ top: (agora - abre) * PIXELS_POR_MINUTO }} />}
          </div>
        ))}
      </div>
    </div>
  )
}

/** usuarioId preenchido: é um profissional, que só enxerga a própria coluna. */
async function carregarDia(dia: string, usuarioId: number | null) {
  const [profissionais, agendamentos] = await Promise.all([
    api.todos<Profissional>('/profissionais'),
    api.todos<Agendamento>(`/agendamentos?de=${dia}&ate=${dia}`),
  ])
  const visiveis = profissionais
    .filter((p) => usuarioId === null || p.usuarioId === usuarioId)
    // quem foi desativado ainda aparece no dia em que tem alguém marcado, para ninguém ser esquecido
    .filter((p) => p.ativo || agendamentos.some((a) => a.profissionalId === p.id && a.status !== 'CANCELADO'))
  if (visiveis.length === 0) return { colunas: [], agendamentos: [] }

  // um dia de folga para cada lado cobre qualquer fuso; o quadro corta o que ficar fora
  const periodo = `de=${somarDias(dia, -1)}T00:00:00Z&ate=${somarDias(dia, 2)}T00:00:00Z`
  const colunas = await Promise.all(visiveis.map(async (profissional): Promise<Coluna> => {
      const [expedientes, bloqueios] = await Promise.all([
        api.todos<Expediente>(`/profissionais/${profissional.id}/horarios`),
        api.buscar<Pagina<Bloqueio>>(`/profissionais/${profissional.id}/bloqueios?${periodo}&tamanho=100`),
      ])
      return {
        profissional,
        // pela equipe inteira, para o profissional ver a mesma cor que a recepção vê
        cor: corDoProfissional(profissionais, profissional.id),
        expedientes: expedientes.filter((e) => e.diaDaSemana === diaDaSemana(dia)),
        bloqueios: bloqueios.conteudo,
      }
    }))
  return { colunas, agendamentos }
}

function resumo(ativos: number, cancelados: number): string {
  if (ativos + cancelados === 0) return 'Nenhum horário marcado.'
  const marcados = `${ativos} ${ativos === 1 ? 'horário marcado' : 'horários marcados'}`
  return cancelados ? `${marcados}, ${cancelados} ${cancelados === 1 ? 'cancelado' : 'cancelados'}.` : `${marcados}.`
}
