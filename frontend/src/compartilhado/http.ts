/** Le a resposta da API. Em erro, usa a mensagem do corpo ({ "mensagem": "..." }), que vem em portugues. */
export async function lerResposta<T>(resposta: Response): Promise<T> {
  if (!resposta.ok) {
    const erro = await resposta.json().catch(() => null)
    throw new Error(erro?.mensagem ?? 'Não foi possível falar com a API.')
  }
  return resposta.json()
}

export function mensagemDe(erro: unknown) {
  return erro instanceof Error ? erro.message : 'Erro inesperado.'
}
