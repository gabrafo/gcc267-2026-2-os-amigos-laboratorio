import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { vi } from 'vitest'
import ProvedorDeAvisos from '../componentes/ProvedorDeAvisos'
import ProvedorDeConfirmacao from '../componentes/ProvedorDeConfirmacao'

type Resposta = { status?: number; corpo?: unknown }
type Rota = (url: string, init?: RequestInit) => Resposta | undefined

/**
 * Substitui o fetch por uma API simulada. Cada rota recebe a URL e as opcoes da chamada e devolve a
 * resposta, ou undefined para passar a vez. Chamada sem rota que responda devolve 404.
 */
export function simularApi(...rotas: Rota[]) {
  const fetch = vi.fn(async (entrada: RequestInfo | URL, init?: RequestInit) => {
    const url = String(entrada)
    for (const rota of rotas) {
      const resposta = rota(url, init)
      if (resposta) {
        const status = resposta.status ?? 200
        const corpo = resposta.corpo === undefined ? '' : JSON.stringify(resposta.corpo)
        return new Response(corpo, { status, headers: { 'Content-Type': 'application/json' } })
      }
    }
    return new Response(JSON.stringify({ mensagem: `Rota não simulada: ${url}` }), { status: 404 })
  })
  vi.stubGlobal('fetch', fetch)
  return fetch
}

/** Rota que responde a um metodo e a uma URL exata. */
export function rota(metodo: string, url: string, resposta: Resposta | ((init?: RequestInit) => Resposta)): Rota {
  return (urlChamada, init) => {
    if (urlChamada !== url || (init?.method ?? 'GET') !== metodo) return undefined
    return typeof resposta === 'function' ? resposta(init) : resposta
  }
}

/** Renderiza dentro dos provedores de avisos e de confirmacao, como no main.tsx. */
export function renderizar(elemento: ReactElement) {
  return render(
    <ProvedorDeAvisos>
      <ProvedorDeConfirmacao>{elemento}</ProvedorDeConfirmacao>
    </ProvedorDeAvisos>,
  )
}
