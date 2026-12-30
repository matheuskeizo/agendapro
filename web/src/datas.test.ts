import { expect, test } from 'vitest'
import { diaDaSemana, hojeEm, hora, minutosNoDia, semanaDe, somarDias, mesDe } from './datas'

const SP = 'America/Sao_Paulo'

test('mostra o dia e a hora da empresa, não os do computador', () => {
  // 00:30 em UTC do dia 5 ainda é 21:30 do dia 4 em São Paulo
  const instante = '2027-01-05T00:30:00Z'
  expect(hojeEm(SP, new Date(instante))).toBe('2027-01-04')
  expect(hora(instante, SP)).toBe('21:30')
  expect(minutosNoDia(instante, '2027-01-04', SP)).toBe(21 * 60 + 30)
})

test('conta minutos fora do dia para quem começa antes ou termina depois', () => {
  expect(minutosNoDia('2027-01-05T03:00:00Z', '2027-01-04', SP)).toBe(1440)
  expect(minutosNoDia('2027-01-03T15:00:00Z', '2027-01-04', SP)).toBe(-720)
})

test('a semana começa na segunda e atravessa o ano', () => {
  expect(diaDaSemana('2027-01-03')).toBe(7)
  expect(semanaDe('2027-01-03')[0]).toBe('2026-12-28')
  expect(somarDias('2026-12-31', 1)).toBe('2027-01-01')
})

test('o mês vira o ano e respeita fevereiro', () => {
  expect(mesDe('2026-12-29', 1)).toEqual({ de: '2027-01-01', ate: '2027-01-31' })
  expect(mesDe('2028-01-31', 1)).toEqual({ de: '2028-02-01', ate: '2028-02-29' })
  expect(mesDe('2027-01-10', -1)).toEqual({ de: '2026-12-01', ate: '2026-12-31' })
})
