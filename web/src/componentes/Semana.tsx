import { escreverDia, semanaDe, somarDias } from '../datas'

/** Os sete dias da semana, com passo para a anterior e a próxima. Com minimo, os dias antes dele não abrem. */
export function Semana({ rotulo, dia, hoje, minimo, aoTrocar }: {
  rotulo: string
  dia: string
  hoje: string
  minimo?: string
  aoTrocar: (dia: string) => void
}) {
  const dias = semanaDe(dia)
  return (
    <div className="semana" role="group" aria-label={rotulo}>
      <button type="button" className="semana-passo" aria-label="Semana anterior"
        disabled={minimo !== undefined && dias[0] <= minimo} onClick={() => aoTrocar(somarDias(dia, -7))}>‹</button>
      {dias.map((d) => (
        <button key={d} type="button" className="semana-dia" aria-pressed={d === dia} data-hoje={d === hoje || undefined}
          disabled={minimo !== undefined && d < minimo} onClick={() => aoTrocar(d)}>
          <span aria-hidden="true">{escreverDia(d, { weekday: 'short' }).replace('.', '')}</span>
          <b aria-hidden="true">{Number(d.slice(8))}</b>
          <span className="so-leitor">{escreverDia(d, { weekday: 'long', day: 'numeric', month: 'long' })}</span>
        </button>
      ))}
      <button type="button" className="semana-passo" aria-label="Próxima semana"
        onClick={() => aoTrocar(somarDias(dia, 7))}>›</button>
    </div>
  )
}
