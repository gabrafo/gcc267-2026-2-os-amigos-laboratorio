import { useEffect, useState } from 'react'

export type Rota = 'painel' | 'catalogo' | 'reservas' | 'notificacoes'

const ROTAS: Rota[] = ['painel', 'catalogo', 'reservas', 'notificacoes']
const INICIAL: Rota = 'painel'

function rotaDoEndereco(): Rota {
  const nome = window.location.hash.replace(/^#\/?/, '')
  return (ROTAS as string[]).includes(nome) ? (nome as Rota) : INICIAL
}

/** Rota atual, guardada no hash do endereco (#/reservas): o link pode ser compartilhado e o voltar funciona. */
export function useRota(): Rota {
  const [rota, setRota] = useState(rotaDoEndereco)
  useEffect(() => {
    const aoMudar = () => setRota(rotaDoEndereco())
    window.addEventListener('hashchange', aoMudar)
    return () => window.removeEventListener('hashchange', aoMudar)
  }, [])
  return rota
}

export function enderecoDe(rota: Rota) {
  return `#/${rota}`
}
