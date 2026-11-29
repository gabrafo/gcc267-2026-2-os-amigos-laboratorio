import { animate, useMotionValue, useTransform, motion } from 'framer-motion'
import { useEffect } from 'react'

/** Numero que conta ate o valor novo quando ele muda. */
export default function NumeroAnimado({ valor, casas = 0 }: { valor: number; casas?: number }) {
  const atual = useMotionValue(0)
  const texto = useTransform(atual, (v) => v.toLocaleString('pt-BR', { maximumFractionDigits: casas }))

  useEffect(() => {
    const controle = animate(atual, valor, { duration: 0.8, ease: [0.22, 1, 0.36, 1] })
    return () => controle.stop()
  }, [atual, valor])

  return <motion.span>{texto}</motion.span>
}
