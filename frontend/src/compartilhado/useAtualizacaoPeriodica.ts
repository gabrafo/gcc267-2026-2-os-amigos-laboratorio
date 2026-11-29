import { useEffect, useRef } from 'react'

/**
 * Chama a funcao agora e a cada intervalo, enquanto a aba estiver visivel. Usado nas telas que
 * mostram dados atualizados por eventos (notificacoes e painel), que chegam alguns segundos depois.
 */
export function useAtualizacaoPeriodica(atualizar: () => void, intervaloMs: number, ativo = true) {
  const ultima = useRef(atualizar)
  useEffect(() => {
    ultima.current = atualizar
  })

  useEffect(() => {
    if (!ativo) return
    ultima.current()
    const id = window.setInterval(() => {
      if (document.visibilityState === 'visible') ultima.current()
    }, intervaloMs)
    return () => window.clearInterval(id)
  }, [intervaloMs, ativo])
}
