import { describe, expect, it, vi } from 'vitest'
import { salvarSolicitante, solicitanteSalvo } from './preferencias'

describe('preferencias', () => {
  it('lembra o solicitante sem espacos nas pontas', () => {
    expect(solicitanteSalvo()).toBe('')
    salvarSolicitante('  ana@ufla.br ')
    expect(solicitanteSalvo()).toBe('ana@ufla.br')
  })

  it('nao guarda o que nao tem formato de e-mail ou de matricula', () => {
    salvarSolicitante('201910123')
    expect(solicitanteSalvo()).toBe('201910123')
    salvarSolicitante('<img src=x onerror=alert(1)>')
    expect(solicitanteSalvo()).toBe('201910123')
    salvarSolicitante(`${'a'.repeat(60)}@${'b'.repeat(60)}.br`)
    expect(solicitanteSalvo()).toBe('201910123')
  })

  it('funciona sem armazenamento disponivel', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('bloqueado')
    })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('bloqueado')
    })
    expect(() => salvarSolicitante('ana@ufla.br')).not.toThrow()
    expect(solicitanteSalvo()).toBe('')
  })
})
