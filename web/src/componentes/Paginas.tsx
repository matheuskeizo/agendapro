/** Os botões de anterior e próxima. Com uma página só, não aparece. */
export function Paginas({ pagina, total, aoMudar }: { pagina: number; total: number; aoMudar: (pagina: number) => void }) {
  if (total <= 1) return null
  return (
    <div className="acoes paginas">
      <button type="button" className="botao-claro" disabled={pagina === 0} onClick={() => aoMudar(pagina - 1)}>Anterior</button>
      <span>Página {pagina + 1} de {total}</span>
      <button type="button" className="botao-claro" disabled={pagina + 1 >= total} onClick={() => aoMudar(pagina + 1)}>Próxima</button>
    </div>
  )
}
