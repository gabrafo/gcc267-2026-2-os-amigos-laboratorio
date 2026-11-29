import { AnimatePresence, motion } from 'framer-motion'
import { CalendarCheck, CalendarX2, Info, RefreshCw, Search, UserRound, X } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { listarRecursos, nomesDosEstados as nomesDosEstadosDoRecurso, nomesDosTipos, type Recurso } from '../catalogo/api'
import { iconesDosTipos } from '../catalogo/apresentacao'
import { amanha, formatarDia, formatarHora, formatarHorario } from '../compartilhado/formatacao'
import { mensagemDe } from '../compartilhado/http'
import { salvarSolicitante, solicitanteSalvo } from '../compartilhado/preferencias'
import { useAvisos } from '../componentes/avisosContexto'
import Botao from '../componentes/Botao'
import Campo from '../componentes/Campo'
import Cartao from '../componentes/Cartao'
import { useConfirmacao } from '../componentes/confirmacaoContexto'
import Esqueleto from '../componentes/Esqueleto'
import EstadoVazio from '../componentes/EstadoVazio'
import Selo from '../componentes/Selo'
import {
  agendaDoRecurso,
  cancelarReserva,
  nomesDosEstados,
  nomesDosPerfis,
  reservasDoSolicitante,
  solicitarReserva,
  type Perfil,
  type Reserva,
} from './api'

function mesmaPessoa(a: string, b: string) {
  return a.trim().toLowerCase() === b.trim().toLowerCase()
}

/** Agrupa as reservas pelo dia de inicio, mantendo a ordem da API (por inicio). */
function porDia(reservas: Reserva[]) {
  const grupos = new Map<string, Reserva[]>()
  for (const reserva of reservas) {
    const dia = reserva.inicio.split('T')[0]
    grupos.set(dia, [...(grupos.get(dia) ?? []), reserva])
  }
  return [...grupos.entries()]
}

type ListaProps = {
  reservas: Reserva[]
  solicitante: string
  nomeDoRecurso?: (id: string) => string
  aoCancelar: (reserva: Reserva) => void
}

function ListaDeReservas({ reservas, solicitante, nomeDoRecurso, aoCancelar }: ListaProps) {
  return (
    <div className="agenda">
      {porDia(reservas).map(([dia, doDia]) => (
        <div key={dia} className="agenda-dia">
          <h3 className="agenda-data">{formatarDia(`${dia}T00:00`)}</h3>
          <ul className="lista">
            <AnimatePresence initial={false}>
              {doDia.map((reserva) => {
                const cancelada = reserva.estado === 'CANCELADA'
                return (
                  <motion.li
                    key={reserva.id}
                    layout
                    className={`item ${cancelada ? 'item-cancelado' : ''}`}
                    initial={{ opacity: 0, y: 8 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0 }}
                    transition={{ duration: 0.25 }}
                  >
                    <span className="horario">
                      {formatarHora(reserva.inicio)}
                      <span>–</span>
                      {formatarHora(reserva.fim)}
                    </span>
                    <div className="item-principal">
                      <strong>{nomeDoRecurso ? nomeDoRecurso(reserva.recursoId) : reserva.solicitante}</strong>
                      <span className="item-detalhe">
                        {nomeDoRecurso ? `${reserva.solicitante} · ` : ''}
                        {nomesDosPerfis[reserva.perfil]}
                      </span>
                    </div>
                    <Selo tom={cancelada ? 'neutro' : 'sucesso'}>{nomesDosEstados[reserva.estado]}</Selo>
                    <div className="item-acoes">
                      {!cancelada && mesmaPessoa(reserva.solicitante, solicitante) && (
                        <Botao pequeno variante="fantasma" icone={X} onClick={() => aoCancelar(reserva)}>
                          Cancelar
                        </Botao>
                      )}
                    </div>
                  </motion.li>
                )
              })}
            </AnimatePresence>
          </ul>
        </div>
      ))}
    </div>
  )
}

export default function ReservaPage() {
  const avisos = useAvisos()
  const confirmar = useConfirmacao()

  const [recursos, setRecursos] = useState<Recurso[]>([])
  const [recursoId, setRecursoId] = useState('')
  const [agenda, setAgenda] = useState<Reserva[] | null>(null)
  const [minhas, setMinhas] = useState<Reserva[] | null>(null)

  const [solicitante, setSolicitante] = useState(solicitanteSalvo)
  const [perfil, setPerfil] = useState<Perfil>('DOCENTE')
  const [data, setData] = useState(amanha)
  const [horaInicio, setHoraInicio] = useState('14:00')
  const [horaFim, setHoraFim] = useState('16:00')
  const [enviando, setEnviando] = useState(false)

  // Recarrega ao abrir a lista, para enxergar recursos cadastrados no catalogo depois que a tela abriu.
  const carregarRecursos = useCallback(() => {
    listarRecursos()
      .then((lista) => {
        setRecursos(lista)
        setRecursoId((atual) => atual || (lista.find((r) => r.estado === 'DISPONIVEL') ?? lista[0])?.id || '')
      })
      .catch((e) => avisos.erro(mensagemDe(e)))
  }, [avisos])

  useEffect(carregarRecursos, [carregarRecursos])

  function escolherRecurso(id: string) {
    setAgenda(null)
    setRecursoId(id)
  }

  useEffect(() => {
    if (!recursoId) return
    agendaDoRecurso(recursoId)
      .then(setAgenda)
      .catch((e) => avisos.erro(mensagemDe(e)))
  }, [recursoId, avisos])

  const buscarMinhas = useCallback(
    async (quem: string) => {
      if (!quem.trim()) return
      try {
        setMinhas(await reservasDoSolicitante(quem))
        salvarSolicitante(quem)
      } catch (e) {
        avisos.erro(mensagemDe(e))
      }
    },
    [avisos],
  )

  // Quem ja usou a tela antes ve as proprias reservas ao abrir.
  useEffect(() => {
    const salvo = solicitanteSalvo()
    if (!salvo) return
    reservasDoSolicitante(salvo)
      .then(setMinhas)
      .catch((e) => avisos.erro(mensagemDe(e)))
  }, [avisos])

  async function atualizarListas() {
    if (recursoId) setAgenda(await agendaDoRecurso(recursoId))
    if (solicitante.trim()) setMinhas(await reservasDoSolicitante(solicitante))
  }

  async function solicitar(evento: FormEvent) {
    evento.preventDefault()
    setEnviando(true)
    try {
      await solicitarReserva({
        recursoId,
        solicitante,
        perfil,
        inicio: `${data}T${horaInicio}`,
        fim: `${data}T${horaFim}`,
      })
      salvarSolicitante(solicitante)
      avisos.sucesso('Reserva confirmada. O aviso chega em Notificações em instantes.')
      await atualizarListas()
    } catch (e) {
      avisos.erro(mensagemDe(e))
    } finally {
      setEnviando(false)
    }
  }

  async function cancelar(reserva: Reserva) {
    const sim = await confirmar({
      titulo: 'Cancelar esta reserva?',
      mensagem: `Reserva de ${formatarHorario(reserva.inicio)} às ${formatarHora(reserva.fim)}. O horário fica livre para outras pessoas.`,
      textoConfirmar: 'Cancelar reserva',
      perigo: true,
    })
    if (!sim) return
    try {
      await cancelarReserva(reserva.id, solicitante)
      avisos.sucesso('Reserva cancelada.')
      await atualizarListas()
    } catch (e) {
      avisos.erro(mensagemDe(e))
    }
  }

  const recursoAtual = recursos.find((r) => r.id === recursoId)
  const nomeDoRecurso = useMemo(() => {
    const nomes = new Map(recursos.map((r) => [r.id, r.nome]))
    return (id: string) => nomes.get(id) ?? 'Recurso removido'
  }, [recursos])
  const IconeDoRecurso = recursoAtual ? iconesDosTipos[recursoAtual.tipo] : CalendarCheck

  return (
    <div className="pagina">
      <div className="pagina-titulo">
        <h1>Reservas</h1>
        <p>Reserve um recurso, veja a agenda dele e acompanhe as suas reservas.</p>
      </div>

      <div className="grade-duas">
        <Cartao titulo="Nova reserva">
          <form className="formulario formulario-coluna" onSubmit={solicitar}>
            <Campo rotulo="Recurso" largo>
              <select value={recursoId} onFocus={carregarRecursos} onChange={(e) => escolherRecurso(e.target.value)}>
                {recursos.length === 0 && <option value="">Cadastre um recurso no catálogo</option>}
                {recursos.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.nome} · {nomesDosTipos[r.tipo]}
                    {r.estado !== 'DISPONIVEL' ? ` (${nomesDosEstadosDoRecurso[r.estado].toLowerCase()})` : ''}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo rotulo="E-mail ou matrícula" largo>
              <input
                placeholder="voce@ufla.br"
                value={solicitante}
                onChange={(e) => setSolicitante(e.target.value)}
                onBlur={() => buscarMinhas(solicitante)}
              />
            </Campo>
            <Campo rotulo="Perfil">
              <select value={perfil} onChange={(e) => setPerfil(e.target.value as Perfil)}>
                {Object.entries(nomesDosPerfis).map(([valor, nome]) => (
                  <option key={valor} value={valor}>
                    {nome}
                  </option>
                ))}
              </select>
            </Campo>
            <Campo rotulo="Data">
              <input type="date" value={data} onChange={(e) => setData(e.target.value)} />
            </Campo>
            <Campo rotulo="Início">
              <input type="time" value={horaInicio} onChange={(e) => setHoraInicio(e.target.value)} />
            </Campo>
            <Campo rotulo="Fim">
              <input type="time" value={horaFim} onChange={(e) => setHoraFim(e.target.value)} />
            </Campo>
            <p className="dica">
              <Info size={14} />
              Entre 07:00 e 22:00, de 30 min a 4 h, com pelo menos 1 h de antecedência.
            </p>
            <Botao
              type="submit"
              icone={CalendarCheck}
              carregando={enviando}
              disabled={!recursoId || !solicitante.trim() || !data}
              className="formulario-enviar"
            >
              Reservar
            </Botao>
          </form>
        </Cartao>

        <Cartao
          titulo={
            <span className="titulo-com-icone">
              <IconeDoRecurso size={18} />
              Agenda {recursoAtual ? `de ${recursoAtual.nome}` : ''}
            </span>
          }
          descricao={recursoAtual?.localizacao}
        >
          {!recursoId ? (
            <EstadoVazio icone={CalendarCheck} titulo="Escolha um recurso">
              A agenda dele aparece aqui.
            </EstadoVazio>
          ) : agenda === null ? (
            <Esqueleto />
          ) : agenda.length === 0 ? (
            <EstadoVazio icone={CalendarCheck} titulo="Agenda livre">
              Nenhuma reserva para este recurso.
            </EstadoVazio>
          ) : (
            <ListaDeReservas reservas={agenda} solicitante={solicitante} aoCancelar={cancelar} />
          )}
        </Cartao>
      </div>

      <Cartao
        titulo="Minhas reservas"
        descricao={solicitante.trim() ? solicitante.trim().toLowerCase() : 'Informe seu e-mail ou matrícula'}
        acoes={
          <Botao
            pequeno
            variante="secundario"
            icone={minhas ? RefreshCw : Search}
            disabled={!solicitante.trim()}
            onClick={() => buscarMinhas(solicitante)}
          >
            {minhas ? 'Atualizar' : 'Buscar'}
          </Botao>
        }
      >
        {minhas === null ? (
          <EstadoVazio icone={UserRound} titulo="Quem é você?">
            Preencha o e-mail ou a matrícula no formulário para ver as suas reservas.
          </EstadoVazio>
        ) : minhas.length === 0 ? (
          <EstadoVazio icone={CalendarX2} titulo="Nenhuma reserva">
            As reservas que você fizer aparecem aqui.
          </EstadoVazio>
        ) : (
          <ListaDeReservas reservas={minhas} solicitante={solicitante} nomeDoRecurso={nomeDoRecurso} aoCancelar={cancelar} />
        )}
      </Cartao>
    </div>
  )
}
