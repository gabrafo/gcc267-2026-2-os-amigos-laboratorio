import { motion } from 'framer-motion'
import { CalendarRange, CircleCheck, Clock, LayoutGrid, ServerCrash, Wrench, type LucideIcon } from 'lucide-react'
import { useCallback, useRef, useState } from 'react'
import { nomesDosEstados, nomesDosTipos } from '../catalogo/api'
import { iconesDosTipos, tonsDosEstados } from '../catalogo/apresentacao'
import { formatarDia, formatarHora, tempoRelativo } from '../compartilhado/formatacao'
import { mensagemDe } from '../compartilhado/http'
import { useAtualizacaoPeriodica } from '../compartilhado/useAtualizacaoPeriodica'
import Cartao from '../componentes/Cartao'
import Esqueleto from '../componentes/Esqueleto'
import EstadoVazio from '../componentes/EstadoVazio'
import NumeroAnimado from '../componentes/NumeroAnimado'
import Selo from '../componentes/Selo'
import { ocupacao, type Ocupacao } from './api'

const INTERVALO_MS = 5000

/** Horas que um recurso pode ser reservado em 7 dias: 15 h por dia, das 07:00 as 22:00 (SPEC 0002). */
const HORAS_DISPONIVEIS_NOS_7_DIAS = 7 * 15

type Indicador = { nome: string; valor: number; casas?: number; icone: LucideIcon; sufixo?: string }

function indicadores(recursos: Ocupacao[]): Indicador[] {
  const ativos = recursos.filter((r) => r.estado !== 'BAIXADO')
  return [
    { nome: 'Recursos ativos', valor: ativos.length, icone: LayoutGrid },
    { nome: 'Disponíveis', valor: ativos.filter((r) => r.estado === 'DISPONIVEL').length, icone: CircleCheck },
    { nome: 'Em manutenção', valor: ativos.filter((r) => r.estado === 'EM_MANUTENCAO').length, icone: Wrench },
    { nome: 'Reservas futuras', valor: ativos.reduce((t, r) => t + r.reservasFuturas, 0), icone: CalendarRange },
    {
      nome: 'Horas em 7 dias',
      valor: ativos.reduce((t, r) => t + r.horasReservadasNos7Dias, 0),
      casas: 1,
      icone: Clock,
      sufixo: 'h',
    },
  ]
}

function CartaoDoRecurso({ recurso, ordem }: { recurso: Ocupacao; ordem: number }) {
  const Icone = iconesDosTipos[recurso.tipo]
  const percentual = Math.min(100, (recurso.horasReservadasNos7Dias / HORAS_DISPONIVEIS_NOS_7_DIAS) * 100)
  return (
    <motion.article
      layout
      className={`recurso ${recurso.estado === 'BAIXADO' ? 'recurso-baixado' : ''}`}
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.35, delay: Math.min(ordem, 8) * 0.04, ease: [0.22, 1, 0.36, 1] }}
    >
      <header className="recurso-topo">
        <span className="item-icone">
          <Icone size={18} />
        </span>
        <div className="item-principal">
          <strong>{recurso.nome}</strong>
          <span className="item-detalhe">
            {nomesDosTipos[recurso.tipo]} · {recurso.localizacao}
          </span>
        </div>
        <Selo tom={tonsDosEstados[recurso.estado]}>{nomesDosEstados[recurso.estado]}</Selo>
      </header>

      <div className="recurso-numeros">
        <div>
          <span className="recurso-numero">
            <NumeroAnimado valor={recurso.reservasFuturas} />
          </span>
          <span className="recurso-rotulo">{recurso.reservasFuturas === 1 ? 'reserva futura' : 'reservas futuras'}</span>
        </div>
        <div>
          <span className="recurso-numero">
            <NumeroAnimado valor={recurso.horasReservadasNos7Dias} casas={1} /> h
          </span>
          <span className="recurso-rotulo">nos próximos 7 dias</span>
        </div>
      </div>

      <div className="barra" title={`${percentual.toFixed(0)}% das ${HORAS_DISPONIVEIS_NOS_7_DIAS} h disponíveis`}>
        <motion.span
          className="barra-preenchida"
          initial={{ width: 0 }}
          animate={{ width: `${percentual}%` }}
          transition={{ duration: 0.8, ease: [0.22, 1, 0.36, 1] }}
        />
      </div>

      <p className="recurso-proxima">
        {recurso.proximaReserva ? (
          <>
            Próxima: <strong>{formatarDia(recurso.proximaReserva.inicio)}</strong>,{' '}
            {formatarHora(recurso.proximaReserva.inicio)}–{formatarHora(recurso.proximaReserva.fim)}
          </>
        ) : (
          'Sem reservas futuras'
        )}
      </p>
    </motion.article>
  )
}

/**
 * Ocupacao dos recursos, lida do read model do Painel (CQRS, SPEC 0005). Os dados chegam por eventos
 * do Catalogo e da Reserva, por isso a tela se atualiza sozinha; com esses servicos fora do ar, ela
 * continua mostrando os ultimos dados recebidos.
 */
export default function PainelPage() {
  const [recursos, setRecursos] = useState<Ocupacao[] | null>(null)
  const [erro, setErro] = useState('')
  const [atualizadoEm, setAtualizadoEm] = useState<string | null>(null)
  const [agora, setAgora] = useState(() => Date.now())
  const ultimaResposta = useRef('')

  const carregar = useCallback(() => {
    setAgora(Date.now())
    ocupacao()
      .then((lista) => {
        // So troca o estado quando os dados mudam, para nao reanimar os cartoes a cada consulta.
        const texto = JSON.stringify(lista)
        if (texto !== ultimaResposta.current) {
          ultimaResposta.current = texto
          setRecursos(lista)
        }
        setErro('')
        setAtualizadoEm(new Date().toISOString())
      })
      .catch((e) => setErro(mensagemDe(e)))
  }, [])

  useAtualizacaoPeriodica(carregar, INTERVALO_MS)

  return (
    <div className="pagina">
      <div className="pagina-titulo pagina-titulo-com-acao">
        <div>
          <h1>Painel de ocupação</h1>
          <p>Estado e ocupação de cada recurso nos próximos 7 dias.</p>
        </div>
        <span className={`ao-vivo ${erro ? 'ao-vivo-erro' : ''}`}>
          <span className="ao-vivo-ponto" />
          {erro ? 'Painel fora do ar' : atualizadoEm ? `Atualizado ${tempoRelativo(atualizadoEm, agora)}` : 'Carregando'}
        </span>
      </div>

      {recursos === null ? (
        erro ? (
          <Cartao>
            <EstadoVazio icone={ServerCrash} titulo="O painel não respondeu">
              {erro} As outras telas continuam funcionando.
            </EstadoVazio>
          </Cartao>
        ) : (
          <Cartao>
            <Esqueleto linhas={4} />
          </Cartao>
        )
      ) : (
        <>
          <div className="indicadores">
            {indicadores(recursos).map(({ nome, valor, casas, icone: Icone, sufixo }, i) => (
              <motion.div
                key={nome}
                className="indicador"
                initial={{ opacity: 0, y: 10 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.35, delay: i * 0.05 }}
              >
                <span className="indicador-icone">
                  <Icone size={18} />
                </span>
                <span className="indicador-valor">
                  <NumeroAnimado valor={valor} casas={casas} />
                  {sufixo && <small> {sufixo}</small>}
                </span>
                <span className="indicador-nome">{nome}</span>
              </motion.div>
            ))}
          </div>

          {recursos.length === 0 ? (
            <Cartao>
              <EstadoVazio icone={LayoutGrid} titulo="Nenhum recurso no painel">
                Os recursos cadastrados no catálogo aparecem aqui em alguns segundos.
              </EstadoVazio>
            </Cartao>
          ) : (
            <div className="grade-recursos">
              {recursos.map((recurso, i) => (
                <CartaoDoRecurso key={recurso.recursoId} recurso={recurso} ordem={i} />
              ))}
            </div>
          )}
        </>
      )}
    </div>
  )
}
