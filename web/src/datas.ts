/**
 * O dia e a hora mostrados são sempre os da empresa, não os do computador de quem olha.
 * "dia" é texto AAAA-MM-DD, igual ao que a API recebe.
 */
export function hojeEm(fuso: string, agora = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: fuso }).format(agora)
}

export function somarDias(dia: string, quantos: number): string {
  const data = new Date(`${dia}T00:00:00Z`)
  data.setUTCDate(data.getUTCDate() + quantos)
  return data.toISOString().slice(0, 10)
}

/** 1 = segunda, 7 = domingo, como na API. */
export function diaDaSemana(dia: string): number {
  return new Date(`${dia}T00:00:00Z`).getUTCDay() || 7
}

export function diaValido(texto: string | null): texto is string {
  return texto !== null && /^\d{4}-\d{2}-\d{2}$/.test(texto) && !Number.isNaN(Date.parse(texto))
}

export function semanaDe(dia: string): string[] {
  const segunda = somarDias(dia, 1 - diaDaSemana(dia))
  return Array.from({ length: 7 }, (_, i) => somarDias(segunda, i))
}

/** Primeiro e último dia do mês, a tantos meses do dia informado. */
export function mesDe(dia: string, distancia = 0): { de: string; ate: string } {
  const [ano, mes] = dia.split('-').map(Number)
  const dataDe = (m: number, d: number) => new Date(Date.UTC(ano, m, d)).toISOString().slice(0, 10)
  return { de: dataDe(mes - 1 + distancia, 1), ate: dataDe(mes + distancia, 0) }
}

export function escreverDia(dia: string, formato: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat('pt-BR', { ...formato, timeZone: 'UTC' }).format(new Date(`${dia}T00:00:00Z`))
}

export function hora(instante: string | Date, fuso: string): string {
  return new Intl.DateTimeFormat('pt-BR', {
    timeZone: fuso,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(instante))
}

export function minutosDaHora(texto: string): number {
  const [horas, minutos] = texto.split(':').map(Number)
  return horas * 60 + minutos
}

/** Minutos desde a meia-noite do dia, na empresa. Passa de 1440 (ou fica negativo) se cair em outro dia. */
export function minutosNoDia(instante: string | Date, dia: string, fuso: string): number {
  const diaDoInstante = hojeEm(fuso, new Date(instante))
  const diferenca = (Date.parse(diaDoInstante) - Date.parse(dia)) / 86_400_000
  return diferenca * 1440 + minutosDaHora(hora(instante, fuso))
}

export function dinheiro(valor: number): string {
  return new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(valor)
}

/** O instante em que o relógio da empresa marca esse dia e essa hora, no formato que a API recebe. */
export function instanteEm(dia: string, horario: string, fuso: string): string {
  let instante = Date.parse(`${dia}T${horario}:00Z`)
  // a primeira volta acerta o fuso; a segunda corrige se a primeira caiu do outro lado do horário de verão
  for (let volta = 0; volta < 2; volta++) {
    instante += (minutosDaHora(horario) - minutosNoDia(new Date(instante), dia, fuso)) * 60_000
  }
  return new Date(instante).toISOString()
}

/** 45 min, 1 h, 1 h 30 */
export function duracao(minutos: number): string {
  if (minutos < 60) return `${minutos} min`
  const resto = minutos % 60
  return `${Math.floor(minutos / 60)} h${resto ? ` ${String(resto).padStart(2, '0')}` : ''}`
}

export function telefone(digitos: string): string {
  return digitos.replace(/^(\d{2})(\d{4,5})(\d{4})$/, '($1) $2-$3')
}
