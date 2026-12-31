import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, mensagemDe } from '../api'
import { Porta } from '../componentes/Porta'
import { useSessao } from '../sessao'

export function CriarConta() {
  const { entrar } = useSessao()
  // o link que o salão manda já traz o código
  const [pedido] = useSearchParams()
  const empresa = pedido.get('empresa') ?? ''
  const [erro, setErro] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = Object.fromEntries(new FormData(evento.currentTarget)) as Record<string, string>
    setEnviando(true)
    setErro('')
    try {
      await api.enviar('/auth/cadastro', campos)
      await entrar(campos.codigoEmpresa, campos.email, campos.senha)
    } catch (e) {
      setErro(mensagemDe(e))
      setEnviando(false)
    }
  }

  return (
    <Porta>
      <h1>Criar conta de cliente</h1>
      <form onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="codigoEmpresa">Código da empresa</label>
          <input id="codigoEmpresa" name="codigoEmpresa" required defaultValue={empresa} autoCapitalize="none" aria-describedby="ajuda-codigo" />
          <small id="ajuda-codigo">O salão informa. Exemplo: studio-aurora</small>
        </div>
        <div className="campo">
          <label htmlFor="nome">Nome</label>
          <input id="nome" name="nome" required maxLength={100} autoComplete="name" />
        </div>
        <div className="campo">
          <label htmlFor="telefone">Telefone com DDD</label>
          <input id="telefone" name="telefone" type="tel" required maxLength={20} autoComplete="tel-national" />
        </div>
        <div className="campo">
          <label htmlFor="email">E-mail</label>
          <input id="email" name="email" type="email" required autoComplete="username" />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <input id="senha" name="senha" type="password" required minLength={8} autoComplete="new-password" aria-describedby="ajuda-senha" />
          <small id="ajuda-senha">Pelo menos 8 caracteres</small>
        </div>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button className="botao" disabled={enviando}>{enviando ? 'Criando…' : 'Criar conta'}</button>
      </form>
      <p>Já tem conta? <Link to={`/entrar${empresa && `?empresa=${encodeURIComponent(empresa)}`}`}>Entrar</Link></p>
    </Porta>
  )
}
