import { useState, type FormEvent } from 'react'
import { api, type Bloqueio } from '../api'
import { escreverDia, hojeEm, hora, instanteEm, somarDias } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'
import { useEnvio } from '../useEnvio'
import { Campo, Marcador } from './Campo'
import { Secao } from './Secao'

export function Folgas({ profissionalId }: { profissionalId: number }) {
  const fuso = useEu().empresa.fusoHorario
  const hoje = hojeEm(fuso)
  const caminho = `/profissionais/${profissionalId}/bloqueios`
  const folgas = useBusca(caminho, () =>
    api.todos<Bloqueio>(`${caminho}?de=${instanteEm(hoje, '00:00', fuso)}&ate=2999-12-31T00:00:00Z`))
  const { erro, enviando, enviar } = useEnvio()
  const [parteDoDia, setParteDoDia] = useState(false)

  function adicionar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const formulario = evento.currentTarget
    const campos = Object.fromEntries(new FormData(formulario)) as Record<string, string>
    void enviar(async () => {
      await api.enviar(caminho, {
        inicio: instanteEm(campos.de, parteDoDia ? campos.das : '00:00', fuso),
        fim: parteDoDia ? instanteEm(campos.de, campos.as, fuso) : instanteEm(somarDias(campos.ate || campos.de, 1), '00:00', fuso),
        motivo: campos.motivo,
      })
      formulario.reset()
      setParteDoDia(false)
      folgas.recarregar()
    })
  }

  return (
    <Secao titulo="Folgas e ausências">
      {folgas.erro && <p className="erro">{folgas.erro}</p>}
      {folgas.dados?.length === 0 && <p className="aviso-calmo">Nenhuma folga de hoje em diante.</p>}
      {!!folgas.dados?.length && (
        <ul className="linhas">
          {folgas.dados.map((f) => (
            <li key={f.id}>
              <span className="linha-texto"><b>{periodo(f, fuso)}</b>{f.motivo && <span>{f.motivo}</span>}</span>
              <button type="button" className="botao-texto" disabled={enviando} aria-label={`Remover folga: ${periodo(f, fuso)}`}
                onClick={() => enviar(async () => {
                  await api.apagar(`${caminho}/${f.id}`)
                  folgas.recarregar()
                })}>Remover</button>
            </li>
          ))}
        </ul>
      )}

      <form className="formulario" onSubmit={adicionar}>
        <Marcador rotulo="Só uma parte do dia" checked={parteDoDia} onChange={(e) => setParteDoDia(e.target.checked)} />
        <div className="lado-a-lado">
          <Campo rotulo={parteDoDia ? 'Dia' : 'Primeiro dia'} name="de" type="date" required min={hoje} />
          {parteDoDia ? (
            <>
              <Campo rotulo="Das" name="das" type="time" required />
              <Campo rotulo="Às" name="as" type="time" required />
            </>
          ) : (
            <Campo rotulo="Último dia" name="ate" type="date" min={hoje} ajuda="Em branco, vale só o primeiro dia." />
          )}
        </div>
        <Campo rotulo="Motivo (opcional)" name="motivo" maxLength={200} ajuda="A equipe vê na agenda. O cliente não vê." />
        {erro && <p className="erro" role="alert">{erro}</p>}
        <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : 'Adicionar folga'}</button></div>
      </form>
    </Secao>
  )
}

function periodo({ inicio, fim }: Bloqueio, fuso: string): string {
  const dia = (d: string) => escreverDia(d, { day: 'numeric', month: 'long', year: 'numeric' })
  const de = hojeEm(fuso, new Date(inicio))
  const ate = hojeEm(fuso, new Date(fim))
  const [das, as] = [hora(inicio, fuso), hora(fim, fuso)]
  if (das === '00:00' && as === '00:00') {
    const ultimo = somarDias(ate, -1)
    return de === ultimo ? dia(de) : `${dia(de)} a ${dia(ultimo)}`
  }
  return de === ate ? `${dia(de)}, ${das} às ${as}` : `${dia(de)}, ${das}, até ${dia(ate)}, ${as}`
}
