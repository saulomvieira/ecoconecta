import { useCallback, useEffect, useState } from 'react'
import { mensagemErro } from '../api/admin'
import type { Pagina } from '../api/paginacao'

export function usePaginado<T>(
  buscar: (pagina: number) => Promise<Pagina<T>>,
  filtros: unknown[] = [],
  atualizacao = 0,
) {
  const chave = JSON.stringify(filtros)
  const [posicao, setPosicao] = useState({ chave, pagina: 0 })
  const pagina = posicao.chave === chave ? posicao.pagina : 0
  const [versao, setVersao] = useState(0)
  const pedido = `${chave}|${pagina}|${versao}|${atualizacao}`
  const [resultado, setResultado] = useState<{ pedido: string; dados?: Pagina<T>; erro?: string } | null>(null)

  useEffect(() => {
    let ativo = true
    buscar(pagina)
      .then((dados) => {
        if (!ativo) return
        if (dados.itens.length === 0 && pagina > 0 && pagina >= dados.totalPaginas) {
          setPosicao({ chave, pagina: Math.max(0, dados.totalPaginas - 1) })
          return
        }
        setResultado({ pedido, dados })
      })
      .catch((e) => ativo && setResultado({ pedido, erro: mensagemErro(e, 'Falha ao carregar os dados.') }))
    return () => { ativo = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pedido])

  const irPara = useCallback((nova: number) => setPosicao({ chave, pagina: nova }), [chave])
  const recarregar = useCallback(() => setVersao((v) => v + 1), [])

  return {
    dados: resultado?.dados ?? null,
    itens: resultado?.dados?.itens ?? [],
    erro: resultado?.pedido === pedido ? resultado.erro ?? null : null,
    carregando: resultado?.pedido !== pedido,
    pagina,
    irPara,
    recarregar,
  }
}
