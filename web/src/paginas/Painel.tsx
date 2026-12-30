import { useState, type CSSProperties } from 'react'
import { api, corDoProfissional, type DadosDoPainel, type Numeros, type Profissional } from '../api'
import { dinheiro, escreverDia, hojeEm, mesDe } from '../datas'
import { useEu } from '../sessao'
import { useBusca } from '../useBusca'

export function Painel() {
  const hoje = hojeEm(useEu().empresa.fusoHorario)
  const [mes, setMes] = useState(() => mesDe(hoje))
  const painel = useBusca(mes.de, async () => {
    const [dados, ativos] = await Promise.all([
      api.buscar<DadosDoPainel>(`/painel?de=${mes.de}&ate=${mes.ate}`),
      api.todos<Profissional>('/profissionais?ativo=true'),
    ])
    return { ...dados, cores: new Map(ativos.map((p, i) => [p.id, corDoProfissional(i)])) }
  })
  const total = painel.dados?.total
  const equipe = painel.dados?.profissionais ?? []

  return (
    <div className="painel">
      <div className="painel-mes">
        <h1>{escreverDia(mes.de, { month: 'long', year: 'numeric' })}</h1>
        <div className="acoes">
          <button type="button" className="botao-claro" onClick={() => setMes(mesDe(mes.de, -1))}>Mês anterior</button>
          <button type="button" className="botao-claro" onClick={() => setMes(mesDe(mes.de, 1))}>Próximo mês</button>
        </div>
      </div>

      {painel.erro && <p className="erro">{painel.erro} <button type="button" className="botao-texto" onClick={painel.recarregar}>Tentar de novo</button></p>}
      {painel.carregando && <p className="aviso-calmo">Somando o mês…</p>}
      {total && equipe.length === 0 && <p className="aviso-calmo">Nenhum horário marcado neste mês.</p>}

      {total && equipe.length > 0 && (
        <>
          {total.semBaixa > 0 && (
            <p className="painel-pendencia">
              {total.semBaixa === 1 ? '1 horário já passou' : `${total.semBaixa} horários já passaram`} sem
              registro de conclusão ou falta. Abra cada um na agenda para os números ficarem certos.
            </p>
          )}
          <dl className="painel-numeros">
            <Numero nome="Faturado" valor={total.faturado} detalhe={contar(total.concluidos, 'atendimento concluído', 'atendimentos concluídos')} />
            <Numero nome="Recuperado pela lista de espera" valor={total.valorRecuperado} detalhe={contar(total.recuperados, 'vaga preenchida', 'vagas preenchidas')} />
            <Numero nome="Perdido em faltas" valor={total.perdidoEmFaltas} detalhe={faltas(total)} />
            <Numero nome="Ainda por vir" valor={total.valorPrevisto} detalhe={contar(total.previstos, 'horário marcado', 'horários marcados')} />
          </dl>

          <div className="painel-tabela" tabIndex={0} role="region" aria-label="Números por profissional">
            <table>
              <caption>Por profissional</caption>
              <thead>
                <tr>
                  <th scope="col">Nome</th><th scope="col">Faturado</th><th scope="col">Concluídos</th>
                  <th scope="col">Faltas</th><th scope="col">Cancelados</th><th scope="col">Recuperados</th>
                </tr>
              </thead>
              <tbody>
                {equipe.map(({ id, nome, numeros }) => (
                  <tr key={id}>
                    <th scope="row">{nome}</th>
                    <td className="painel-faturado">
                      <span className={`painel-trilho cor-${painel.dados?.cores.get(id)}`} aria-hidden="true">
                        <i style={{ width: `${parte(numeros.faturado, equipe)}%` } as CSSProperties} />
                      </span>
                      {dinheiro(numeros.faturado)}
                    </td>
                    <td>{numeros.concluidos}</td><td>{numeros.faltas}</td>
                    <td>{numeros.cancelados}</td><td>{numeros.recuperados}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  )
}

function Numero({ nome, valor, detalhe }: { nome: string; valor: number; detalhe: string }) {
  return (
    <div>
      <dt>{nome}</dt>
      <dd><b>{dinheiro(valor)}</b>{detalhe}</dd>
    </div>
  )
}

const contar = (n: number, um: string, varios: string) => `${n} ${n === 1 ? um : varios}`

/** De cada 100 atendimentos que deviam ter acontecido, quantos o cliente não apareceu. */
function faltas({ faltas: n, concluidos }: Numeros): string {
  const texto = contar(n, 'falta', 'faltas')
  return n === 0 ? texto : `${texto}, ${Math.round((n / (n + concluidos)) * 100)}% dos atendimentos`
}

function parte(valor: number, equipe: DadosDoPainel['profissionais']): number {
  const maior = Math.max(...equipe.map((p) => p.numeros.faturado))
  return maior > 0 ? (valor / maior) * 100 : 0
}
