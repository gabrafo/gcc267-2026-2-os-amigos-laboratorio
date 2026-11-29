import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { renderizar, rota, simularApi } from '../teste/apoio'
import type { Recurso } from './api'
import CatalogoPage from './CatalogoPage'

const RECURSOS = '/api/catalogo/recursos'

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
const projetor: Recurso = { ...osciloscopio, id: 'r3', nome: 'Projetor', estado: 'BAIXADO' }

function item(nome: string) {
  return screen.getByText(nome).closest('li')!
}

describe('CatalogoPage', () => {
  it('lista os recursos e filtra por estado e por busca', async () => {
    simularApi(rota('GET', RECURSOS, { corpo: [redes, osciloscopio, projetor] }))
    renderizar(<CatalogoPage />)

    expect(await screen.findByText('Laboratório de Redes')).toBeInTheDocument()
    expect(screen.getByText('3 de 3')).toBeInTheDocument()
    expect(within(item('Laboratório de Redes')).getByText(/30 pessoas/)).toBeInTheDocument()
    expect(within(item('Osciloscópio')).getByText(/1 pessoa$/)).toBeInTheDocument()

    fireEvent.click(screen.getByRole('tab', { name: 'Em manutenção' }))
    await waitFor(() => expect(screen.queryByText('Laboratório de Redes')).not.toBeInTheDocument())
    expect(screen.getByText('1 de 3')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('tab', { name: 'Todos' }))
    fireEvent.change(screen.getByPlaceholderText('Buscar por nome ou local'), { target: { value: 'dcc' } })
    expect(await screen.findByText('1 de 3')).toBeInTheDocument()

    fireEvent.change(screen.getByPlaceholderText('Buscar por nome ou local'), { target: { value: 'nada' } })
    expect(await screen.findByText('Tente outro filtro ou busca.')).toBeInTheDocument()
  })

  it('avisa quando o catalogo esta vazio', async () => {
    simularApi(rota('GET', RECURSOS, { corpo: [] }))
    renderizar(<CatalogoPage />)
    expect(await screen.findByText('Cadastre o primeiro recurso no formulário acima.')).toBeInTheDocument()
  })

  it('avisa quando a API nao responde', async () => {
    simularApi(rota('GET', RECURSOS, { status: 503, corpo: { mensagem: 'Catálogo fora do ar.' } }))
    renderizar(<CatalogoPage />)
    expect(await screen.findByText('Catálogo fora do ar.')).toBeInTheDocument()
    expect(screen.getByText('Nenhum recurso aqui')).toBeInTheDocument()
  })

  it('cadastra um recurso e fixa a capacidade de equipamento em 1', async () => {
    let lista: Recurso[] = []
    let enviado: unknown
    simularApi(
      rota('GET', RECURSOS, () => ({ corpo: lista })),
      rota('POST', RECURSOS, (init) => {
        enviado = JSON.parse(String(init?.body))
        lista = [osciloscopio]
        return { status: 201, corpo: osciloscopio }
      }),
    )
    renderizar(<CatalogoPage />)
    await screen.findByText('Cadastre o primeiro recurso no formulário acima.')

    fireEvent.change(screen.getByPlaceholderText('Ex.: Laboratório de Redes'), { target: { value: 'Osciloscópio' } })
    fireEvent.change(screen.getByPlaceholderText('Ex.: DCC, bloco 2, sala 105'), { target: { value: 'DEG' } })
    const capacidade = screen.getByRole('spinbutton')
    fireEvent.change(capacidade, { target: { value: '5' } })
    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'EQUIPAMENTO' } })
    expect(capacidade).toBeDisabled()
    expect(capacidade).toHaveValue(1)
    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'BANCADA' } })
    fireEvent.change(capacidade, { target: { value: '4' } })
    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'EQUIPAMENTO' } })
    fireEvent.click(screen.getByText('Cadastrar'))

    expect(await screen.findByText('"Osciloscópio" cadastrado.')).toBeInTheDocument()
    expect(enviado).toEqual({ nome: 'Osciloscópio', tipo: 'EQUIPAMENTO', localizacao: 'DEG', capacidade: 1 })
    expect(screen.getByPlaceholderText('Ex.: Laboratório de Redes')).toHaveValue('')
  })

  it('mostra o motivo quando o cadastro e recusado', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [] }),
      rota('POST', RECURSOS, { status: 409, corpo: { mensagem: 'Já existe um recurso com esse nome.' } }),
    )
    renderizar(<CatalogoPage />)
    await screen.findByText('Nenhum recurso aqui')
    fireEvent.click(screen.getByText('Cadastrar'))
    expect(await screen.findByText('Já existe um recurso com esse nome.')).toBeInTheDocument()
  })

  it('envia para manutencao depois de confirmar', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('POST', `${RECURSOS}/r1/manutencao`, { corpo: { ...redes, estado: 'EM_MANUTENCAO' } }),
    )
    renderizar(<CatalogoPage />)
    await screen.findByText('Laboratório de Redes')

    fireEvent.click(screen.getByText('Manutenção'))
    fireEvent.click(await screen.findByText('Voltar'))
    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())

    fireEvent.click(screen.getByText('Manutenção'))
    fireEvent.click(await screen.findByText('Enviar para manutenção'))
    expect(await screen.findByText(/Recurso enviado para manutenção/)).toBeInTheDocument()
    expect(within(item('Laboratório de Redes')).getByText('Liberar')).toBeInTheDocument()
  })

  it('libera um recurso sem pedir confirmacao', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [osciloscopio] }),
      rota('POST', `${RECURSOS}/r2/liberacao`, { corpo: { ...osciloscopio, estado: 'DISPONIVEL' } }),
    )
    renderizar(<CatalogoPage />)
    fireEvent.click(await screen.findByText('Liberar'))
    expect(await screen.findByText('Recurso liberado.')).toBeInTheDocument()
  })

  it('da baixa depois de confirmar e mostra a recusa da API', async () => {
    simularApi(
      rota('GET', RECURSOS, { corpo: [redes] }),
      rota('POST', `${RECURSOS}/r1/baixa`, { status: 409, corpo: { mensagem: 'Recurso com reservas futuras.' } }),
    )
    renderizar(<CatalogoPage />)
    await screen.findByText('Laboratório de Redes')

    fireEvent.click(screen.getByText('Dar baixa'))
    fireEvent.click(await screen.findByText('Voltar'))
    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())

    fireEvent.click(screen.getByText('Dar baixa'))
    const dialogo = await screen.findByRole('alertdialog')
    fireEvent.click(within(dialogo).getByText('Dar baixa'))
    expect(await screen.findByText('Recurso com reservas futuras.')).toBeInTheDocument()
  })
})
