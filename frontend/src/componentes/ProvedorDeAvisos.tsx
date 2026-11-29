import { AnimatePresence, motion } from 'framer-motion'
import { CircleAlert, CircleCheck, X } from 'lucide-react'
import { useCallback, useMemo, useRef, useState, type ReactNode } from 'react'
import { AvisosContexto, type Avisos } from './avisosContexto'

type Aviso = { id: number; tipo: 'sucesso' | 'erro'; mensagem: string }

const DURACAO_MS = 4500

export default function ProvedorDeAvisos({ children }: { children: ReactNode }) {
  const [avisos, setAvisos] = useState<Aviso[]>([])
  const proximoId = useRef(0)

  const fechar = useCallback((id: number) => setAvisos((atuais) => atuais.filter((a) => a.id !== id)), [])

  const mostrar = useCallback(
    (tipo: Aviso['tipo'], mensagem: string) => {
      const id = ++proximoId.current
      setAvisos((atuais) => [...atuais.slice(-2), { id, tipo, mensagem }])
      window.setTimeout(() => fechar(id), DURACAO_MS)
    },
    [fechar],
  )

  const api = useMemo<Avisos>(
    () => ({ sucesso: (m) => mostrar('sucesso', m), erro: (m) => mostrar('erro', m) }),
    [mostrar],
  )

  return (
    <AvisosContexto.Provider value={api}>
      {children}
      <div className="avisos" role="status" aria-live="polite">
        <AnimatePresence initial={false}>
          {avisos.map((aviso) => (
            <motion.div
              key={aviso.id}
              layout
              className={`aviso aviso-${aviso.tipo}`}
              initial={{ opacity: 0, y: 16, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, x: 40, transition: { duration: 0.2 } }}
              transition={{ type: 'spring', stiffness: 420, damping: 32 }}
            >
              {aviso.tipo === 'sucesso' ? <CircleCheck size={18} /> : <CircleAlert size={18} />}
              <span>{aviso.mensagem}</span>
              <button className="aviso-fechar" aria-label="Fechar aviso" onClick={() => fechar(aviso.id)}>
                <X size={14} />
              </button>
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
    </AvisosContexto.Provider>
  )
}
