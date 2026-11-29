import { motion } from 'framer-motion'
import type { ReactNode } from 'react'

type Props = {
  titulo?: ReactNode
  descricao?: ReactNode
  acoes?: ReactNode
  children: ReactNode
  className?: string
}

/** Superficie com titulo opcional. Entra com um leve deslize para cima. */
export default function Cartao({ titulo, descricao, acoes, children, className = '' }: Props) {
  return (
    <motion.section
      className={`cartao ${className}`}
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
    >
      {(titulo || acoes) && (
        <header className="cartao-cabecalho">
          <div>
            {titulo && <h2>{titulo}</h2>}
            {descricao && <p className="cartao-descricao">{descricao}</p>}
          </div>
          {acoes && <div className="cartao-acoes">{acoes}</div>}
        </header>
      )}
      {children}
    </motion.section>
  )
}
