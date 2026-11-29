import { act, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { rota, simularApi } from '../teste/apoio'
import type { Ocupacao } from './api'
import PainelPage from './PainelPage'

const OCUPACAO = '/api/painel/ocupacao'

const redes: Ocupacao = {
  recursoId: 'r1',
  nome: 'Laboratório de Redes',
  tipo: 'LABORATORIO',
  localizacao: 'DCC, sala 105',
  estado: 'DISPONIVEL',
  reservasFuturas: 1,
  proximaReserva: { inicio: '2026-10-20T14:00:00', fim: '2026-10-20T16:00:00' },
  horasReservadasNos7Dias: 2,
}

const osciloscopio: Ocupacao = {
  recursoId: 'r2',
  nome: 'Osciloscópio',
  tipo: 'EQUIPAMENTO',
  localizacao: 'DEG',
  estado: 'EM_MANUTENCAO',
  reservasFuturas: 0,
  proximaReserva: null,
  horasReservadasNos7Dias: 0,
}

const antigo: Ocupacao = { ...osciloscopio, recursoId: 'r3', nome: 'Projetor antigo', estado: 'BAIXADO' }

describe('PainelPage', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('mostra os indicadores e um cartao por recurso', async () => {
    simularApi(rota('GET', OCUPACAO, { corpo: [redes, osciloscopio, antigo] }))
    render(<PainelPage />)

    expect(await screen.findByText('Laboratório de Redes')).toBeInTheDocument()
    expect(screen.getByText('Recursos ativos')).toBeInTheDocument()
    expect(screen.getByText('reserva futura')).toBeInTheDocument()
    expect(screen.getAllByText('reservas futuras').length).toBeGreaterThan(0)
    expect(screen.getByText(/Próxima:/)).toHaveTextContent('14:00–16:00')
    expect(screen.getAllByText('Sem reservas futuras')).toHaveLength(2)
    expect(screen.getByText('Projetor antigo').closest('article')).toHaveClass('recurso-baixado')
    expect(screen.getByText(/^Atualizado/)).toBeInTheDocument()
  })

  it('avisa quando nao ha recursos', async () => {
    simularApi(rota('GET', OCUPACAO, { corpo: [] }))
    render(<PainelPage />)
    expect(await screen.findByText('Nenhum recurso no painel')).toBeInTheDocument()
  })

  it('avisa quando o painel esta fora do ar', async () => {
    simularApi(rota('GET', OCUPACAO, { status: 503, corpo: { mensagem: 'Painel indisponível.' } }))
    render(<PainelPage />)
    expect(await screen.findByText('O painel não respondeu')).toBeInTheDocument()
    expect(screen.getByText('Painel fora do ar')).toBeInTheDocument()
  })

  it('atualiza sozinho e so redesenha quando os dados mudam', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    let lista = [redes]
    const fetch = simularApi(rota('GET', OCUPACAO, () => ({ corpo: lista })))
    render(<PainelPage />)
    await screen.findByText('Laboratório de Redes')

    await act(async () => {
      vi.advanceTimersByTime(5000)
    })
    await waitFor(() => expect(fetch).toHaveBeenCalledTimes(2))

    lista = [redes, osciloscopio]
    await act(async () => {
      vi.advanceTimersByTime(5000)
    })
    expect(await screen.findByText('Osciloscópio')).toBeInTheDocument()
  })
})
