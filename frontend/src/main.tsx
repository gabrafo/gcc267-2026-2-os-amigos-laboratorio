import { MotionConfig } from 'framer-motion'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'
import ProvedorDeAvisos from './componentes/ProvedorDeAvisos.tsx'
import ProvedorDeConfirmacao from './componentes/ProvedorDeConfirmacao.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {/* Quem pediu menos movimento no sistema operacional recebe as telas sem animacao. */}
    <MotionConfig reducedMotion="user">
      <ProvedorDeAvisos>
        <ProvedorDeConfirmacao>
          <App />
        </ProvedorDeConfirmacao>
      </ProvedorDeAvisos>
    </MotionConfig>
  </StrictMode>,
)
