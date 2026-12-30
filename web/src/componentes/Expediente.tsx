import { useState, type CSSProperties, type FormEvent } from 'react'
import { api, ErroDaApi, type Expediente as Periodo } from '../api'
import { minutosDaHora } from '../datas'
import { useBusca } from '../useBusca'
import { useEnvio } from '../useEnvio'
import { Campo } from './Campo'
import { Secao } from './Secao'

const DIAS = ['Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado', 'Domingo']

/** A semana de trabalho: é dela que saem os horários livres. */
export function Expediente({ profissionalId, cor }: { profissionalId: number; cor: string }) {
  const caminho = `/profissionais/${profissionalId}/horarios`
  const semana = useBusca(caminho, () => api.todos<Periodo>(caminho))
  const { erro, enviando, enviar } = useEnvio()
  const [aviso, setAviso] = useState('')

  function adicionar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = new FormData(evento.currentTarget)
    const dias = campos.getAll('dia').map(Number)
    const horaInicio = campos.get('das')
    const horaFim = campos.get('as')
    setAviso('')
    void enviar(async () => {
      if (dias.length === 0) throw new Error('Escolha pelo menos um dia da semana.')
      const entraram: number[] = []
      const repetidos: number[] = []
      try {
        for (const diaDaSemana of dias) {
          try {
            await api.enviar(caminho, { diaDaSemana, horaInicio, horaFim })
            entraram.push(diaDaSemana)
          } catch (e) {
            if (!(e instanceof ErroDaApi) || e.codigo !== 'HORARIO_SOBREPOSTO') throw e
            repetidos.push(diaDaSemana)
          }
        }
      } finally {
        if (entraram.length) setAviso(`Horário adicionado: ${nomes(entraram)}.`)
        semana.recarregar()
      }
      if (repetidos.length) throw new Error(`Já existe um horário que cruza com esse: ${nomes(repetidos)}. Remova o antigo antes.`)
    })
  }

  const remover = (id: number) => enviar(async () => {
    setAviso('')
    await api.apagar(`${caminho}/${id}`)
    semana.recarregar()
  })

  const periodos = semana.dados ?? []
  const abre = Math.min(8 * 60, ...periodos.map((p) => minutosDaHora(p.horaInicio)))
  const fecha = Math.max(20 * 60, ...periodos.map((p) => minutosDaHora(p.horaFim)))
  const parte = (minutos: number) => `${(minutos / (fecha - abre)) * 100}%`

  return (
    <Secao titulo="Expediente">
      <p className="aviso-calmo">Só dá para marcar dentro destes horários. Mudar aqui não mexe no que já está marcado.</p>
      {semana.erro && <p className="erro">{semana.erro}</p>}
      {semana.carregando && <p className="aviso-calmo">Carregando o expediente…</p>}
      {semana.dados && (
        <ul className={`expediente-semana ${cor}`}>
          {DIAS.map((nome, i) => {
            const doDia = periodos.filter((p) => p.diaDaSemana === i + 1)
            return (
              <li key={nome}>
                <b>{nome}</b>
                <span className="expediente-trilho" aria-hidden="true">
                  {doDia.map((p) => (
                    <i key={p.id} style={{
                      left: parte(minutosDaHora(p.horaInicio) - abre),
                      width: parte(minutosDaHora(p.horaFim) - minutosDaHora(p.horaInicio)),
                    } as CSSProperties} />
                  ))}
                </span>
                <span className="expediente-periodos">
                  {doDia.length === 0 && <span className="aviso-calmo">Não atende</span>}
                  {doDia.map((p) => (
                    <span key={p.id}>
                      {p.horaInicio} às {p.horaFim}
                      <button type="button" className="botao-texto" disabled={enviando} onClick={() => remover(p.id)}
                        aria-label={`Remover ${nome.toLowerCase()}, ${p.horaInicio} às ${p.horaFim}`}>Remover</button>
                    </span>
                  ))}
                </span>
              </li>
            )
          })}
        </ul>
      )}

      <form className="formulario" onSubmit={adicionar}>
        <fieldset>
          <legend>Adicionar horário</legend>
          <div className="dias">
            {DIAS.map((nome, i) => (
              <label key={nome}>
                <input type="checkbox" name="dia" value={i + 1} defaultChecked={i < 5} />
                <span>{nome}</span>
              </label>
            ))}
          </div>
        </fieldset>
        <div className="lado-a-lado">
          <Campo rotulo="Das" name="das" type="time" required defaultValue="09:00" />
          <Campo rotulo="Às" name="as" type="time" required defaultValue="18:00" />
        </div>
        <p className="aviso-calmo">Para a pausa do almoço, adicione dois horários: um antes e outro depois.</p>
        <p className="aviso-feito" role="status">{aviso}</p>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Adicionar horário'}</button></div>
      </form>
    </Secao>
  )
}

const nomes = (dias: number[]) => dias.map((d) => DIAS[d - 1].toLowerCase()).join(', ')
