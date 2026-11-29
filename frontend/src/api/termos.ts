import { query, type Pagina } from './paginacao'
import { api } from './client'

export interface TermoUso {
  id: number
  versao: string
  conteudo: string
  ativo: boolean
  dataAtualizacao: string
  atualizadoPor: { id: number; nome: string }
}

export const termosApi = {
  atual: () => api<TermoUso>('/termos/atual'),
  historico: (page: number) => api<Pagina<TermoUso>>(`/termos${query({ page, size: 8 })}`),
  publicar: (conteudo: string) =>
    api<TermoUso>('/termos', {
      method: 'POST',
      body: JSON.stringify({ conteudo }),
    }),
}

export function proximaVersao(versao: string | null): string {
  if (!versao) return '1.0'
  const [maior, menor] = versao.split('.')
  return `${maior}.${Number(menor) + 1}`
}
