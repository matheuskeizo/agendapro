import { useState, type FormEvent } from 'react'
import { api, type Servico } from '../api'
import { Campo, Marcador } from '../componentes/Campo'
import { Janela } from '../componentes/Janela'
import { dinheiro, duracao } from '../datas'
import { useBusca } from '../useBusca'
import { useEnvio } from '../useEnvio'

export function Servicos() {
  const servicos = useBusca('servicos', () => api.todos<Servico>('/servicos'))
  const [aberto, setAberto] = useState<Servico | 'novo' | null>(null)
  const [aviso, setAviso] = useState('')

  return (
    <div className="cadastro">
      <div className="cadastro-topo">
        <h1>Serviços</h1>
        <button type="button" className="botao" onClick={() => setAberto('novo')}>Novo serviço</button>
      </div>
      <p className="aviso-feito" role="status">{aviso}</p>
      {servicos.erro && <p className="erro">{servicos.erro} <button type="button" className="botao-texto" onClick={servicos.recarregar}>Tentar de novo</button></p>}
      {servicos.carregando && <p className="aviso-calmo">Carregando os serviços…</p>}
      {servicos.dados?.length === 0 && <p className="aviso-calmo">Nenhum serviço ainda. Comece pelo que o cliente mais pede.</p>}
      <ul className="linhas">
        {servicos.dados?.map((s) => (
          <li key={s.id}>
            <button type="button" className="linha-botao" onClick={() => setAberto(s)}>
              <span className="linha-texto"><b>{s.nome}</b><span>{duracao(s.duracaoMinutos)}</span></span>
              {!s.ativo && <span className="etiqueta">Desativado</span>}
              <span className="linha-valor">{dinheiro(s.preco)}</span>
            </button>
          </li>
        ))}
      </ul>

      {aberto && (
        <Janela titulo={aberto === 'novo' ? 'Novo serviço' : aberto.nome} aoFechar={() => setAberto(null)}>
          <FormServico servico={aberto === 'novo' ? undefined : aberto} aoSalvar={(nome) => {
            setAberto(null)
            setAviso(`${nome} salvo.`)
            servicos.recarregar()
          }} />
        </Janela>
      )}
    </div>
  )
}

function FormServico({ servico, aoSalvar }: { servico?: Servico; aoSalvar: (nome: string) => void }) {
  const { erro, enviando, enviar } = useEnvio()

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    const dados = { nome: String(campos.get('nome')), duracaoMinutos: Number(campos.get('duracao')), preco: Number(campos.get('preco')) }
    void enviar(async () => {
      if (servico) await api.trocar(`/servicos/${servico.id}`, { ...dados, ativo: campos.has('ativo') })
      else await api.enviar('/servicos', dados)
      aoSalvar(dados.nome)
    })
  }

  return (
    <form className="formulario" onSubmit={salvar}>
      <Campo rotulo="Nome" name="nome" required maxLength={100} defaultValue={servico?.nome} />
      <div className="lado-a-lado">
        <Campo rotulo="Duração em minutos" name="duracao" type="number" required min={5} max={720} defaultValue={servico?.duracaoMinutos} />
        <Campo rotulo="Preço em reais" name="preco" type="number" required min={0} max={99999999} step="0.01" defaultValue={servico?.preco} />
      </div>
      {servico && (
        <>
          <p className="aviso-calmo">Preço e duração novos valem para as próximas marcações. As que já existem não mudam.</p>
          <Marcador rotulo="Aceitar novas marcações" name="ativo" defaultChecked={servico.ativo} />
        </>
      )}
      {erro && <p className="erro" role="alert">{erro}</p>}
      <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Salvar serviço'}</button></div>
    </form>
  )
}
