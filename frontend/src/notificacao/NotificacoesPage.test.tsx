import { act, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { salvarSolicitante, solicitanteSalvo } from '../compartilhado/preferencias'
import { rota, simularApi } from '../teste/apoio'
import type { Notificacao } from './api'
import NotificacoesPage from './NotificacoesPage'

const DA_ANA = '/api/notificacoes?destinatario=ana%40ufla.br'

function notificacao(id: string, tipo: Notificacao['tipo'], mensagem: string): Notificacao {
  return { id, destinatario: 'ana@ufla.br', tipo, mensagem, reservaId: 'x', enviadaEm: '2026-10-20T17:00:00Z' }
}

const confirmada = notificacao('n1', 'RESERVA_CONFIRMADA', 'Sua reserva foi confirmada.')
const cancelada = notificacao('n2', 'RESERVA_CANCELADA', 'Sua reserva foi cancelada.')
const manutencao = notificacao('n3', 'RESERVA_CANCELADA_POR_MANUTENCAO', 'O recurso entrou em manutenção.')

function buscar(quem: string) {
  fireEvent.change(screen.getByPlaceholderText('voce@ufla.br'), { target: { value: quem } })
  fireEvent.click(screen.getByText('Ver avisos'))
}

describe('NotificacoesPage', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('busca os avisos do destinatario e lembra quem buscou', async () => {
    simularApi(rota('GET', DA_ANA, { corpo: [manutencao, cancelada, confirmada] }))
    render(<NotificacoesPage />)
    expect(screen.queryByText('Avisos de ana@ufla.br')).not.toBeInTheDocument()

    buscar('  ANA@ufla.br ')
    expect(await screen.findByText('Sua reserva foi confirmada.')).toBeInTheDocument()
    expect(screen.getByText('Avisos de ana@ufla.br')).toBeInTheDocument()
    expect(screen.getByText('3 avisos')).toBeInTheDocument()
    expect(screen.getByText('Manutenção')).toBeInTheDocument()
    expect(solicitanteSalvo()).toBe('ana@ufla.br')
  })

  it('nao busca sem destinatario', () => {
    const fetch = simularApi()
    render(<NotificacoesPage />)
    fireEvent.submit(screen.getByText('Ver avisos').closest('form')!)
    expect(fetch).not.toHaveBeenCalled()
  })

  it('abre com o destinatario lembrado e avisa quando nao ha nada', async () => {
    salvarSolicitante('ana@ufla.br')
    simularApi(rota('GET', DA_ANA, { corpo: [] }))
    render(<NotificacoesPage />)
    expect(await screen.findByText('Nenhum aviso por enquanto')).toBeInTheDocument()
    expect(screen.getByText('0 avisos')).toBeInTheDocument()
  })

  it('avisa quando nao consegue carregar', async () => {
    salvarSolicitante('ana@ufla.br')
    simularApi(rota('GET', DA_ANA, { status: 503, corpo: { mensagem: 'Notificação fora do ar.' } }))
    render(<NotificacoesPage />)
    expect(await screen.findByText('Não foi possível carregar')).toBeInTheDocument()
    expect(screen.getByText('Sem conexão')).toBeInTheDocument()
  })

  it('destaca os avisos que chegam depois da primeira carga', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    salvarSolicitante('ana@ufla.br')
    let lista = [confirmada]
    simularApi(rota('GET', DA_ANA, () => ({ corpo: lista })))
    render(<NotificacoesPage />)
    expect(await screen.findByText('1 aviso')).toBeInTheDocument()
    expect(screen.getByText('Sua reserva foi confirmada.').closest('li')).not.toHaveClass('aviso-item-novo')

    lista = [cancelada, confirmada]
    await act(async () => {
      vi.advanceTimersByTime(4000)
    })
    expect(await screen.findByText('Sua reserva foi cancelada.')).toBeInTheDocument()
    expect(screen.getByText('Sua reserva foi cancelada.').closest('li')).toHaveClass('aviso-item-novo')
  })
})
