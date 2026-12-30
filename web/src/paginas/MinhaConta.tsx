import { useState, type FormEvent } from 'react'
import { api, guardaDoToken } from '../api'
import { Campo } from '../componentes/Campo'
import { Secao } from '../componentes/Secao'
import { useEu } from '../sessao'
import { useEnvio } from '../useEnvio'

export function MinhaConta() {
  const eu = useEu()
  const { erro, enviando, enviar } = useEnvio()
  const [aviso, setAviso] = useState('')

  function trocar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const formulario = evento.currentTarget
    const campos = new FormData(formulario)
    setAviso('')
    void enviar(async () => {
      if (campos.get('nova') !== campos.get('repetida')) throw new Error('As duas senhas novas não são iguais.')
      const { token } = await api.trocar<{ token: string }>('/me/senha', {
        senhaAtual: campos.get('atual'), novaSenha: campos.get('nova'),
      })
      guardaDoToken.gravar(token)
      formulario.reset()
      setAviso('Senha trocada. Os outros aparelhos em que você estava logado foram desconectados.')
    })
  }

  return (
    <div className="cadastro">
      <h1>Minha conta</h1>
      <p>{eu.nome}<br />{eu.email}</p>
      <p className="aviso-feito" role="status">{aviso}</p>
      <Secao titulo="Trocar a senha">
        <form className="formulario" onSubmit={trocar}>
          {/* o gerenciador de senhas precisa saber de quem é a senha que vai atualizar */}
          <input type="email" autoComplete="username" value={eu.email} readOnly hidden />
          <Campo rotulo="Senha atual" name="atual" type="password" required maxLength={72} autoComplete="current-password" />
          <Campo rotulo="Senha nova" name="nova" type="password" required minLength={8} maxLength={72} autoComplete="new-password" ajuda="Pelo menos 8 caracteres" />
          <Campo rotulo="Repita a senha nova" name="repetida" type="password" required maxLength={72} autoComplete="new-password" />
          {erro && <p className="erro" role="alert">{erro}</p>}
          <button className="botao" disabled={enviando}>{enviando ? 'Trocando…' : 'Trocar senha'}</button>
        </form>
      </Secao>
    </div>
  )
}
