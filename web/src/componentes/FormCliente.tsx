import type { FormEvent } from 'react'
import { api, type Cliente } from '../api'
import { useEnvio } from '../useEnvio'
import { Campo, Marcador } from './Campo'

interface Props {
  cliente?: Cliente
  nomeInicial?: string
  aoSalvar: (salvo: Cliente) => void
  aoCancelar?: () => void
}

export function FormCliente({ cliente, nomeInicial, aoSalvar, aoCancelar }: Props) {
  const { erro, enviando, enviar } = useEnvio()

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    const ficha = { nome: campos.get('nome'), telefone: campos.get('telefone'), email: campos.get('email') }
    void enviar(async () => aoSalvar(cliente
      ? await api.trocar<Cliente>(`/clientes/${cliente.id}`, { ...ficha, ativo: campos.has('ativo') })
      : await api.enviar<Cliente>('/clientes', ficha)))
  }

  const temLogin = !!cliente?.usuarioId
  return (
    <form className="formulario" onSubmit={salvar}>
      <Campo rotulo="Nome" name="nome" required maxLength={100} defaultValue={cliente?.nome ?? nomeInicial} />
      <Campo rotulo="Telefone com DDD" name="telefone" type="tel" required maxLength={20} defaultValue={cliente?.telefone} />
      <Campo rotulo="E-mail (opcional)" name="email" type="email" maxLength={150} defaultValue={cliente?.email ?? ''} readOnly={temLogin}
        ajuda={temLogin ? 'É o e-mail com que a pessoa entra no sistema, por isso não muda por aqui.' : 'Sem e-mail, a pessoa não recebe confirmação nem lembrete.'} />
      {cliente && (
        <Marcador rotulo="Cliente ativo" name="ativo" defaultChecked={cliente.ativo}
          ajuda="Desativado, não aparece ao marcar horário e não consegue mais entrar." />
      )}
      {erro && <p className="erro" role="alert">{erro}</p>}
      <div className="acoes">
        <button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Salvar cliente'}</button>
        {aoCancelar && <button type="button" className="botao-claro" onClick={aoCancelar}>Voltar</button>}
      </div>
    </form>
  )
}
