/** Linhas cinzas com brilho, enquanto os dados carregam. */
export default function Esqueleto({ linhas = 3 }: { linhas?: number }) {
  return (
    <div className="esqueleto" aria-busy="true" aria-label="Carregando">
      {Array.from({ length: linhas }, (_, i) => (
        <span key={i} className="esqueleto-linha" style={{ width: `${92 - i * 14}%` }} />
      ))}
    </div>
  )
}
