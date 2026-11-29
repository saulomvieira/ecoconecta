import { ChevronLeft, ChevronRight } from 'lucide-react'
import type { Pagina } from '../api/paginacao'

function numeros(atual: number, total: number): (number | '…')[] {
  const visiveis = new Set([0, total - 1, atual - 1, atual, atual + 1].filter((n) => n >= 0 && n < total))
  const ordenados = [...visiveis].sort((a, b) => a - b)
  const saida: (number | '…')[] = []
  ordenados.forEach((n, i) => {
    if (i > 0 && n - ordenados[i - 1] === 2) saida.push(n - 1)
    else if (i > 0 && n - ordenados[i - 1] > 2) saida.push('…')
    saida.push(n)
  })
  return saida
}

interface Props {
  dados: Pagina<unknown> | null
  onMudar: (pagina: number) => void
  rotulo?: string
}

export function Paginacao({ dados, onMudar, rotulo = 'registros' }: Props) {
  if (!dados || dados.totalItens === 0) return null
  const { pagina, tamanho, totalItens, totalPaginas } = dados
  const inicio = pagina * tamanho + 1
  const fim = Math.min(totalItens, inicio + dados.itens.length - 1)

  return (
    <nav className="paginacao" aria-label="Paginação">
      <span className="paginacao-info">
        Exibindo <strong>{inicio}–{fim}</strong> de <strong>{totalItens}</strong> {rotulo}
      </span>
      {totalPaginas > 1 && (
        <div className="paginacao-botoes">
          <button type="button" className="paginacao-btn" onClick={() => onMudar(pagina - 1)} disabled={pagina === 0} aria-label="Página anterior">
            <ChevronLeft />
          </button>
          {numeros(pagina, totalPaginas).map((n, i) =>
            n === '…' ? (
              <span key={`r${i}`} className="paginacao-reticencias">…</span>
            ) : (
              <button key={n} type="button" className={`paginacao-btn${n === pagina ? ' atual' : ''}`}
                aria-current={n === pagina ? 'page' : undefined} aria-label={`Página ${n + 1}`} onClick={() => onMudar(n)}>
                {n + 1}
              </button>
            ),
          )}
          <button type="button" className="paginacao-btn" onClick={() => onMudar(pagina + 1)} disabled={pagina >= totalPaginas - 1} aria-label="Próxima página">
            <ChevronRight />
          </button>
        </div>
      )}
    </nav>
  )
}
