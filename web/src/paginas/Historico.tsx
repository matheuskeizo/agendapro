import { useState } from 'react'
import { api, type Pagina, type Registro } from '../api'
import { Paginas } from '../componentes/Paginas'
import { hora } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

export function Historico() {
  const fuso = useEu().empresa.fusoHorario
  const [texto, setTexto] = useState('')
  const [pagina, setPagina] = useState(0)
  const caminho = `/auditoria?busca=${encodeURIComponent(texto.trim())}&pagina=${pagina}&tamanho=50`
  const historico = useBusca(caminho, () => api.buscar<Pagina<Registro>>(caminho), 250)
  const { conteudo = [], totalPaginas = 0 } = historico.dados ?? {}
  const dia = (instante: string) => new Date(instante).toLocaleDateString('pt-BR', { timeZone: fuso })

  return (
    <div className="cadastro">
      <h1>Histórico</h1>
      <p className="aviso-calmo">Quem marcou, alterou ou removeu o quê. Ninguém consegue editar nem apagar.</p>
      <input type="search" aria-label="Buscar no histórico" placeholder="Buscar por pessoa, serviço ou ação" autoComplete="off"
        value={texto} onChange={(e) => { setTexto(e.target.value); setPagina(0) }} />
      {historico.erro && <p className="erro">{historico.erro} <button type="button" className="botao-texto" onClick={historico.recarregar}>Tentar de novo</button></p>}
      {historico.carregando && <p className="aviso-calmo">Buscando…</p>}
      {historico.dados && conteudo.length === 0 && (
        <p className="aviso-calmo">{texto.trim() ? 'Nada encontrado com essa busca.' : 'Nada registrado ainda.'}</p>
      )}
      <ul className="linhas">
        {conteudo.map((r) => (
          <li key={r.id}>
            <span className="linha-texto"><b>{r.descricao.replaceAll('R$ ', 'R$\u00a0')}</b><span>{r.quem}</span></span>
            <time className="linha-valor" dateTime={r.em}>{dia(r.em)} {hora(r.em, fuso)}</time>
          </li>
        ))}
      </ul>
      <Paginas pagina={pagina} total={totalPaginas} aoMudar={setPagina} />
    </div>
  )
}
