import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { api } from '../api'
import { Campo } from '../componentes/Campo'
import { Porta } from '../componentes/Porta'
import { useEnvio } from '../useEnvio'

export function EsqueciASenha() {
  const { erro, enviando, enviar } = useEnvio()
  const [pedido, setPedido] = useState(false)

  function pedir(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = Object.fromEntries(new FormData(evento.currentTarget))
    void enviar(async () => {
      await api.enviar('/auth/esqueci-a-senha', campos)
      setPedido(true)
    })
  }

  return (
    <Porta>
      <h1>Esqueci a senha</h1>
      {pedido ? (
        <p role="status">Se essa conta existir, o link para criar uma senha nova chega ao e-mail em instantes. Ele vale por 1 hora. Confira também o spam.</p>
      ) : (
        <form onSubmit={pedir}>
          <Campo rotulo="Código da empresa" name="codigoEmpresa" required maxLength={30} autoCapitalize="none" autoComplete="organization" placeholder="studio-aurora" />
          <Campo rotulo="E-mail" name="email" type="email" required maxLength={150} autoComplete="username" />
          {erro && <p className="erro" role="alert">{erro}</p>}
          <button className="botao" disabled={enviando}>{enviando ? 'Enviando…' : 'Enviar link'}</button>
        </form>
      )}
      <p><Link to="/entrar">Voltar para entrar</Link></p>
    </Porta>
  )
}
