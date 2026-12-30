import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { mensagemDe } from '../api'
import { Experimentar } from '../componentes/Experimentar'
import { Porta } from '../componentes/Porta'
import { useSessao } from '../sessao'

export function Entrar() {
  const { entrar } = useSessao()
  const demonstracao = import.meta.env.VITE_DEMONSTRACAO === 'true'
  const Titulo = demonstracao ? 'h2' : 'h1'
  const [erro, setErro] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    setEnviando(true)
    setErro('')
    try {
      await entrar(String(campos.get('empresa')), String(campos.get('email')), String(campos.get('senha')))
    } catch (e) {
      setErro(mensagemDe(e))
      setEnviando(false)
    }
  }

  return (
    <Porta>
      {demonstracao && <Experimentar />}
      <Titulo>Entrar na agenda</Titulo>
      <form onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="empresa">Código da empresa</label>
          <input id="empresa" name="empresa" required autoCapitalize="none" autoComplete="organization" placeholder="studio-aurora" />
        </div>
        <div className="campo">
          <label htmlFor="email">E-mail</label>
          <input id="email" name="email" type="email" required autoComplete="username" />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <input id="senha" name="senha" type="password" required autoComplete="current-password" />
        </div>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button className="botao" disabled={enviando}>{enviando ? 'Entrando…' : 'Entrar'}</button>
      </form>
      {!demonstracao && <p><Link to="/esqueci-a-senha">Esqueci a senha</Link></p>}
      <p>É cliente e ainda não tem conta? <Link to="/criar-conta">Criar conta</Link></p>
      <p>Quer usar no seu negócio? <Link to="/criar-empresa">Criar empresa</Link></p>
    </Porta>
  )
}
