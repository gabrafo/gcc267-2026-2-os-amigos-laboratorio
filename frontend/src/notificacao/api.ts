import { lerResposta } from '../compartilhado/http'

export type TipoNotificacao = 'RESERVA_CONFIRMADA' | 'RESERVA_CANCELADA' | 'RESERVA_CANCELADA_POR_MANUTENCAO'

export type Notificacao = {
  id: string
  destinatario: string
  tipo: TipoNotificacao
  mensagem: string
  reservaId: string
  enviadaEm: string
}

/** Historico do destinatario, da mais recente para a mais antiga (SPEC 0003). */
export async function notificacoesDe(destinatario: string): Promise<Notificacao[]> {
  return lerResposta(await fetch(`/api/notificacoes?destinatario=${encodeURIComponent(destinatario)}`))
}
