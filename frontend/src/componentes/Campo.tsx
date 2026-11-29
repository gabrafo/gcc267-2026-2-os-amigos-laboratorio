import type { ReactNode } from 'react'

/** Rotulo acima do controle. O controle vai como filho. */
export default function Campo({ rotulo, children, largo = false }: { rotulo: string; children: ReactNode; largo?: boolean }) {
  return (
    <label className={`campo ${largo ? 'campo-largo' : ''}`}>
      <span className="campo-rotulo">{rotulo}</span>
      {children}
    </label>
  )
}
