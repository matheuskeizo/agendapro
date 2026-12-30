import { api, type Usuario } from '../api'
import { useEnvio } from '../useEnvio'

/** Tirar o acesso não apaga nada: a pessoa só deixa de conseguir entrar. */
export function BotaoDeAcesso({ usuario, aoMudar }: { usuario: Usuario; aoMudar: () => void }) {
  const { erro, enviando, enviar } = useEnvio()
  const acao = usuario.ativo ? 'Tirar acesso' : 'Devolver acesso'
  return (
    <>
      <button type="button" className={usuario.ativo ? 'botao-perigo' : 'botao-claro'} disabled={enviando}
        aria-label={`${acao} de ${usuario.nome}`}
        onClick={() => enviar(async () => {
          await api.enviar(`/usuarios/${usuario.id}/${usuario.ativo ? 'desativar' : 'ativar'}`)
          aoMudar()
        })}>
        {acao}
      </button>
      {erro && <p className="erro" role="alert">{erro}</p>}
    </>
  )
}
