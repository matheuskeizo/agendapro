export type Papel = 'ADMIN' | 'PROFISSIONAL' | 'RECEPCAO' | 'CLIENTE'
export type Status = 'AGENDADO' | 'CONCLUIDO' | 'CANCELADO' | 'FALTOU'

export const NOME_DO_STATUS: Record<Status, string> = {
  AGENDADO: 'Agendado',
  CONCLUIDO: 'Concluído',
  CANCELADO: 'Cancelado',
  FALTOU: 'Não compareceu',
}

export interface Eu {
  id: number
  nome: string
  email: string
  papel: Papel
  empresa: { id: number; codigo: string; nome: string; fusoHorario: string }
}

export interface Pagina<T> {
  conteudo: T[]
  totalPaginas: number
}

export interface Servico {
  id: number
  nome: string
  duracaoMinutos: number
  preco: number
  ativo: boolean
}

export interface Profissional {
  id: number
  nome: string
  usuarioId: number | null
  ativo: boolean
  servicoIds: number[]
}

export interface Usuario {
  id: number
  nome: string
  email: string
  ativo: boolean
}

export interface Cliente {
  id: number
  nome: string
  telefone: string
  email: string | null
  usuarioId: number | null
  ativo: boolean
}

/** A classe de cor segue a posição entre os ativos, igual em todas as telas. Desativado fica cinza. */
export function corDoProfissional(equipe: Profissional[], id: number): string {
  const posicao = equipe.filter((p) => p.ativo).findIndex((p) => p.id === id)
  return posicao < 0 ? 'cor-inativo' : `cor-${posicao % 6}`
}

export interface Expediente {
  id: number
  diaDaSemana: number
  horaInicio: string
  horaFim: string
}

export interface Bloqueio {
  id: number
  inicio: string
  fim: string
  motivo: string | null
}

export interface Agendamento {
  id: number
  profissionalId: number
  profissionalNome: string
  clienteNome: string
  servicoId: number
  servicoNome: string
  inicio: string
  fim: string
  preco: number
  status: Status
}

export interface Espera {
  id: number
  profissionalNome: string
  servicoNome: string
  dia: string
}

export interface Registro {
  id: number
  em: string
  quem: string
  descricao: string
}

export interface Numeros {
  concluidos: number
  faturado: number
  previstos: number
  valorPrevisto: number
  semBaixa: number
  faltas: number
  perdidoEmFaltas: number
  cancelados: number
  recuperados: number
  valorRecuperado: number
}

export interface DadosDoPainel {
  total: Numeros
  profissionais: { id: number; nome: string; numeros: Numeros }[]
}

/** O codigo é o contrato com a API: a tela decide por ele, nunca pelo texto da mensagem. */
export class ErroDaApi extends Error {
  readonly status: number
  readonly codigo: string

  constructor(status: number, codigo: string, mensagem: string) {
    super(mensagem)
    this.status = status
    this.codigo = codigo
  }
}

// sessionStorage: sobrevive ao recarregar e some ao fechar a aba. O token vale no máximo 1 hora.
const CHAVE = 'agendapro.token'
const CHAVE_DA_DEMONSTRACAO = 'agendapro.demonstracao'
let aoExpirar = () => {}

export const guardaDoToken = {
  ler: () => sessionStorage.getItem(CHAVE),
  gravar: (token: string) => sessionStorage.setItem(CHAVE, token),
  apagar: () => {
    sessionStorage.removeItem(CHAVE)
    sessionStorage.removeItem(CHAVE_DA_DEMONSTRACAO)
  },
  quandoExpirar: (acao: () => void) => {
    aoExpirar = acao
  },
}

/** Na demonstração, o visitante tem um token por papel. Fora dela, ler() devolve null. */
export const acessosDaDemonstracao = {
  ler: (): Record<Papel, string> | null => JSON.parse(sessionStorage.getItem(CHAVE_DA_DEMONSTRACAO) ?? 'null'),
  gravar: (acessos: Record<Papel, string>) => sessionStorage.setItem(CHAVE_DA_DEMONSTRACAO, JSON.stringify(acessos)),
}

async function pedir<T>(caminho: string, opcoes: RequestInit = {}): Promise<T> {
  const token = guardaDoToken.ler()
  const cabecalhos: Record<string, string> = {}
  if (opcoes.body) cabecalhos['Content-Type'] = 'application/json'
  if (token) cabecalhos.Authorization = `Bearer ${token}`

  let resposta: Response
  try {
    resposta = await fetch(`/api${caminho}`, { ...opcoes, headers: cabecalhos })
  } catch {
    throw new ErroDaApi(0, 'SEM_CONEXAO', 'Não foi possível falar com o servidor. Confira a conexão e tente de novo.')
  }

  if (!resposta.ok) {
    const problema = await resposta.json().catch(() => null)
    if (resposta.status === 401 && token) aoExpirar()
    const campos = problema?.erros?.map((e: { campo: string; mensagem: string }) => `${e.campo}: ${e.mensagem}`)
    throw new ErroDaApi(
      resposta.status,
      problema?.codigo ?? 'ERRO',
      campos?.join('. ') ?? problema?.detail ?? 'O servidor não respondeu como esperado. Tente de novo.',
    )
  }
  return resposta.status === 204 || resposta.status === 202 ? (undefined as T) : resposta.json()
}

export const api = {
  buscar: <T>(caminho: string) => pedir<T>(caminho),
  enviar: <T>(caminho: string, corpo?: unknown) =>
    pedir<T>(caminho, { method: 'POST', body: corpo === undefined ? undefined : JSON.stringify(corpo) }),
  trocar: <T>(caminho: string, corpo: unknown) => pedir<T>(caminho, { method: 'PUT', body: JSON.stringify(corpo) }),
  apagar: (caminho: string) => pedir<void>(caminho, { method: 'DELETE' }),
  /** Junta todas as páginas de uma lista (a API devolve no máximo 100 por vez). */
  async todos<T>(caminho: string): Promise<T[]> {
    const itens: T[] = []
    for (let pagina = 0; ; pagina++) {
      const separador = caminho.includes('?') ? '&' : '?'
      const resposta = await pedir<Pagina<T>>(`${caminho}${separador}pagina=${pagina}&tamanho=100`)
      itens.push(...resposta.conteudo)
      if (pagina + 1 >= resposta.totalPaginas) return itens
    }
  },
}

export function mensagemDe(erro: unknown): string {
  return erro instanceof Error ? erro.message : 'Algo deu errado. Tente de novo.'
}
