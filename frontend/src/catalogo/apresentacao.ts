import { FlaskConical, Microscope, Cpu, type LucideIcon } from 'lucide-react'
import type { Tom } from '../componentes/Selo'
import type { EstadoOperacional, TipoRecurso } from './api'

export const iconesDosTipos: Record<TipoRecurso, LucideIcon> = {
  LABORATORIO: FlaskConical,
  BANCADA: Microscope,
  EQUIPAMENTO: Cpu,
}

export const tonsDosEstados: Record<EstadoOperacional, Tom> = {
  DISPONIVEL: 'sucesso',
  EM_MANUTENCAO: 'aviso',
  BAIXADO: 'neutro',
}
