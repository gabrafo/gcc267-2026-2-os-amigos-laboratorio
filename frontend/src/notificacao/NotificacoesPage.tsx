import { AnimatePresence, motion } from 'framer-motion'
import { BellOff, CircleCheck, CircleX, Inbox, Search, Wrench, type LucideIcon } from 'lucide-react'
import { useCallback, useRef, useState, type FormEvent } from 'react'
import { formatarInstante, tempoRelativo } from '../compartilhado/formatacao'
import { mensagemDe } from '../compartilhado/http'
import { salvarSolicitante, solicitanteSalvo } from '../compartilhado/preferencias'
import { useAtualizacaoPeriodica } from '../compartilhado/useAtualizacaoPeriodica'
import Botao from '../componentes/Botao'
import Campo from '../componentes/Campo'
import Cartao from '../componentes/Cartao'
import Esqueleto from '../componentes/Esqueleto'
import EstadoVazio from '../componentes/EstadoVazio'
import Selo, { type Tom } from '../componentes/Selo'
import { notificacoesDe, type Notificacao, type TipoNotificacao } from './api'

const INTERVALO_MS = 4000

const APRESENTACAO: Record<TipoNotificacao, { nome: string; icone: LucideIcon; tom: Tom }> = {
  RESERVA_CONFIRMADA: { nome: 'Confirmada', icone: CircleCheck, tom: 'sucesso' },
  RESERVA_CANCELADA: { nome: 'Cancelada', icone: CircleX, tom: 'neutro' },
  RESERVA_CANCELADA_POR_MANUTENCAO: { nome: 'Manutenção', icone: Wrench, tom: 'aviso' },
}

/**
 * Historico de avisos de um destinatario (SPEC 0003). Os avisos chegam por evento, alguns segundos
 * depois da reserva, por isso a lista se atualiza sozinha enquanto a tela esta aberta.
 */
export default function NotificacoesPage() {
  const [digitado, setDigitado] = useState(solicitanteSalvo)
  const [destinatario, setDestinatario] = useState(solicitanteSalvo)
  const [notificacoes, setNotificacoes] = useState<Notificacao[] | null>(null)
  const [erro, setErro] = useState('')
  const [agora, setAgora] = useState(() => Date.now())
  const conhecidas = useRef(new Set<string>())
  const jaCarregou = useRef(false)
  const [novas, setNovas] = useState(new Set<string>())

  const carregar = useCallback(() => {
    if (!destinatario) return
    notificacoesDe(destinatario)
      .then((lista) => {
        // Na primeira carga nada e "novo"; depois, destaca o que chegou desde a ultima.
        const primeira = !jaCarregou.current
        jaCarregou.current = true
        const chegaram = lista.filter((n) => !conhecidas.current.has(n.id)).map((n) => n.id)
        chegaram.forEach((id) => conhecidas.current.add(id))
        if (!primeira && chegaram.length > 0) setNovas(new Set(chegaram))
        setNotificacoes(lista)
        setErro('')
        setAgora(Date.now())
      })
      .catch((e) => setErro(mensagemDe(e)))
  }, [destinatario])

  useAtualizacaoPeriodica(carregar, INTERVALO_MS, Boolean(destinatario))

  function ver(evento: FormEvent) {
    evento.preventDefault()
    const quem = digitado.trim().toLowerCase()
    if (!quem) return
    salvarSolicitante(quem)
    conhecidas.current = new Set()
    jaCarregou.current = false
    setNovas(new Set())
    setNotificacoes(null)
    setDestinatario(quem)
  }

  return (
    <div className="pagina">
      <div className="pagina-titulo">
        <h1>Notificações</h1>
        <p>Avisos de reservas confirmadas, canceladas ou afetadas por manutenção.</p>
      </div>

      <Cartao>
        <form className="formulario formulario-linha" onSubmit={ver}>
          <Campo rotulo="E-mail ou matrícula" largo>
            <input placeholder="voce@ufla.br" value={digitado} onChange={(e) => setDigitado(e.target.value)} />
          </Campo>
          <Botao type="submit" icone={Search} disabled={!digitado.trim()}>
            Ver avisos
          </Botao>
        </form>
      </Cartao>

      {destinatario && (
        <Cartao
          titulo={`Avisos de ${destinatario}`}
          descricao={
            notificacoes ? `${notificacoes.length} ${notificacoes.length === 1 ? 'aviso' : 'avisos'}` : undefined
          }
          acoes={
            <span className={`ao-vivo ${erro ? 'ao-vivo-erro' : ''}`}>
              <span className="ao-vivo-ponto" />
              {erro ? 'Sem conexão' : 'Atualizando sozinho'}
            </span>
          }
        >
          {erro && notificacoes === null ? (
            <EstadoVazio icone={BellOff} titulo="Não foi possível carregar">
              {erro}
            </EstadoVazio>
          ) : notificacoes === null ? (
            <Esqueleto linhas={3} />
          ) : notificacoes.length === 0 ? (
            <EstadoVazio icone={Inbox} titulo="Nenhum aviso por enquanto">
              Quando você fizer ou perder uma reserva, o aviso aparece aqui em alguns segundos.
            </EstadoVazio>
          ) : (
            <ol className="linha-do-tempo">
              <AnimatePresence initial={false}>
                {notificacoes.map((notificacao) => {
                  const { nome, icone: Icone, tom } = APRESENTACAO[notificacao.tipo]
                  return (
                    <motion.li
                      key={notificacao.id}
                      layout
                      className={`aviso-item aviso-item-${tom} ${novas.has(notificacao.id) ? 'aviso-item-novo' : ''}`}
                      initial={{ opacity: 0, y: -12, scale: 0.98 }}
                      animate={{ opacity: 1, y: 0, scale: 1 }}
                      transition={{ type: 'spring', stiffness: 380, damping: 30 }}
                    >
                      <span className="aviso-item-icone">
                        <Icone size={18} />
                      </span>
                      <div className="aviso-item-corpo">
                        <div className="aviso-item-topo">
                          <Selo tom={tom}>{nome}</Selo>
                          <time dateTime={notificacao.enviadaEm} title={formatarInstante(notificacao.enviadaEm)}>
                            {tempoRelativo(notificacao.enviadaEm, agora)}
                          </time>
                        </div>
                        <p>{notificacao.mensagem}</p>
                      </div>
                    </motion.li>
                  )
                })}
              </AnimatePresence>
            </ol>
          )}
        </Cartao>
      )}
    </div>
  )
}
