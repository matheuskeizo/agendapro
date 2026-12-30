import { useId, type ComponentProps } from 'react'

export function Campo({ rotulo, ajuda, ...input }: { rotulo: string; ajuda?: string } & ComponentProps<'input'>) {
  const id = useId()
  return (
    <div className="campo">
      <label htmlFor={id}>{rotulo}</label>
      <input id={id} aria-describedby={ajuda && `${id}-ajuda`} {...input} />
      {ajuda && <small id={`${id}-ajuda`}>{ajuda}</small>}
    </div>
  )
}

export function Marcador({ rotulo, ajuda, ...input }: { rotulo: string; ajuda?: string } & ComponentProps<'input'>) {
  const id = useId()
  return (
    <div className="marcador">
      <input id={id} type="checkbox" aria-describedby={ajuda && `${id}-ajuda`} {...input} />
      <label htmlFor={id}>{rotulo}</label>
      {ajuda && <small id={`${id}-ajuda`}>{ajuda}</small>}
    </div>
  )
}
