import { useState } from 'react'
import { api, ErroDaApi, mensagemDe } from '../api'
import { escreverDia, hojeEm, hora, semanaDe, somarDias } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

interface Props {
  profissionalId: number
  servicoId: number
  diaInicial?: string
  /** Muda quando a lista precisa ser buscada de novo, por exemplo depois de perder o horário para outra pessoa. */
  versao: number
  escolhido: string | null
  aoEscolher: (inicio: string | null) => void
}

export function EscolherHorario({ profissionalId, servicoId, diaInicial, versao, escolhido, aoEscolher }: Props) {
  const eu = useEu()
  const fuso = eu.empresa.fusoHorario
  const hoje = hojeEm(fuso)
  const [dia, setDia] = useState(diaInicial && diaInicial > hoje ? diaInicial : hoje)

  const caminho = `/profissionais/${profissionalId}/horarios-livres?servicoId=${servicoId}&dia=${dia}`
  const livres = useBusca(`${caminho}#${versao}`, () => api.buscar<{ inicios: string[] }>(caminho))

  function trocarDia(novo: string) {
    setDia(novo < hoje ? hoje : novo)
    aoEscolher(null)
  }

  return (
    <div className="escolher-horario">
      <div className="semana" role="group" aria-label="Dia">
        <button type="button" className="semana-passo" aria-label="Semana anterior"
          disabled={semanaDe(dia)[0] <= hoje} onClick={() => trocarDia(somarDias(dia, -7))}>‹</button>
        {semanaDe(dia).map((d) => (
          <button key={d} type="button" className="semana-dia" aria-pressed={d === dia} disabled={d < hoje}
            aria-label={escreverDia(d, { weekday: 'long', day: 'numeric', month: 'long' })} onClick={() => trocarDia(d)}>
            <span>{escreverDia(d, { weekday: 'short' }).replace('.', '')}</span>
            <b>{Number(d.slice(8))}</b>
          </button>
        ))}
        <button type="button" className="semana-passo" aria-label="Próxima semana"
          onClick={() => trocarDia(somarDias(dia, 7))}>›</button>
      </div>
      <p className="escolher-dia">{escreverDia(dia, { weekday: 'long', day: 'numeric', month: 'long' })}</p>

      <div aria-live="polite">
        {livres.carregando && <p className="aviso-calmo">Procurando horários…</p>}
        {livres.erro && <p className="erro">{livres.erro}</p>}
        {livres.dados?.inicios.length === 0 && (
          <p className="aviso-calmo">Nenhum horário livre neste dia. Tente outro.</p>
        )}
      </div>
      {eu.papel === 'CLIENTE' && livres.dados?.inicios.length === 0 && (
        <EntrarNaEspera key={caminho} profissionalId={profissionalId} servicoId={servicoId} dia={dia} />
      )}
      <div className="horas" role="group" aria-label="Horários livres">
        {livres.dados?.inicios.map((inicio) => (
          <button key={inicio} type="button" aria-pressed={inicio === escolhido} onClick={() => aoEscolher(inicio)}>
            {hora(inicio, fuso)}
          </button>
        ))}
      </div>
    </div>
  )
}

function EntrarNaEspera(pedido: { profissionalId: number; servicoId: number; dia: string }) {
  const [situacao, setSituacao] = useState<'fora' | 'enviando' | 'dentro'>('fora')
  const [erro, setErro] = useState('')

  async function entrar() {
    setSituacao('enviando')
    setErro('')
    try {
      await api.enviar('/espera', pedido)
      setSituacao('dentro')
    } catch (e) {
      const jaEstava = e instanceof ErroDaApi && e.codigo === 'JA_NA_ESPERA'
      setSituacao(jaEstava ? 'dentro' : 'fora')
      if (!jaEstava) setErro(mensagemDe(e))
    }
  }

  return (
    <div className="espera" aria-live="polite">
      {situacao === 'dentro'
        ? <p className="aviso-feito">Você está na lista de espera. Se abrir um horário, avisamos por e-mail.</p>
        : (
          <button type="button" className="botao-claro" disabled={situacao === 'enviando'} onClick={entrar}>
            Avise-me se abrir um horário
          </button>
        )}
      {erro && <p className="erro" role="alert">{erro}</p>}
    </div>
  )
}
