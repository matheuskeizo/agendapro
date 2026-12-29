import { useState } from 'react'
import { api, ErroDaApi, mensagemDe, NOME_DO_STATUS, type Agendamento } from '../api'
import { dinheiro, escreverDia, hojeEm, hora } from '../datas'
import { useEu } from '../sessao'
import { EscolherHorario } from './EscolherHorario'
import { Janela } from './Janela'

interface Props {
  agendamento: Agendamento
  aoFechar: () => void
  aoMudar: (aviso: string) => void
}

export function DetalheDoAgendamento({ agendamento, aoFechar, aoMudar }: Props) {
  const eu = useEu()
  const fuso = eu.empresa.fusoHorario
  const [passo, setPasso] = useState<'ver' | 'cancelar' | 'remarcar'>('ver')
  const [inicio, setInicio] = useState<string | null>(null)
  const [versao, setVersao] = useState(0)
  const [enviando, setEnviando] = useState(false)
  const [erro, setErro] = useState('')

  const dia = hojeEm(fuso, new Date(agendamento.inicio))
  const [aberturaDaJanela] = useState(() => new Date())
  const jaComecou = new Date(agendamento.inicio) <= aberturaDaJanela
  const emAberto = agendamento.status === 'AGENDADO'

  async function agir(acao: string, aviso: string, corpo?: unknown) {
    setEnviando(true)
    setErro('')
    try {
      await api.enviar(`/agendamentos/${agendamento.id}/${acao}`, corpo)
      aoMudar(aviso)
    } catch (e) {
      setErro(mensagemDe(e))
      if (e instanceof ErroDaApi && e.codigo === 'HORARIO_OCUPADO') {
        setInicio(null)
        setVersao((v) => v + 1)
      }
      setEnviando(false)
    }
  }

  return (
    <Janela titulo={eu.papel === 'CLIENTE' ? agendamento.servicoNome : agendamento.clienteNome} aoFechar={aoFechar}>
      <dl className="detalhe">
        <div><dt>Quando</dt><dd>{escreverDia(dia, { weekday: 'long', day: 'numeric', month: 'long' })}, das {hora(agendamento.inicio, fuso)} às {hora(agendamento.fim, fuso)}</dd></div>
        <div><dt>Serviço</dt><dd>{agendamento.servicoNome}, {dinheiro(agendamento.preco)}</dd></div>
        <div><dt>Com</dt><dd>{agendamento.profissionalNome}</dd></div>
        <div><dt>Situação</dt><dd>{NOME_DO_STATUS[agendamento.status]}</dd></div>
      </dl>

      {passo === 'remarcar' && (
        <EscolherHorario profissionalId={agendamento.profissionalId} servicoId={agendamento.servicoId} diaInicial={dia}
          versao={versao} escolhido={inicio} aoEscolher={setInicio} />
      )}
      {erro && <p className="erro" role="alert">{erro}</p>}

      {emAberto && passo === 'ver' && (
        <div className="acoes">
          {jaComecou && eu.papel !== 'CLIENTE' && (
            <>
              <button type="button" className="botao" disabled={enviando} onClick={() => agir('concluir', 'Atendimento concluído.')}>Concluir</button>
              <button type="button" className="botao-claro" disabled={enviando} onClick={() => agir('faltou', 'Falta registrada.')}>Não compareceu</button>
            </>
          )}
          <button type="button" className="botao-claro" onClick={() => setPasso('remarcar')}>Remarcar</button>
          <button type="button" className="botao-perigo" onClick={() => setPasso('cancelar')}>Cancelar horário</button>
        </div>
      )}
      {passo === 'cancelar' && (
        <div className="acoes">
          <p>O horário volta a ficar livre para outra pessoa.</p>
          <button type="button" className="botao-perigo" disabled={enviando} onClick={() => agir('cancelar', 'Horário cancelado.')}>Cancelar horário</button>
          <button type="button" className="botao-claro" onClick={() => setPasso('ver')}>Manter</button>
        </div>
      )}
      {passo === 'remarcar' && (
        <div className="acoes">
          <button type="button" className="botao" disabled={enviando || !inicio} onClick={() => agir('remarcar', 'Horário remarcado.', { inicio })}>Remarcar</button>
          <button type="button" className="botao-claro" onClick={() => setPasso('ver')}>Voltar</button>
        </div>
      )}
    </Janela>
  )
}
