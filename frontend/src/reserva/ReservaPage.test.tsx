import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { Recurso } from '../catalogo/api'
import { salvarSolicitante, solicitanteSalvo } from '../compartilhado/preferencias'
import { renderizar, rota, simularApi } from '../teste/apoio'
import type { Reserva } from './api'
import ReservaPage from './ReservaPage'

const RECURSOS = '/api/catalogo/recursos'
const RESERVAS = '/api/reservas'
const AGENDA_R1 = `${RESERVAS}?recursoId=r1`
const AGENDA_R2 = `${RESERVAS}?recursoId=r2`
const DA_ANA = `${RESERVAS}?solicitante=ana%40ufla.br`

const redes: Recurso = {
  id: 'r1',
  nome: 'Laboratório de Redes',
  tipo: 'LABORATORIO',
  localizacao: 'DCC, sala 105',
  capacidade: 30,
  estado: 'DISPONIVEL',
}
const osciloscopio: Recurso = {
  id: 'r2',
  nome: 'Osciloscópio',
  tipo: 'EQUIPAMENTO',
  localizacao: 'DEG',
  capacidade: 1,
  estado: 'EM_MANUTENCAO',
}

function reserva(id: string, solicitante: string, inicio: string, fim: string, estado: Reserva['estado'] = 'CONFIRMADA'): Reserva {
  return { id, recursoId: 'r1', solicitante, perfil: 'DOCENTE', inicio, fim, estado }
}

const daAna = reserva('a1', 'ana@ufla.br', '2026-10-20T14:00:00', '2026-10-20T16:00:00')
const doBruno = reserva('b1', 'bruno@ufla.br', '2026-10-20T16:00:00', '2026-10-20T18:00:00')
const canceladaDaAna = reserva('a2', 'ana@ufla.br', '2026-10-21T08:00:00', '2026-10-21T09:00:00', 'CANCELADA')

function campoSolicitante() {
  return screen.getByPlaceholderText('voce@ufla.br')
}

describe('ReservaPage', () => {
  it('escolhe o primeiro recurso disponivel e mostra a agenda dele', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [osciloscopio, redes] }),
      rota('GET', AGENDA_R1, { corpo: [daAna, doBruno, canceladaDaAna] }),
      rota('GET', AGENDA_R2, { corpo: [] }),
    )
    renderizar(<ReservaPage />)

    expect(await screen.findByText('Agenda de Laboratório de Redes')).toBeInTheDocument()
    expect(await screen.findByText('bruno@ufla.br')).toBeInTheDocument()
    expect(screen.getByRole('option', { name: /Osciloscópio · Equipamento \(em manutenção\)/ })).toBeInTheDocument()
    expect(screen.getByText('Quem é você?')).toBeInTheDocument()
    expect(screen.queryByText('Cancelar')).not.toBeInTheDocument()

    fireEvent.change(screen.getAllByRole('combobox')[0], { target: { value: 'r2' } })
    expect(await screen.findByText('Agenda livre')).toBeInTheDocument()
  })

  it('avisa quando nao ha recursos e quando o catalogo esta fora', async () => {
    simularApi(rota('GET', RECURSOS, { status: 503, corpo: { mensagem: 'Catálogo fora do ar.' } }))
    renderizar(<ReservaPage />)
    expect(await screen.findByText('Catálogo fora do ar.')).toBeInTheDocument()
    expect(screen.getByText('Escolha um recurso')).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'Cadastre um recurso no catálogo' })).toBeInTheDocument()
    expect(screen.getByText('Reservar').closest('button')).toBeDisabled()
  })

  it('mostra as reservas de quem ja usou a tela', async () => {
    salvarSolicitante('ana@ufla.br')
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, { corpo: [daAna] }),
      rota('GET', DA_ANA, { corpo: [daAna, canceladaDaAna, { ...daAna, id: 'a3', recursoId: 'sumiu' }] }),
    )
    renderizar(<ReservaPage />)

    const minhas = (await screen.findByText('Minhas reservas')).closest('section')!
    expect(await within(minhas).findByText('Recurso removido')).toBeInTheDocument()
    expect(within(minhas).getAllByText('Laboratório de Redes')).toHaveLength(2)
    expect(within(minhas).getAllByText('Cancelar')).toHaveLength(2)
    expect(within(minhas).getByText('Atualizar')).toBeInTheDocument()
  })

  it('busca as reservas ao sair do campo e quando nao ha nenhuma', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, { corpo: [] }),
      rota('GET', DA_ANA, { corpo: [] }),
    )
    renderizar(<ReservaPage />)
    await screen.findByText('Agenda livre')

    fireEvent.blur(campoSolicitante())
    fireEvent.change(campoSolicitante(), { target: { value: 'ana@ufla.br' } })
    fireEvent.blur(campoSolicitante())
    expect(await screen.findByText('Nenhuma reserva')).toBeInTheDocument()
    expect(solicitanteSalvo()).toBe('ana@ufla.br')
  })

  it('mostra o erro ao buscar as reservas do solicitante', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, { corpo: [] }),
      rota('GET', DA_ANA, { status: 503, corpo: { mensagem: 'Reserva fora do ar.' } }),
    )
    renderizar(<ReservaPage />)
    await screen.findByText('Agenda livre')
    fireEvent.change(campoSolicitante(), { target: { value: 'ana@ufla.br' } })
    fireEvent.click(screen.getByText('Buscar'))
    expect(await screen.findByText('Reserva fora do ar.')).toBeInTheDocument()
  })

  it('solicita uma reserva e atualiza as listas', async () => {
    let agenda: Reserva[] = []
    let enviada: unknown
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, () => ({ corpo: agenda })),
      rota('GET', DA_ANA, () => ({ corpo: agenda })),
      rota('POST', RESERVAS, (init) => {
        enviada = JSON.parse(String(init?.body))
        agenda = [daAna]
        return { status: 201, corpo: daAna }
      }),
    )
    renderizar(<ReservaPage />)
    await screen.findByText('Agenda livre')

    fireEvent.change(campoSolicitante(), { target: { value: 'ana@ufla.br' } })
    fireEvent.change(screen.getAllByRole('combobox')[1], { target: { value: 'DISCENTE' } })
    fireEvent.change(screen.getByDisplayValue(/^\d{4}-\d{2}-\d{2}$/), { target: { value: '2026-10-20' } })
    fireEvent.change(screen.getByDisplayValue('14:00'), { target: { value: '09:00' } })
    fireEvent.change(screen.getByDisplayValue('16:00'), { target: { value: '10:00' } })
    fireEvent.click(screen.getByText('Reservar'))

    expect(await screen.findByText(/Reserva confirmada/)).toBeInTheDocument()
    expect(enviada).toEqual({
      recursoId: 'r1',
      solicitante: 'ana@ufla.br',
      perfil: 'DISCENTE',
      inicio: '2026-10-20T09:00',
      fim: '2026-10-20T10:00',
    })
    const minhas = screen.getByText('Minhas reservas').closest('section')!
    expect(await within(minhas).findByText('Laboratório de Redes')).toBeInTheDocument()
  })

  it('mostra o motivo quando a reserva e recusada', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, { corpo: [] }),
      rota('POST', RESERVAS, { status: 409, corpo: { mensagem: 'Conflito de agenda.' } }),
    )
    renderizar(<ReservaPage />)
    await screen.findByText('Agenda livre')
    fireEvent.change(campoSolicitante(), { target: { value: 'ana@ufla.br' } })
    fireEvent.click(screen.getByText('Reservar'))
    expect(await screen.findByText('Conflito de agenda.')).toBeInTheDocument()
  })

  it('cancela a propria reserva depois de confirmar', async () => {
    salvarSolicitante('ana@ufla.br')
    let agenda = [daAna]
    let corpoDoCancelamento: unknown
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, () => ({ corpo: agenda })),
      rota('GET', DA_ANA, () => ({ corpo: agenda })),
      rota('POST', `${RESERVAS}/a1/cancelamento`, (init) => {
        corpoDoCancelamento = JSON.parse(String(init?.body))
        agenda = [{ ...daAna, estado: 'CANCELADA' }]
        return { corpo: agenda[0] }
      }),
    )
    renderizar(<ReservaPage />)
    const doRecurso = (await screen.findByText('Agenda de Laboratório de Redes')).closest('section')!
    fireEvent.click(await within(doRecurso).findByText('Cancelar'))

    const dialogo = await screen.findByRole('alertdialog')
    expect(dialogo).toHaveTextContent('Reserva de 20/10/2026 14:00 às 16:00.')
    fireEvent.click(within(dialogo).getByText('Voltar'))
    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())

    fireEvent.click(within(doRecurso).getByText('Cancelar'))
    fireEvent.click(await screen.findByText('Cancelar reserva'))
    expect(await screen.findByText('Reserva cancelada.')).toBeInTheDocument()
    expect(corpoDoCancelamento).toEqual({ solicitante: 'ana@ufla.br' })
    await waitFor(() => expect(within(doRecurso).queryByText('Cancelar')).not.toBeInTheDocument())
  })

  it('mostra o motivo quando o cancelamento e recusado', async () => {
    salvarSolicitante('ana@ufla.br')
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('GET', AGENDA_R1, { corpo: [daAna] }),
      rota('GET', DA_ANA, { corpo: [] }),
      rota('POST', `${RESERVAS}/a1/cancelamento`, { status: 409, corpo: { mensagem: 'Reserva já começou.' } }),
    )
    renderizar(<ReservaPage />)
    const doRecurso = (await screen.findByText('Agenda de Laboratório de Redes')).closest('section')!
    fireEvent.click(await within(doRecurso).findByText('Cancelar'))
    fireEvent.click(await screen.findByText('Cancelar reserva'))
    expect(await screen.findByText('Reserva já começou.')).toBeInTheDocument()
  })

  it('recarrega os recursos ao abrir a lista', async () => {
    let lista = [redes]
    simularApi(
      rota('GET', RECURSOS, () => ({ corpo: lista })),
      rota('GET', AGENDA_R1, { corpo: [] }),
    )
    renderizar(<ReservaPage />)
    await screen.findByText('Agenda livre')
    lista = [redes, osciloscopio]
    fireEvent.focus(screen.getAllByRole('combobox')[0])
    expect(await screen.findByRole('option', { name: /Osciloscópio/ })).toBeInTheDocument()
  })
})
