import { query, type Pagina } from './paginacao'

import { api } from './client'

export interface Residuo {
  id: number
  nome: string
  descricao: string
  categoria: string
  quantidade: number
  unidadeMedida: string
  regiao: string
  enderecoColeta: string
  imagemUrl: string | null
  dataCadastro: string
  usuario?: { id: number; nome: string }
}

export interface ResiduoDisponibilidade {
  residuo: Residuo
  status: string
}

export interface FiltrosFeed {
  regiao?: string
  busca?: string
  categoria?: string
  somenteDisponiveis?: boolean
}

export const TAMANHO_FEED = 12

export function listarFeed(f: FiltrosFeed, page: number): Promise<Pagina<ResiduoDisponibilidade>> {
  return api<Pagina<ResiduoDisponibilidade>>(
    `/residuos/feed${query({ ...f, priorizarRegiao: f.regiao ? true : undefined, page, size: TAMANHO_FEED })}`,
  )
}

export function opcoesDoFeed(): Promise<{ categorias: string[]; regioes: string[] }> {
  return api('/residuos/filtros')
}

export function consultarResiduo(id: number | string): Promise<ResiduoDisponibilidade> {
  return api<ResiduoDisponibilidade>(`/residuos/${id}/disponibilidade`)
}

export function listarMeusResiduos(page: number): Promise<Pagina<ResiduoDisponibilidade>> {
  return api<Pagina<ResiduoDisponibilidade>>(`/residuos/meus${query({ page, size: 10 })}`)
}

export interface NovoResiduo {
  nome: string
  descricao: string
  categoria: string
  quantidade: number
  unidadeMedida: string
  regiao: string
  enderecoColeta: string
}

export function cadastrarResiduo(dados: NovoResiduo): Promise<Residuo> {
  return api<Residuo>('/residuos', { method: 'POST', body: JSON.stringify(dados) })
}

export function enviarImagemResiduo(id: number, arquivo: File): Promise<{ imagemUrl: string }> {
  const corpo = new FormData()
  corpo.append('arquivo', arquivo)
  return api<{ imagemUrl: string }>(`/residuos/${id}/imagem`, { method: 'POST', body: corpo })
}

export function atualizarResiduo(id: number, dados: NovoResiduo & { imagemUrl: string | null }): Promise<Residuo> {
  return api<Residuo>(`/residuos/${id}`, { method: 'PUT', body: JSON.stringify(dados) })
}

export function excluirResiduo(id: number): Promise<void> {
  return api<void>(`/residuos/${id}`, { method: 'DELETE' })
}
