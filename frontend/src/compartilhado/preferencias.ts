// Conveniencias por navegador: lembrar quem esta usando. Tudo em try/catch, porque o armazenamento
// pode estar bloqueado (aba anonima, por exemplo), e a tela funciona sem ele.

const CHAVE_SOLICITANTE = 'reserva-de-laboratorios.solicitante'

// So guarda o que tem formato de e-mail ou de matricula, com ate 100 caracteres (o limite da API).
const FORMATO_DO_SOLICITANTE = /^[\w.+-]{1,64}(@[\w-]+(\.[\w-]+)+)?$/

export function solicitanteSalvo() {
  try {
    return localStorage.getItem(CHAVE_SOLICITANTE) ?? ''
  } catch {
    return ''
  }
}

export function salvarSolicitante(solicitante: string) {
  const valor = solicitante.trim()
  if (valor.length > 100 || !FORMATO_DO_SOLICITANTE.test(valor)) return
  try {
    localStorage.setItem(CHAVE_SOLICITANTE, valor)
  } catch {
    // Sem armazenamento, so nao lembra na proxima vez.
  }
}
