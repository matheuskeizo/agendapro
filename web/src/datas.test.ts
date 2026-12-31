import { expect, test } from 'vitest'
import { diaDaSemana, diaValido, duracao, hojeEm, hora, minutosNoDia, semanaDe, somarDias, mesDe, instanteEm, telefone } from './datas'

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

test('a hora digitada vale no fuso da empresa, inclusive perto da troca de horário', () => {
  expect(instanteEm('2026-12-20', '09:00', 'America/Sao_Paulo')).toBe('2026-12-20T12:00:00.000Z')
  expect(instanteEm('2026-12-20', '00:00', 'America/Rio_Branco')).toBe('2026-12-20T05:00:00.000Z')
  expect(instanteEm('2026-12-20', '08:00', 'Asia/Tokyo')).toBe('2026-12-19T23:00:00.000Z')
  // em Nova York o relógio adianta às 2h de 8 de março de 2026
  expect(instanteEm('2026-03-08', '00:00', 'America/New_York')).toBe('2026-03-08T05:00:00.000Z')
  expect(instanteEm('2026-03-08', '09:00', 'America/New_York')).toBe('2026-03-08T13:00:00.000Z')
})

test('o telefone aparece com DDD e hífen', () => {
  expect(telefone('11987654321')).toBe('(11) 98765-4321')
  expect(telefone('1133334444')).toBe('(11) 3333-4444')
})

test('a duração passa a horas a partir de 60 minutos', () => {
  expect([45, 60, 65, 90, 120].map(duracao)).toEqual(['45 min', '1 h', '1 h 05', '1 h 30', '2 h'])
})

test('só aceita dia que existe no formato da API', () => {
  expect([null, '', '2099-1-5', '2099-99-99', '2099-01-05'].map(diaValido)).toEqual([false, false, false, false, true])
})
