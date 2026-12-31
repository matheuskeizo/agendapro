import type { ReactNode } from 'react'

/** Moldura das telas sem login. A cartela ao lado é a própria agenda, em miniatura. */
export function Porta({ children }: { children: ReactNode }) {
  return (
    <div className="porta">
      <header className="porta-vitrine">
        <strong>AgendaPro</strong>
        <div className="cartela" aria-hidden="true">
          <div><i className="cor-0" style={{ flex: 3 }} /><i className="cor-0" style={{ flex: 2 }} /><i className="vago" style={{ flex: 2 }} /><i className="cor-0" style={{ flex: 4 }} /></div>
          <div><i className="cor-1" style={{ flex: 2 }} /><i className="cor-1" style={{ flex: 5 }} /><i className="cor-1" style={{ flex: 2 }} /><i className="vago" style={{ flex: 2 }} /></div>
          <div><i className="vago" style={{ flex: 2 }} /><i className="cor-2" style={{ flex: 2 }} /><i className="cor-2" style={{ flex: 3 }} /><i className="cor-2" style={{ flex: 4 }} /></div>
          <div><i className="cor-3" style={{ flex: 4 }} /><i className="vago" style={{ flex: 1 }} /><i className="cor-3" style={{ flex: 3 }} /><i className="cor-3" style={{ flex: 3 }} /></div>
        </div>
        <p>Cada horário tem um dono só.</p>
      </header>
      <main className="porta-formulario">{children}</main>
    </div>
  )
}
