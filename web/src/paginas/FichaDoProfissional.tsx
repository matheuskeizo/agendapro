import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { api, corDoProfissional, type Profissional, type Servico, type Usuario } from '../api'
import { BotaoDeAcesso } from '../componentes/BotaoDeAcesso'
import { Campo, Marcador } from '../componentes/Campo'
import { Expediente } from '../componentes/Expediente'
import { Folgas } from '../componentes/Folgas'
import { Secao } from '../componentes/Secao'
import { dinheiro, duracao } from '../datas'
import { useBusca } from '../useBusca'
import { useEnvio } from '../useEnvio'
import { CamposDeLogin } from './Equipe'

export function FichaDoProfissional() {
  const id = Number(useParams().id)
  const [aviso, setAviso] = useState('')
  const ficha = useBusca('ficha', async () => {
    const [equipe, servicos, logins] = await Promise.all([
      api.todos<Profissional>('/profissionais'),
      api.todos<Servico>('/servicos'),
      api.todos<Usuario>('/usuarios?papel=PROFISSIONAL'),
    ])
    return { equipe, servicos, logins }
  })
  const profissional = ficha.dados?.equipe.find((p) => p.id === id)

  function salvou(mensagem: string) {
    setAviso(mensagem)
    ficha.recarregar()
  }

  if (ficha.erro) return <div className="cadastro"><p className="erro">{ficha.erro}</p></div>
  if (!ficha.dados) return <p className="aguarde">Carregando a ficha…</p>
  if (!profissional) return <div className="cadastro"><h1>Profissional não encontrado</h1><Link to="/equipe">Voltar para a equipe</Link></div>

  const { equipe, servicos, logins } = ficha.dados
  const ligados = new Set(equipe.map((p) => p.usuarioId))
  return (
    <div className="cadastro">
      <div>
        <Link to="/equipe">Voltar para a equipe</Link>
        <h1>{profissional.nome}</h1>
      </div>
      <p className="aviso-feito" role="status">{aviso}</p>
      <Dados profissional={profissional} aoSalvar={salvou} />
      <ServicosQueFaz profissional={profissional} servicos={servicos} aoSalvar={salvou} />
      <Expediente profissionalId={id} cor={corDoProfissional(equipe, id)} />
      <Folgas profissionalId={id} />
      <Login profissional={profissional} login={logins.find((u) => u.id === profissional.usuarioId)}
        livres={logins.filter((u) => !ligados.has(u.id))} aoSalvar={salvou} />
    </div>
  )
}

interface Parte {
  profissional: Profissional
  aoSalvar: (mensagem: string) => void
}

function Dados({ profissional, aoSalvar }: Parte) {
  const { erro, enviando, enviar } = useEnvio()

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    void enviar(async () => {
      // sem o usuarioId, a API entende que é para desfazer a ligação com o login
      await api.trocar(`/profissionais/${profissional.id}`, {
        nome: campos.get('nome'), usuarioId: profissional.usuarioId, ativo: campos.has('ativo'),
      })
      aoSalvar('Dados salvos.')
    })
  }

  return (
    <Secao titulo="Dados">
      <form className="formulario" onSubmit={salvar}>
        <Campo rotulo="Nome" name="nome" required maxLength={100} defaultValue={profissional.nome} />
        <Marcador rotulo="Aceitar novas marcações" name="ativo" defaultChecked={profissional.ativo}
          ajuda="Desmarque quando a pessoa sair da equipe. O que já está marcado continua na agenda, e o login é tirado mais abaixo." />
        {erro && <p className="erro" role="alert">{erro}</p>}
        <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Salvar dados'}</button></div>
      </form>
    </Secao>
  )
}

function ServicosQueFaz({ profissional, servicos, aoSalvar }: Parte & { servicos: Servico[] }) {
  const { erro, enviando, enviar } = useEnvio()

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const servicoIds = new FormData(evento.currentTarget).getAll('servico').map(Number)
    void enviar(async () => {
      await api.trocar(`/profissionais/${profissional.id}/servicos`, { servicoIds })
      aoSalvar('Serviços salvos.')
    })
  }

  return (
    <Secao titulo="Serviços que faz">
      {servicos.length === 0 ? (
        <p className="aviso-calmo">Ainda não há serviços. <Link to="/servicos">Cadastre o primeiro</Link>.</p>
      ) : (
        <form className="formulario" onSubmit={salvar}>
          <div className="opcoes">
            {servicos.map((s) => (
              <label key={s.id} className="opcao">
                <input type="checkbox" name="servico" value={s.id} defaultChecked={profissional.servicoIds.includes(s.id)} />
                <span>{s.nome}</span>
                <small>{duracao(s.duracaoMinutos)}, {dinheiro(s.preco)}{!s.ativo && ' (desativado)'}</small>
              </label>
            ))}
          </div>
          {erro && <p className="erro" role="alert">{erro}</p>}
          <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Salvar serviços'}</button></div>
        </form>
      )}
    </Secao>
  )
}

function Login({ profissional, login, livres, aoSalvar }: Parte & { login?: Usuario; livres: Usuario[] }) {
  const { erro, enviando, enviar } = useEnvio()
  const ligar = (usuarioId: number) => api.trocar(`/profissionais/${profissional.id}`, { nome: profissional.nome, usuarioId })

  function criar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = Object.fromEntries(new FormData(evento.currentTarget))
    void enviar(async () => {
      const { id } = await api.enviar<Usuario>('/usuarios', { nome: profissional.nome, ...campos, papel: 'PROFISSIONAL' })
      await ligar(id)
      aoSalvar('Login criado.')
    })
  }

  return (
    <Secao titulo="Login">
      {profissional.usuarioId !== null ? (
        <>
          <p>{login?.email}{login?.ativo === false && ' (sem acesso)'}</p>
          <p className="aviso-calmo">Vê a própria agenda e cuida do próprio expediente. Quem perde o acesso é desconectado na hora, mesmo com o sistema aberto.</p>
          {login && <div><BotaoDeAcesso usuario={login} aoMudar={() => aoSalvar('Acesso atualizado.')} /></div>}
        </>
      ) : (
        <>
          <p className="aviso-calmo">Opcional. Com login, a pessoa vê a própria agenda e cuida do próprio expediente.</p>
          {livres.map((u) => (
            <div key={u.id}>
              <button type="button" className="botao-claro" disabled={enviando}
                onClick={() => enviar(async () => { await ligar(u.id); aoSalvar('Login ligado.') })}>
                Usar o login {u.email}
              </button>
            </div>
          ))}
          <form className="formulario" onSubmit={criar}>
            <CamposDeLogin />
            <div><button className="botao" disabled={enviando}>{enviando ? 'Criando…' : 'Criar login'}</button></div>
          </form>
        </>
      )}
      {erro && <p className="erro" role="alert">{erro}</p>}
    </Secao>
  )
}
