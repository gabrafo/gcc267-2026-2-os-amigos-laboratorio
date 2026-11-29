import { AnimatePresence, motion } from 'framer-motion'
import { Bell, CalendarClock, ChartColumn, LayoutGrid, type LucideIcon } from 'lucide-react'
import { useState } from 'react'
import './App.css'
import CatalogoPage from './catalogo/CatalogoPage'
import { useAtualizacaoPeriodica } from './compartilhado/useAtualizacaoPeriodica'
import { enderecoDe, useRota, type Rota } from './navegacao'
import NotificacoesPage from './notificacao/NotificacoesPage'
import PainelPage from './painel/PainelPage'
import ReservaPage from './reserva/ReservaPage'

type StatusApi = 'verificando' | 'online' | 'offline'

const ABAS: { rota: Rota; nome: string; icone: LucideIcon }[] = [
  { rota: 'painel', nome: 'Painel', icone: ChartColumn },
  { rota: 'catalogo', nome: 'Catálogo', icone: LayoutGrid },
  { rota: 'reservas', nome: 'Reservas', icone: CalendarClock },
  { rota: 'notificacoes', nome: 'Notificações', icone: Bell },
]

const NOMES_DO_STATUS: Record<StatusApi, string> = {
  verificando: 'Verificando API',
  online: 'API no ar',
  offline: 'API fora do ar',
}

function Tela({ rota }: { rota: Rota }) {
  switch (rota) {
    case 'painel':
      return <PainelPage />
    case 'catalogo':
      return <CatalogoPage />
    case 'reservas':
      return <ReservaPage />
    case 'notificacoes':
      return <NotificacoesPage />
  }
}

function App() {
  const rota = useRota()
  const [statusApi, setStatusApi] = useState<StatusApi>('verificando')

  useAtualizacaoPeriodica(() => {
    fetch('/api/health')
      .then((resposta) => setStatusApi(resposta.ok ? 'online' : 'offline'))
      .catch(() => setStatusApi('offline'))
  }, 15_000)

  return (
    <>
      <header className="topo">
        <div className="topo-conteudo">
          <a className="marca" href={enderecoDe('painel')}>
            <span className="marca-logo" aria-hidden="true">
              <CalendarClock size={18} />
            </span>
            <span>
              <strong>Reserva de Laboratórios</strong>
              <small>Departamento · UFLA</small>
            </span>
          </a>

          <nav className="abas" aria-label="Telas">
            {ABAS.map(({ rota: destino, nome, icone: Icone }) => (
              <a
                key={destino}
                href={enderecoDe(destino)}
                className={`aba ${rota === destino ? 'aba-ativa' : ''}`}
                aria-current={rota === destino ? 'page' : undefined}
              >
                {rota === destino && (
                  <motion.span
                    className="aba-indicador"
                    layoutId="aba-indicador"
                    transition={{ type: 'spring', stiffness: 500, damping: 38 }}
                  />
                )}
                <Icone size={16} />
                <span className="aba-nome">{nome}</span>
              </a>
            ))}
          </nav>

          <span className={`status status-${statusApi}`} title={NOMES_DO_STATUS[statusApi]}>
            <span className="status-ponto" />
            <span className="status-nome">{NOMES_DO_STATUS[statusApi]}</span>
          </span>
        </div>
      </header>

      <main className="conteudo">
        <AnimatePresence mode="wait">
          <motion.div
            key={rota}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
          >
            <Tela rota={rota} />
          </motion.div>
        </AnimatePresence>
      </main>
    </>
  )
}

export default App
