import { motion } from 'framer-motion'
import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

type Props = { icone: LucideIcon; titulo: string; children?: ReactNode }

export default function EstadoVazio({ icone: Icone, titulo, children }: Props) {
  return (
    <motion.div className="vazio" initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ duration: 0.3 }}>
      <span className="vazio-icone">
        <Icone size={22} />
      </span>
      <p className="vazio-titulo">{titulo}</p>
      {children && <p className="vazio-texto">{children}</p>}
    </motion.div>
  )
}
