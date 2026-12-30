import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { api } from '../api'
import { Campo } from '../componentes/Campo'
import { Porta } from '../componentes/Porta'
import { useSessao } from '../sessao'
import { useEnvio } from '../useEnvio'

const FUSOS = [
  ['America/Sao_Paulo', 'Horário de Brasília'],
  ['America/Manaus', 'Amazonas, Rondônia e Roraima'],
  ['America/Cuiaba', 'Mato Grosso e Mato Grosso do Sul'],
  ['America/Rio_Branco', 'Acre'],
  ['America/Noronha', 'Fernando de Noronha'],
]

export function CriarEmpresa() {
  const { entrar } = useSessao()
  const { erro, enviando, enviar } = useEnvio()
  const [codigo, setCodigo] = useState('')
  const [codigoMexido, setCodigoMexido] = useState(false)

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = Object.fromEntries(new FormData(evento.currentTarget)) as Record<string, string>
    void enviar(async () => {
      await api.enviar('/empresas', campos)
      await entrar(campos.codigo, campos.email, campos.senha)
    })
  }

  return (
    <Porta>
      <h1>Criar empresa</h1>
      <form onSubmit={salvar}>
        <Campo rotulo="Nome da empresa" name="nomeEmpresa" required maxLength={100} autoComplete="organization"
          onChange={(e) => { if (!codigoMexido) setCodigo(codigoDe(e.target.value)) }} />
        <Campo rotulo="Código da empresa" name="codigo" required minLength={3} maxLength={30} autoCapitalize="none"
          pattern="[a-z0-9]+(-[a-z0-9]+)*" title="Só letras minúsculas sem acento, números e hífens" value={codigo}
          onChange={(e) => { setCodigo(e.target.value); setCodigoMexido(true) }}
          ajuda="Equipe e clientes digitam este código para entrar. Não dá para mudar depois." />
        <div className="campo">
          <label htmlFor="fuso">Fuso horário</label>
          <select id="fuso" name="fusoHorario" defaultValue="America/Sao_Paulo">
            {FUSOS.map(([id, nome]) => <option key={id} value={id}>{nome}</option>)}
          </select>
        </div>
        <Campo rotulo="Seu nome" name="nomeAdmin" required maxLength={100} autoComplete="name" />
        <Campo rotulo="E-mail" name="email" type="email" required maxLength={150} autoComplete="username" />
        <Campo rotulo="Senha" name="senha" type="password" required minLength={8} maxLength={72} autoComplete="new-password" ajuda="Pelo menos 8 caracteres" />
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button className="botao" disabled={enviando}>{enviando ? 'Criando…' : 'Criar empresa'}</button>
      </form>
      <p>Já tem conta? <Link to="/entrar">Entrar</Link></p>
    </Porta>
  )
}

/** "Salão da Zoé & Cia" vira "salao-da-zoe-cia". */
function codigoDe(nome: string): string {
  return nome.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
    .replace(/[^a-z0-9]+/g, '-').slice(0, 30).replace(/^-|-$/g, '')
}
