import { lerResposta } from '../compartilhado/http'

export type Perfil = 'DOCENTE' | 'DISCENTE' | 'TECNICO' | 'COORDENACAO'
export type EstadoReserva = 'CONFIRMADA' | 'CANCELADA'

export type Reserva = {
  id: string
  recursoId: string
  solicitante: string
  perfil: Perfil
  inicio: string
  fim: string
  estado: EstadoReserva
}

export type NovaReserva = Omit<Reserva, 'id' | 'estado'>

export const nomesDosPerfis: Record<Perfil, string> = {
  DOCENTE: 'Docente',
  DISCENTE: 'Discente',
  TECNICO: 'Técnico(a)',
  COORDENACAO: 'Coordenação',
}

export const nomesDosEstados: Record<EstadoReserva, string> = {
  CONFIRMADA: 'Confirmada',
  CANCELADA: 'Cancelada',
}

const URL = '/api/reservas'

export async function agendaDoRecurso(recursoId: string): Promise<Reserva[]> {
  return lerResposta(await fetch(`${URL}?recursoId=${encodeURIComponent(recursoId)}`))
}

export async function reservasDoSolicitante(solicitante: string): Promise<Reserva[]> {
  return lerResposta(await fetch(`${URL}?solicitante=${encodeURIComponent(solicitante)}`))
}

export async function solicitarReserva(nova: NovaReserva): Promise<Reserva> {
  const resposta = await fetch(URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(nova),
  })
  return lerResposta(resposta)
}

export async function cancelarReserva(id: string, solicitante: string): Promise<Reserva> {
  const resposta = await fetch(`${URL}/${id}/cancelamento`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ solicitante }),
  })
  return lerResposta(resposta)
}
