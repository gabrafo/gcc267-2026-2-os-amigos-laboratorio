import type { ReactNode } from 'react'

export type Tom = 'sucesso' | 'aviso' | 'perigo' | 'neutro' | 'destaque'

/** Etiqueta curta de estado, com um ponto colorido. */
export default function Selo({ tom, children }: { tom: Tom; children: ReactNode }) {
  return (
    <span className={`selo selo-${tom}`}>
      <span className="selo-ponto" />
      {children}
    </span>
  )
}
