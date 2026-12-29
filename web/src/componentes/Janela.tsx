import { useEffect, useRef, type ReactNode } from 'react'

/** O <dialog> do navegador já prende o foco, fecha no Esc e devolve o foco a quem abriu. */
export function Janela({ titulo, aoFechar, children }: { titulo: string; aoFechar: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const janela = ref.current
    janela?.showModal()
    return () => janela?.close()
  }, [])

  return (
    <dialog ref={ref} className="janela" aria-labelledby="titulo-da-janela" onCancel={(e) => { e.preventDefault(); aoFechar() }}>
      <div className="janela-topo">
        <h2 id="titulo-da-janela">{titulo}</h2>
        <button type="button" className="botao-texto" onClick={aoFechar}>Fechar</button>
      </div>
      {children}
    </dialog>
  )
}
