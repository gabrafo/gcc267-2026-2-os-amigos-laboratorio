import { AnimatePresence, motion } from 'framer-motion'
import { Archive, PackageSearch, Plus, Search, Undo2, Wrench } from 'lucide-react'
import { useCallback, useMemo, useRef, useState, type FormEvent } from 'react'
import { mensagemDe } from '../compartilhado/http'
import { useAtualizacaoPeriodica } from '../compartilhado/useAtualizacaoPeriodica'
import { useAvisos } from '../componentes/avisosContexto'
import Botao from '../componentes/Botao'
import Campo from '../componentes/Campo'
import Cartao from '../componentes/Cartao'
import { useConfirmacao } from '../componentes/confirmacaoContexto'
import Esqueleto from '../componentes/Esqueleto'
import EstadoVazio from '../componentes/EstadoVazio'
import Selo from '../componentes/Selo'
import {
  cadastrarRecurso,
  listarRecursos,
  mudarEstado,
  nomesDosEstados,
  nomesDosTipos,
  type AcaoEstado,
  type EstadoOperacional,
  type NovoRecurso,
  type Recurso,
  type TipoRecurso,
} from './api'
import { iconesDosTipos, tonsDosEstados } from './apresentacao'

const formularioVazio: NovoRecurso = {
  nome: '',
  tipo: 'LABORATORIO',
  localizacao: '',
  capacidade: 1,
}

type Filtro = 'TODOS' | EstadoOperacional

const FILTROS: { valor: Filtro; nome: string }[] = [
  { valor: 'TODOS', nome: 'Todos' },
  { valor: 'DISPONIVEL', nome: 'Disponíveis' },
  { valor: 'EM_MANUTENCAO', nome: 'Em manutenção' },
  { valor: 'BAIXADO', nome: 'Baixados' },
]

const SUCESSO_DA_ACAO: Record<AcaoEstado, string> = {
  manutencao: 'Recurso enviado para manutenção. As reservas futuras serão canceladas e os solicitantes avisados.',
  liberacao: 'Recurso liberado.',
  baixa: 'Baixa registrada.',
}

export default function CatalogoPage() {
  const avisos = useAvisos()
  const confirmar = useConfirmacao()
  const [recursos, setRecursos] = useState<Recurso[] | null>(null)
  const [formulario, setFormulario] = useState<NovoRecurso>(formularioVazio)
  const [cadastrando, setCadastrando] = useState(false)
  const [filtro, setFiltro] = useState<Filtro>('TODOS')
  const [busca, setBusca] = useState('')

  // Recarrega de tempos em tempos: a SAGA de manutencao pode devolver um recurso a Disponivel.
  // O erro de carga so vira aviso uma vez, e nao a cada nova tentativa.
  const avisouErro = useRef(false)
  const carregar = useCallback(() => {
    listarRecursos()
      .then((lista) => {
        avisouErro.current = false
        setRecursos(lista)
      })
      .catch((e) => {
        setRecursos((atuais) => atuais ?? [])
        if (!avisouErro.current) avisos.erro(mensagemDe(e))
        avisouErro.current = true
      })
  }, [avisos])
  useAtualizacaoPeriodica(carregar, 5000)

  const visiveis = useMemo(() => {
    const termo = busca.trim().toLowerCase()
    return (recursos ?? []).filter(
      (r) =>
        (filtro === 'TODOS' || r.estado === filtro) &&
        (!termo || r.nome.toLowerCase().includes(termo) || r.localizacao.toLowerCase().includes(termo)),
    )
  }, [recursos, filtro, busca])

  function mudarTipo(tipo: TipoRecurso) {
    // Equipamento sempre tem capacidade 1 (SPEC 0001).
    const capacidade = tipo === 'EQUIPAMENTO' ? 1 : formulario.capacidade
    setFormulario({ ...formulario, tipo, capacidade })
  }

  async function cadastrar(evento: FormEvent) {
    evento.preventDefault()
    setCadastrando(true)
    try {
      const novo = await cadastrarRecurso(formulario)
      setFormulario(formularioVazio)
      setRecursos(await listarRecursos())
      avisos.sucesso(`"${novo.nome}" cadastrado.`)
    } catch (e) {
      avisos.erro(mensagemDe(e))
    } finally {
      setCadastrando(false)
    }
  }

  async function executar(recurso: Recurso, acao: AcaoEstado) {
    if (acao === 'manutencao') {
      const sim = await confirmar({
        titulo: `Enviar "${recurso.nome}" para manutenção?`,
        mensagem:
          'As reservas futuras deste recurso serão canceladas e os solicitantes avisados. Se houver uma reserva em uso agora, a manutenção é desfeita automaticamente.',
        textoConfirmar: 'Enviar para manutenção',
      })
      if (!sim) return
    }
    if (acao === 'baixa') {
      const sim = await confirmar({
        titulo: `Dar baixa em "${recurso.nome}"?`,
        mensagem: 'O recurso deixa de existir para reservas. Não dá para desfazer.',
        textoConfirmar: 'Dar baixa',
        perigo: true,
      })
      if (!sim) return
    }
    try {
      const atualizado = await mudarEstado(recurso.id, acao)
      setRecursos((atuais) => (atuais ?? []).map((r) => (r.id === atualizado.id ? atualizado : r)))
      avisos.sucesso(SUCESSO_DA_ACAO[acao])
    } catch (e) {
      avisos.erro(mensagemDe(e))
    }
  }

  return (
    <div className="pagina">
      <div className="pagina-titulo">
        <h1>Catálogo de recursos</h1>
        <p>Laboratórios, bancadas e equipamentos que podem ser reservados.</p>
      </div>

      <Cartao titulo="Novo recurso">
        <form className="formulario" onSubmit={cadastrar}>
          <Campo rotulo="Nome" largo>
            <input
              placeholder="Ex.: Laboratório de Redes"
              value={formulario.nome}
              onChange={(e) => setFormulario({ ...formulario, nome: e.target.value })}
            />
          </Campo>
          <Campo rotulo="Tipo">
            <select value={formulario.tipo} onChange={(e) => mudarTipo(e.target.value as TipoRecurso)}>
              {Object.entries(nomesDosTipos).map(([valor, nome]) => (
                <option key={valor} value={valor}>
                  {nome}
                </option>
              ))}
            </select>
          </Campo>
          <Campo rotulo="Localização" largo>
            <input
              placeholder="Ex.: DCC, bloco 2, sala 105"
              value={formulario.localizacao}
              onChange={(e) => setFormulario({ ...formulario, localizacao: e.target.value })}
            />
          </Campo>
          <Campo rotulo="Capacidade">
            <input
              type="number"
              min={1}
              max={100}
              value={formulario.capacidade}
              disabled={formulario.tipo === 'EQUIPAMENTO'}
              onChange={(e) => setFormulario({ ...formulario, capacidade: Number(e.target.value) })}
            />
          </Campo>
          <Botao type="submit" icone={Plus} carregando={cadastrando} className="formulario-enviar">
            Cadastrar
          </Botao>
        </form>
      </Cartao>

      <Cartao
        titulo="Recursos"
        descricao={recursos ? `${visiveis.length} de ${recursos.length}` : undefined}
        acoes={
          <label className="busca">
            <Search size={16} />
            <input placeholder="Buscar por nome ou local" value={busca} onChange={(e) => setBusca(e.target.value)} />
          </label>
        }
      >
        <div className="filtros" role="tablist" aria-label="Filtrar por estado">
          {FILTROS.map(({ valor, nome }) => (
            <button
              key={valor}
              role="tab"
              aria-selected={filtro === valor}
              className={`filtro ${filtro === valor ? 'filtro-ativo' : ''}`}
              onClick={() => setFiltro(valor)}
            >
              {filtro === valor && <motion.span className="filtro-fundo" layoutId="filtro-catalogo" />}
              <span>{nome}</span>
            </button>
          ))}
        </div>

        {recursos === null ? (
          <Esqueleto linhas={4} />
        ) : visiveis.length === 0 ? (
          <EstadoVazio icone={PackageSearch} titulo="Nenhum recurso aqui">
            {recursos.length === 0 ? 'Cadastre o primeiro recurso no formulário acima.' : 'Tente outro filtro ou busca.'}
          </EstadoVazio>
        ) : (
          <ul className="lista">
            <AnimatePresence initial={false}>
              {visiveis.map((recurso) => {
                const Icone = iconesDosTipos[recurso.tipo]
                return (
                  <motion.li
                    key={recurso.id}
                    layout
                    className="item"
                    initial={{ opacity: 0, y: 8 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.98 }}
                    transition={{ duration: 0.25 }}
                  >
                    <span className="item-icone">
                      <Icone size={18} />
                    </span>
                    <div className="item-principal">
                      <strong>{recurso.nome}</strong>
                      <span className="item-detalhe">
                        {nomesDosTipos[recurso.tipo]} · {recurso.localizacao} · {recurso.capacidade}{' '}
                        {recurso.capacidade === 1 ? 'pessoa' : 'pessoas'}
                      </span>
                    </div>
                    <Selo tom={tonsDosEstados[recurso.estado]}>{nomesDosEstados[recurso.estado]}</Selo>
                    <div className="item-acoes item-acoes-catalogo">
                      {recurso.estado === 'DISPONIVEL' && (
                        <Botao pequeno variante="secundario" icone={Wrench} onClick={() => executar(recurso, 'manutencao')}>
                          Manutenção
                        </Botao>
                      )}
                      {recurso.estado === 'EM_MANUTENCAO' && (
                        <Botao pequeno variante="secundario" icone={Undo2} onClick={() => executar(recurso, 'liberacao')}>
                          Liberar
                        </Botao>
                      )}
                      {recurso.estado !== 'BAIXADO' && (
                        <Botao pequeno variante="fantasma" icone={Archive} onClick={() => executar(recurso, 'baixa')}>
                          Dar baixa
                        </Botao>
                      )}
                    </div>
                  </motion.li>
                )
              })}
            </AnimatePresence>
          </ul>
        )}
      </Cartao>
    </div>
  )
}
