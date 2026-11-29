import { act, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import App from './App'
import { renderizar, rota, simularApi } from './teste/apoio'

function apiVazia(statusDoHealth: number) {
  return simularApi(
    rota('GET', '/api/health', { status: statusDoHealth, corpo: {} }),
    (url) => (url.startsWith('/api/') ? { corpo: [] } : undefined),
  )
}

function irPara(hash: string) {
  act(() => {
    window.location.hash = hash
    window.dispatchEvent(new HashChangeEvent('hashchange'))
  })
}

describe('App', () => {
  it('abre no painel e troca de tela pelo endereco', async () => {
    apiVazia(200)
    renderizar(<App />)

    expect(await screen.findByText('API no ar')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Painel de ocupação' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Painel' })).toHaveAttribute('aria-current', 'page')

    irPara('#/catalogo')
    expect(await screen.findByRole('heading', { name: 'Catálogo de recursos' })).toBeInTheDocument()
    irPara('#/reservas')
    expect(await screen.findByRole('heading', { name: 'Reservas' })).toBeInTheDocument()
    irPara('#/notificacoes')
    expect(await screen.findByRole('heading', { name: 'Notificações' })).toBeInTheDocument()
    irPara('#/inexistente')
    expect(await screen.findByRole('heading', { name: 'Painel de ocupação' })).toBeInTheDocument()
  })

  it('mostra a API fora do ar quando o health falha ou nao responde', async () => {
    apiVazia(503)
    const { unmount } = renderizar(<App />)
    expect(await screen.findByText('API fora do ar')).toBeInTheDocument()
    unmount()

    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
    renderizar(<App />)
    expect(await screen.findByText('API fora do ar')).toBeInTheDocument()
  })
})
