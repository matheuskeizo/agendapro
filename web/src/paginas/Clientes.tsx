import { useState } from 'react'
import { api, type Cliente, type Pagina } from '../api'
import { FormCliente } from '../componentes/FormCliente'
import { Janela } from '../componentes/Janela'
import { Paginas } from '../componentes/Paginas'
import { telefone } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

export function Clientes() {
  const { empresa } = useEu()
  const [texto, setTexto] = useState('')
  const [pagina, setPagina] = useState(0)
  const [aberto, setAberto] = useState<Cliente | 'novo' | null>(null)
  const [aviso, setAviso] = useState('')
  const caminho = `/clientes?busca=${encodeURIComponent(texto.trim())}&pagina=${pagina}&tamanho=20`
  const clientes = useBusca(caminho, () => api.buscar<Pagina<Cliente>>(caminho), 250)
  const { conteudo = [], totalPaginas = 0 } = clientes.dados ?? {}

  async function copiarLink() {
    const link = `${location.origin}/criar-conta?empresa=${empresa.codigo}`
    // sem permissão para a área de transferência, mostra o link para copiar à mão
    setAviso(await navigator.clipboard.writeText(link).then(
      () => 'Link copiado. Quem abrir cria a própria conta e marca sozinho.',
      () => `Copie o link: ${link}`,
    ))
  }

  return (
    <div className="cadastro">
      <div className="cadastro-topo">
        <h1>Clientes</h1>
        <div className="acoes">
          <button type="button" className="botao-claro" onClick={copiarLink}>Copiar link de cadastro</button>
          <button type="button" className="botao" onClick={() => setAberto('novo')}>Novo cliente</button>
        </div>
      </div>
      <input type="search" aria-label="Buscar pelo nome" placeholder="Buscar pelo nome" autoComplete="off" value={texto}
        onChange={(e) => { setTexto(e.target.value); setPagina(0) }} />
      <p className="aviso-feito" role="status">{aviso}</p>
      {clientes.erro && <p className="erro">{clientes.erro} <button type="button" className="botao-texto" onClick={clientes.recarregar}>Tentar de novo</button></p>}
      {clientes.carregando && <p className="aviso-calmo">Buscando…</p>}
      {clientes.dados && conteudo.length === 0 && (
        <p className="aviso-calmo">{texto.trim() ? 'Nenhum cliente com esse nome.' : 'Nenhum cliente ainda. Eles também podem criar a própria conta.'}</p>
      )}
      <ul className="linhas">
        {conteudo.map((c) => (
          <li key={c.id}>
            <button type="button" className="linha-botao" onClick={() => setAberto(c)}>
              <span className="linha-texto"><b>{c.nome}</b><span>{c.email ?? 'Sem e-mail'}</span></span>
              {!c.ativo && <span className="etiqueta">Desativado</span>}
              <span className="linha-valor">{telefone(c.telefone)}</span>
            </button>
          </li>
        ))}
      </ul>
      <Paginas pagina={pagina} total={totalPaginas} aoMudar={setPagina} />

      {aberto && (
        <Janela titulo={aberto === 'novo' ? 'Novo cliente' : aberto.nome} aoFechar={() => setAberto(null)}>
          <FormCliente cliente={aberto === 'novo' ? undefined : aberto} aoSalvar={(salvo) => {
            setAberto(null)
            setAviso(`Ficha de ${salvo.nome} salva.`)
            clientes.recarregar()
          }} />
        </Janela>
      )}
    </div>
  )
}
