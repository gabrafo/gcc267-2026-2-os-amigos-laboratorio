// Conveniencias por navegador: lembrar quem esta usando. Tudo em try/catch, porque o armazenamento
// pode estar bloqueado (aba anonima, por exemplo), e a tela funciona sem ele.

const CHAVE_SOLICITANTE = 'reserva-de-laboratorios.solicitante'

export function solicitanteSalvo() {
  try {
    return localStorage.getItem(CHAVE_SOLICITANTE) ?? ''
  } catch {
    return ''
  }
}

export function salvarSolicitante(solicitante: string) {
  try {
    localStorage.setItem(CHAVE_SOLICITANTE, solicitante.trim())
  } catch {
    // Sem armazenamento, so nao lembra na proxima vez.
  }
}
