import { afterEach, describe, expect, it, vi } from 'vitest'
import { amanha, formatarDia, formatarHora, formatarHorario, formatarInstante, tempoRelativo } from './formatacao'

describe('formatacao', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('formata data e hora do campus', () => {
    expect(formatarHorario('2026-10-20T14:00:00')).toBe('20/10/2026 14:00')
    expect(formatarHora('2026-10-20T09:30:00')).toBe('09:30')
  })

  it('formata o dia com dia da semana e mes abreviados', () => {
    expect(formatarDia('2026-10-20T14:00:00')).toMatch(/20 de out/)
  })

  it('mostra um instante com fuso no horario do campus', () => {
    expect(formatarInstante('2026-10-20T17:00:00Z')).toBe('20/10/2026, 14:00')
  })

  it.each([
    [10, 'agora'],
    [3 * 60, 'há 3 min'],
    [2 * 3600, 'há 2 h'],
    [24 * 3600, 'há 1 dia'],
    [4 * 24 * 3600, 'há 4 dias'],
  ])('descreve %i segundos atras como "%s"', (segundos, esperado) => {
    const agora = Date.parse('2026-10-20T12:00:00Z')
    const instante = new Date(agora - segundos * 1000).toISOString()
    expect(tempoRelativo(instante, agora)).toBe(esperado)
  })

  it('trata instante no futuro como agora', () => {
    const agora = Date.parse('2026-10-20T12:00:00Z')
    expect(tempoRelativo('2026-10-20T12:05:00Z', agora)).toBe('agora')
  })

  it('calcula a data de amanha no formato do input date', () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date(2026, 11, 31, 10, 0))
    expect(amanha()).toBe('2027-01-01')
  })
})
