import { lerResposta } from '../compartilhado/http'
import type { EstadoOperacional, TipoRecurso } from '../catalogo/api'

/** Uma linha do read model de ocupacao (SPEC 0005). */
export type Ocupacao = {
  recursoId: string
  nome: string
  tipo: TipoRecurso
  localizacao: string
  estado: EstadoOperacional
  reservasFuturas: number
  proximaReserva: { inicio: string; fim: string } | null
  horasReservadasNos7Dias: number
}

export async function ocupacao(): Promise<Ocupacao[]> {
  return lerResposta(await fetch('/api/painel/ocupacao'))
}
