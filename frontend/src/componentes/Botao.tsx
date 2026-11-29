import { motion, type HTMLMotionProps } from 'framer-motion'
import { LoaderCircle, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

type Variante = 'primario' | 'secundario' | 'perigo' | 'fantasma'

type Props = Omit<HTMLMotionProps<'button'>, 'children'> & {
  children?: ReactNode
  variante?: Variante
  icone?: LucideIcon
  carregando?: boolean
  pequeno?: boolean
}

export default function Botao({
  variante = 'primario',
  icone: Icone,
  carregando = false,
  pequeno = false,
  disabled,
  children,
  className = '',
  ...resto
}: Props) {
  const inativo = disabled || carregando
  return (
    <motion.button
      type="button"
      className={`botao botao-${variante} ${pequeno ? 'botao-pequeno' : ''} ${className}`}
      disabled={inativo}
      whileHover={inativo ? undefined : { y: -1 }}
      whileTap={inativo ? undefined : { scale: 0.97 }}
      transition={{ type: 'spring', stiffness: 500, damping: 30 }}
      {...resto}
    >
      {carregando ? <LoaderCircle className="girando" size={16} /> : Icone && <Icone size={16} />}
      {children}
    </motion.button>
  )
}
