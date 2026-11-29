import { createContext, useContext } from 'react'

export type Avisos = {
  sucesso: (mensagem: string) => void
  erro: (mensagem: string) => void
}

export const AvisosContexto = createContext<Avisos | null>(null)

/** Mostra um aviso flutuante, que some sozinho. */
export function useAvisos() {
  const avisos = useContext(AvisosContexto)
  if (!avisos) throw new Error('useAvisos precisa estar dentro de <ProvedorDeAvisos>.')
  return avisos
}
