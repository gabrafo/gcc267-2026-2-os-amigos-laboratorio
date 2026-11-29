import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { useState } from 'react'
import { describe, expect, it, vi } from 'vitest'
import { useConfirmacao } from './confirmacaoContexto'
import ProvedorDeConfirmacao from './ProvedorDeConfirmacao'

function Pergunta({ perigo = false }: { perigo?: boolean }) {
  const confirmar = useConfirmacao()
  const [resposta, setResposta] = useState('sem resposta')
  async function perguntar() {
    const sim = await confirmar({ titulo: 'Apagar?', mensagem: 'Não dá para desfazer.', textoConfirmar: 'Apagar', perigo })
    setResposta(sim ? 'sim' : 'nao')
  }
  return (
    <>
      <button onClick={perguntar}>perguntar</button>
      <output>{resposta}</output>
    </>
  )
}

function renderizar(perigo = false) {
  render(
    <ProvedorDeConfirmacao>
      <Pergunta perigo={perigo} />
    </ProvedorDeConfirmacao>,
  )
  fireEvent.click(screen.getByText('perguntar'))
}

describe('ProvedorDeConfirmacao', () => {
  it('resolve com sim ao confirmar', async () => {
    renderizar(true)
    expect(screen.getByRole('alertdialog')).toHaveTextContent('Não dá para desfazer.')
    expect(screen.getByText('Apagar')).toHaveFocus()
    fireEvent.click(screen.getByText('Apagar'))
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('sim'))
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
  })

  it('resolve com nao pelo botao Voltar', async () => {
    renderizar()
    fireEvent.click(screen.getByText('Voltar'))
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('nao'))
  })

  it('resolve com nao pela tecla Escape', async () => {
    renderizar()
    fireEvent.keyDown(window, { key: 'Enter' })
    expect(screen.getByRole('alertdialog')).toBeInTheDocument()
    fireEvent.keyDown(window, { key: 'Escape' })
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('nao'))
  })

  it('resolve com nao ao clicar fora do dialogo, e nao ao clicar dentro', async () => {
    renderizar()
    fireEvent.click(screen.getByRole('alertdialog'))
    expect(screen.getByRole('alertdialog')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('alertdialog').parentElement!)
    await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('nao'))
  })

  it('exige o provedor', () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    expect(() => render(<Pergunta />)).toThrow('useConfirmacao precisa estar dentro de <ProvedorDeConfirmacao>.')
  })
})
