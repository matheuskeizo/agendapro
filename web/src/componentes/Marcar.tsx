import { useState } from 'react'
import { api, ErroDaApi, mensagemDe, type Agendamento, type Profissional, type Servico } from '../api'
import { dinheiro, duracao } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'
import { EscolherHorario } from './EscolherHorario'
import { FormCliente } from './FormCliente'

interface Nome {
  id: number
  nome: string
}

interface Props {
  servicoInicial?: number
  profissionalInicial?: number
  diaInicial?: string
  aoMarcar: (marcado: Agendamento) => void
}

/** O mesmo caminho para todos: serviço, profissional, horário. A equipe também diz para quem. */
export function Marcar({ servicoInicial, profissionalInicial, diaInicial, aoMarcar }: Props) {
  const eu = useEu()
  const ehEquipe = eu.papel !== 'CLIENTE'
  const cadastros = useBusca('cadastros', async () => {
    const [servicos, profissionais] = await Promise.all([
      api.todos<Servico>('/servicos?ativo=true'),
      api.todos<Profissional>('/profissionais?ativo=true'),
    ])
    // o profissional só marca na própria agenda
    const visiveis = eu.papel === 'PROFISSIONAL' ? profissionais.filter((p) => p.usuarioId === eu.id) : profissionais
    return { servicos: servicos.filter((s) => visiveis.some((p) => p.servicoIds.includes(s.id))), profissionais: visiveis }
  })

  const [servicoId, setServicoId] = useState<number | null>(servicoInicial || null)
  const [profissionalId, setProfissionalId] = useState<number | null>(profissionalInicial || null)
  const [cliente, setCliente] = useState<Nome | null>(null)
  const [inicio, setInicio] = useState<string | null>(null)
  const [versao, setVersao] = useState(0)
  const [enviando, setEnviando] = useState(false)
  const [erro, setErro] = useState('')

  if (cadastros.erro) return <p className="erro">{cadastros.erro}</p>
  if (!cadastros.dados) return <p className="aviso-calmo">Carregando serviços…</p>

  const { servicos, profissionais } = cadastros.dados
  const quemFaz = profissionais.filter((p) => servicoId !== null && p.servicoIds.includes(servicoId))

  function escolherServico(id: number) {
    const fazem = profissionais.filter((p) => p.servicoIds.includes(id))
    setServicoId(id)
    setProfissionalId(fazem.length === 1 ? fazem[0].id : null)
    setInicio(null)
  }

  async function confirmar() {
    setEnviando(true)
    setErro('')
    try {
      aoMarcar(await api.enviar<Agendamento>('/agendamentos', {
        profissionalId, servicoId, inicio, clienteId: cliente?.id ?? null,
      }))
    } catch (e) {
      if (e instanceof ErroDaApi && e.codigo === 'HORARIO_OCUPADO') {
        setErro('Alguém marcou esse horário primeiro. A lista já foi atualizada: escolha outro.')
        setInicio(null)
        setVersao((v) => v + 1)
      } else {
        setErro(mensagemDe(e))
      }
      setEnviando(false)
    }
  }

  if (servicos.length === 0) {
    return <p className="aviso-calmo">Ainda não há serviços com profissional disponível para marcar.</p>
  }

  return (
    <div className="marcar">
      {ehEquipe && <EscolherCliente escolhido={cliente} podeCadastrar={eu.papel !== 'PROFISSIONAL'} aoEscolher={setCliente} />}

      <fieldset>
        <legend>Serviço</legend>
        <div className="opcoes">
          {servicos.map((s) => (
            <label key={s.id} className="opcao">
              <input type="radio" name="servico" checked={s.id === servicoId} onChange={() => escolherServico(s.id)} />
              <span>{s.nome}</span>
              <small>{duracao(s.duracaoMinutos)}, {dinheiro(s.preco)}</small>
            </label>
          ))}
        </div>
      </fieldset>

      {quemFaz.length > 0 && (
        <fieldset>
          <legend>Com quem</legend>
          <div className="opcoes">
            {quemFaz.map((p) => (
              <label key={p.id} className="opcao">
                <input type="radio" name="profissional" checked={p.id === profissionalId}
                  onChange={() => { setProfissionalId(p.id); setInicio(null) }} />
                <span>{p.nome}</span>
              </label>
            ))}
          </div>
        </fieldset>
      )}

      {servicoId !== null && quemFaz.some((p) => p.id === profissionalId) && profissionalId !== null && (
        <fieldset>
          <legend>Quando</legend>
          <EscolherHorario profissionalId={profissionalId} servicoId={servicoId} diaInicial={diaInicial}
            versao={versao} escolhido={inicio} aoEscolher={setInicio} />
        </fieldset>
      )}

      {erro && <p className="erro" role="alert">{erro}</p>}
      <button type="button" className="botao" onClick={confirmar}
        disabled={enviando || !inicio || (ehEquipe && !cliente)}>
        {enviando ? 'Marcando…' : 'Marcar horário'}
      </button>
    </div>
  )
}

function EscolherCliente({ escolhido, podeCadastrar, aoEscolher }: {
  escolhido: Nome | null
  podeCadastrar: boolean
  aoEscolher: (c: Nome | null) => void
}) {
  const [texto, setTexto] = useState('')
  const [cadastrando, setCadastrando] = useState(false)
  const busca = texto.trim()
  const nomes = useBusca(busca.length < 2 ? null : busca, () =>
    api.buscar<Nome[]>(`/clientes/nomes?busca=${encodeURIComponent(busca)}`), 250)

  if (escolhido) {
    return (
      <div className="cliente-escolhido">
        <span>Cliente: <b>{escolhido.nome}</b></span>
        <button type="button" className="botao-texto" onClick={() => aoEscolher(null)}>Trocar cliente</button>
      </div>
    )
  }
  if (cadastrando) {
    return (
      <FormCliente nomeInicial={busca} aoCancelar={() => setCadastrando(false)}
        aoSalvar={(novo) => { setCadastrando(false); aoEscolher(novo) }} />
    )
  }
  return (
    <div className="campo">
      <label htmlFor="busca-cliente">Cliente</label>
      <input id="busca-cliente" type="search" autoComplete="off" placeholder="Digite o nome" value={texto}
        onChange={(e) => setTexto(e.target.value)} />
      {nomes.erro && <p className="erro">{nomes.erro}</p>}
      {nomes.dados?.length === 0 && <p className="aviso-calmo">Nenhum cliente com esse nome.</p>}
      {!!nomes.dados?.length && (
        <ul className="resultados">
          {nomes.dados.map((c) => (
            <li key={c.id}><button type="button" onClick={() => aoEscolher(c)}>{c.nome}</button></li>
          ))}
        </ul>
      )}
      {podeCadastrar && nomes.dados && (
        <button type="button" className="botao-texto" onClick={() => setCadastrando(true)}>Cadastrar cliente novo</button>
      )}
    </div>
  )
}
