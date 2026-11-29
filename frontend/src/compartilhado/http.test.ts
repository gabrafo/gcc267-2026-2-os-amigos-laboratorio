import { describe, expect, it } from 'vitest'
import { lerResposta, mensagemDe } from './http'

describe('lerResposta', () => {
  it('devolve o corpo quando a resposta e de sucesso', async () => {
    const resposta = new Response(JSON.stringify({ id: '1' }), { status: 200 })
    await expect(lerResposta(resposta)).resolves.toEqual({ id: '1' })
  })

  it('usa a mensagem do corpo quando a API recusa', async () => {
    const resposta = new Response(JSON.stringify({ mensagem: 'Conflito de agenda.' }), { status: 409 })
    await expect(lerResposta(resposta)).rejects.toThrow('Conflito de agenda.')
  })

  it('usa uma mensagem padrao quando o corpo do erro nao e JSON', async () => {
    const resposta = new Response('Bad Gateway', { status: 502 })
    await expect(lerResposta(resposta)).rejects.toThrow('Não foi possível falar com a API.')
  })
})

describe('mensagemDe', () => {
  it('le a mensagem de um Error e usa um texto padrao para o resto', () => {
    expect(mensagemDe(new Error('falhou'))).toBe('falhou')
    expect(mensagemDe('texto')).toBe('Erro inesperado.')
  })
})
