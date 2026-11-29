const FUSO_DO_CAMPUS = 'America/Sao_Paulo'

/** "2026-10-20T14:00:00" -> "20/10/2026 14:00". A API envia o horario do campus, sem fuso. */
export function formatarHorario(dataHora: string) {
  const [data, hora] = dataHora.split('T')
  const [ano, mes, dia] = data.split('-')
  return `${dia}/${mes}/${ano} ${hora.slice(0, 5)}`
}

/** "2026-10-20T14:00:00" -> "14:00". */
export function formatarHora(dataHora: string) {
  return dataHora.split('T')[1].slice(0, 5)
}

/** "2026-10-20T14:00:00" -> "ter., 20 de out.". */
export function formatarDia(dataHora: string) {
  const [ano, mes, dia] = dataHora.split('T')[0].split('-').map(Number)
  return new Date(ano, mes - 1, dia).toLocaleDateString('pt-BR', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  })
}

/** Instante com fuso (ex.: enviadaEm), mostrado no horario do campus. */
export function formatarInstante(instante: string) {
  return new Date(instante).toLocaleString('pt-BR', {
    timeZone: FUSO_DO_CAMPUS,
    dateStyle: 'short',
    timeStyle: 'short',
  })
}

/** "agora", "há 3 min", "há 2 h", "há 4 dias". */
export function tempoRelativo(instante: string, agora = Date.now()) {
  const segundos = Math.max(0, Math.round((agora - new Date(instante).getTime()) / 1000))
  if (segundos < 45) return 'agora'
  const minutos = Math.round(segundos / 60)
  if (minutos < 60) return `há ${minutos} min`
  const horas = Math.round(minutos / 60)
  if (horas < 24) return `há ${horas} h`
  const dias = Math.round(horas / 24)
  return `há ${dias} ${dias === 1 ? 'dia' : 'dias'}`
}

/** Data de amanha, no formato do input date (aaaa-mm-dd). */
export function amanha() {
  const data = new Date()
  data.setDate(data.getDate() + 1)
  const mes = String(data.getMonth() + 1).padStart(2, '0')
  const dia = String(data.getDate()).padStart(2, '0')
  return `${data.getFullYear()}-${mes}-${dia}`
}
