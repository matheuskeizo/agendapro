import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, corDoProfissional, type Profissional, type Servico, type Usuario } from '../api'
import { BotaoDeAcesso } from '../componentes/BotaoDeAcesso'
import { Campo } from '../componentes/Campo'
import { Janela } from '../componentes/Janela'
import { Secao } from '../componentes/Secao'
import { useBusca } from '../useBusca'
import { useEnvio } from '../useEnvio'

export function Equipe() {
  const navegar = useNavigate()
  const [abrindo, setAbrindo] = useState<'profissional' | 'recepcao' | null>(null)
  const equipe = useBusca('equipe', async () => {
    const [profissionais, servicos, recepcao] = await Promise.all([
      api.todos<Profissional>('/profissionais'),
      api.todos<Servico>('/servicos'),
      api.todos<Usuario>('/usuarios?papel=RECEPCAO'),
    ])
    return { profissionais, recepcao, nomeDoServico: new Map(servicos.map((s) => [s.id, s.nome])) }
  })

  return (
    <div className="cadastro">
      <h1>Equipe</h1>
      {equipe.erro && <p className="erro">{equipe.erro} <button type="button" className="botao-texto" onClick={equipe.recarregar}>Tentar de novo</button></p>}
      {equipe.carregando && <p className="aviso-calmo">Carregando a equipe…</p>}
      {equipe.dados && (
        <>
          <Secao titulo="Profissionais">
            {equipe.dados.profissionais.length === 0 && <p className="aviso-calmo">Ninguém ainda. Cada profissional vira uma coluna na agenda.</p>}
            <ul className="linhas">
              {equipe.dados.profissionais.map((p) => (
                <li key={p.id} className={corDoProfissional(equipe.dados?.profissionais ?? [], p.id)}>
                  <Link className="linha-botao linha-cor" to={`/equipe/${p.id}`}>
                    <span className="linha-texto">
                      <b>{p.nome}</b>
                      <span>{p.servicoIds.map((id) => equipe.dados?.nomeDoServico.get(id)).join(', ') || 'Falta escolher os serviços'}</span>
                    </span>
                    {!p.ativo && <span className="etiqueta">Desativado</span>}
                  </Link>
                </li>
              ))}
            </ul>
            <div><button type="button" className="botao" onClick={() => setAbrindo('profissional')}>Novo profissional</button></div>
          </Secao>

          <Secao titulo="Recepção">
            <p className="aviso-calmo">Quem marca, remarca e cancela para todos, sem ver o painel nem mudar cadastros da equipe.</p>
            <ul className="linhas">
              {equipe.dados.recepcao.map((u) => (
                <li key={u.id}>
                  <span className="linha-texto"><b>{u.nome}</b><span>{u.email}</span></span>
                  {!u.ativo && <span className="etiqueta">Sem acesso</span>}
                  <BotaoDeAcesso usuario={u} aoMudar={equipe.recarregar} />
                </li>
              ))}
            </ul>
            {equipe.dados.recepcao.length > 0 && <p className="aviso-calmo">Quem perde o acesso com o sistema aberto ainda pode usá-lo por até 1 hora.</p>}
            <div><button type="button" className="botao" onClick={() => setAbrindo('recepcao')}>Novo login da recepção</button></div>
          </Secao>
        </>
      )}

      {abrindo === 'profissional' && (
        <Janela titulo="Novo profissional" aoFechar={() => setAbrindo(null)}>
          <FormSimples botao="Continuar" aoEnviar={async ({ nome }) => {
            const { id } = await api.enviar<Profissional>('/profissionais', { nome })
            await navegar(`/equipe/${id}`)
          }}>
            <p className="aviso-calmo">Em seguida você escolhe os serviços e o expediente.</p>
          </FormSimples>
        </Janela>
      )}
      {abrindo === 'recepcao' && (
        <Janela titulo="Novo login da recepção" aoFechar={() => setAbrindo(null)}>
          <FormSimples botao="Criar login" aoEnviar={async (campos) => {
            await api.enviar('/usuarios', { ...campos, papel: 'RECEPCAO' })
            setAbrindo(null)
            equipe.recarregar()
          }}>
            <CamposDeLogin />
          </FormSimples>
        </Janela>
      )}
    </div>
  )
}

function FormSimples({ botao, aoEnviar, children }: {
  botao: string
  aoEnviar: (campos: Record<string, string>) => Promise<void>
  children: React.ReactNode
}) {
  const { erro, enviando, enviar } = useEnvio()

  function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    const campos = Object.fromEntries(new FormData(evento.currentTarget)) as Record<string, string>
    void enviar(() => aoEnviar(campos))
  }

  return (
    <form className="formulario" onSubmit={salvar}>
      <Campo rotulo="Nome" name="nome" required maxLength={100} />
      {children}
      {erro && <p className="erro" role="alert">{erro}</p>}
      <div><button className="botao" disabled={enviando}>{enviando ? 'Salvando…' : botao}</button></div>
    </form>
  )
}

export function CamposDeLogin() {
  return (
    <>
      <Campo rotulo="E-mail" name="email" type="email" required maxLength={150} autoComplete="off" />
      <Campo rotulo="Senha inicial" name="senha" type="password" required minLength={8} maxLength={72} autoComplete="new-password"
        ajuda="Pelo menos 8 caracteres. Passe para a pessoa em particular." />
    </>
  )
}
