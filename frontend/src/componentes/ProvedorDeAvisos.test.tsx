import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useAvisos } from './avisosContexto'
import ProvedorDeAvisos from './ProvedorDeAvisos'

function Disparador() {
  const avisos = useAvisos()
  return (
    <>
      <button onClick={() => avisos.sucesso('Salvo.')}>sucesso</button>
      <button onClick={() => avisos.erro('Falhou.')}>erro</button>
    </>
  )
}

describe('ProvedorDeAvisos', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('mostra avisos de sucesso e de erro e fecha pelo botao', async () => {
    render(
      <ProvedorDeAvisos>
        <Disparador />
      </ProvedorDeAvisos>,
    )
    fireEvent.click(screen.getByText('sucesso'))
    fireEvent.click(screen.getByText('erro'))
    expect(screen.getByText('Salvo.')).toBeInTheDocument()
    expect(screen.getByText('Falhou.')).toBeInTheDocument()

    fireEvent.click(screen.getAllByLabelText('Fechar aviso')[0])
    await waitFor(() => expect(screen.queryByText('Salvo.')).not.toBeInTheDocument())
  })

  it('mantem no maximo tres avisos', async () => {
    render(
      <ProvedorDeAvisos>
        <Disparador />
      </ProvedorDeAvisos>,
    )
    for (let i = 0; i < 4; i++) fireEvent.click(screen.getByText('erro'))
    await waitFor(() => expect(screen.getAllByText('Falhou.')).toHaveLength(3))
  })

  it('some sozinho depois de alguns segundos', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    render(
      <ProvedorDeAvisos>
        <Disparador />
      </ProvedorDeAvisos>,
    )
    fireEvent.click(screen.getByText('sucesso'))
    act(() => {
      vi.advanceTimersByTime(5000)
    })
    await waitFor(() => expect(screen.queryByText('Salvo.')).not.toBeInTheDocument())
  })

  it('exige o provedor', () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    expect(() => render(<Disparador />)).toThrow('useAvisos precisa estar dentro de <ProvedorDeAvisos>.')
  })
})
