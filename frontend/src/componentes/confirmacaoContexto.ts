import { createContext, useContext } from 'react'

export type PedidoDeConfirmacao = {
  titulo: string
  mensagem: string
  textoConfirmar: string
  perigo?: boolean
}

export const ConfirmacaoContexto = createContext<((pedido: PedidoDeConfirmacao) => Promise<boolean>) | null>(null)

/** Abre um dialogo de confirmacao e resolve com a resposta. Substitui o window.confirm. */
export function useConfirmacao() {
  const confirmar = useContext(ConfirmacaoContexto)
  if (!confirmar) throw new Error('useConfirmacao precisa estar dentro de <ProvedorDeConfirmacao>.')
  return confirmar
}
