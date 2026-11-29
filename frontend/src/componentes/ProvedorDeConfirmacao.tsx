import { AnimatePresence, motion } from 'framer-motion'
import { TriangleAlert } from 'lucide-react'
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import Botao from './Botao'
import { ConfirmacaoContexto, type PedidoDeConfirmacao } from './confirmacaoContexto'

type Pendente = PedidoDeConfirmacao & { responder: (sim: boolean) => void }

export default function ProvedorDeConfirmacao({ children }: { children: ReactNode }) {
  const [pendente, setPendente] = useState<Pendente | null>(null)
  const botaoConfirmar = useRef<HTMLButtonElement>(null)

  const confirmar = useCallback(
    (pedido: PedidoDeConfirmacao) =>
      new Promise<boolean>((resolver) => setPendente({ ...pedido, responder: resolver })),
    [],
  )

  const responder = useCallback(
    (sim: boolean) => {
      pendente?.responder(sim)
      setPendente(null)
    },
    [pendente],
  )

  useEffect(() => {
    if (!pendente) return
    botaoConfirmar.current?.focus()
    const aoTeclar = (evento: KeyboardEvent) => {
      if (evento.key === 'Escape') responder(false)
    }
    window.addEventListener('keydown', aoTeclar)
    return () => window.removeEventListener('keydown', aoTeclar)
  }, [pendente, responder])

  return (
    <ConfirmacaoContexto.Provider value={confirmar}>
      {children}
      <AnimatePresence>
        {pendente && (
          <motion.div
            className="dialogo-fundo"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={() => responder(false)}
          >
            <motion.div
              className="dialogo"
              role="alertdialog"
              aria-modal="true"
              aria-labelledby="dialogo-titulo"
              initial={{ opacity: 0, scale: 0.94, y: 12 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.96, y: 6 }}
              transition={{ type: 'spring', stiffness: 420, damping: 32 }}
              onClick={(evento) => evento.stopPropagation()}
            >
              {pendente.perigo && (
                <span className="dialogo-icone">
                  <TriangleAlert size={20} />
                </span>
              )}
              <h2 id="dialogo-titulo">{pendente.titulo}</h2>
              <p>{pendente.mensagem}</p>
              <div className="dialogo-acoes">
                <Botao variante="secundario" onClick={() => responder(false)}>
                  Voltar
                </Botao>
                <Botao
                  ref={botaoConfirmar}
                  variante={pendente.perigo ? 'perigo' : 'primario'}
                  onClick={() => responder(true)}
                >
                  {pendente.textoConfirmar}
                </Botao>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </ConfirmacaoContexto.Provider>
  )
}
