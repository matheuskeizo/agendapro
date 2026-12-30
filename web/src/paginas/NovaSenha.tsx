import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { api } from '../api'
import { Campo } from '../componentes/Campo'
import { Porta } from '../componentes/Porta'
import { useEnvio } from '../useEnvio'

/** Aberta pelo link do e-mail. O código vem depois do #, que o navegador não manda para nenhum servidor. */
export function NovaSenha() {
  const codigo = useLocation().hash.slice(1)
  const { erro, enviando, enviar } = useEnvio()
  const [criada, setCriada] = useState(false)

  function criar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    void enviar(async () => {
      if (campos.get('nova') !== campos.get('repetida')) throw new Error('As duas senhas não são iguais.')
      await api.enviar('/auth/nova-senha', { codigo, novaSenha: campos.get('nova') })
      setCriada(true)
    })
  }

  return (
    <Porta>
      <h1>Criar senha nova</h1>
      {criada && <p role="status">Senha criada. <Link to="/entrar">Entrar com a senha nova</Link></p>}
      {!criada && !codigo && <p>Este endereço está incompleto. Abra o link do e-mail de novo ou <Link to="/esqueci-a-senha">peça outro</Link>.</p>}
      {!criada && codigo && (
        <form onSubmit={criar}>
          <Campo rotulo="Senha nova" name="nova" type="password" required minLength={8} maxLength={72} autoComplete="new-password" ajuda="Pelo menos 8 caracteres" />
          <Campo rotulo="Repita a senha nova" name="repetida" type="password" required maxLength={72} autoComplete="new-password" />
          {erro && <p className="erro" role="alert">{erro}</p>}
          <button className="botao" disabled={enviando}>{enviando ? 'Criando…' : 'Criar senha'}</button>
        </form>
      )}
      {!criada && codigo && <p>O link venceu ou já foi usado? <Link to="/esqueci-a-senha">Pedir outro</Link></p>}
    </Porta>
  )
}
