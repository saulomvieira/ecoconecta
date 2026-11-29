import { query, type Pagina } from './paginacao'

import { api } from './client'
import type { Residuo } from './residuos'

export type StatusReserva = 'RESERVADA' | 'COLETADA' | 'CANCELADA' | 'EXPIRADA'

export interface Reserva {
  id: number
  status: StatusReserva
  dataReserva: string
  dataExpiracao: string | null
  residuo: Residuo
}

interface NovaReservaRequest {
  usuarioId: number
  residuoId: number
}

export async function solicitarReserva(
  usuarioId: number,
  residuoId: number
): Promise<Reserva> {
  return api<Reserva>('/reservas', {
    method: 'POST',
    body: JSON.stringify({
      usuarioId,
      residuoId,
    } satisfies NovaReservaRequest),
  })
}

export function listarMinhasReservas(status: StatusReserva | undefined, page: number): Promise<Pagina<Reserva>> {
  return api<Pagina<Reserva>>(`/reservas/minhas${query({ status, page, size: 10 })}`)
}

export function resumoMinhasReservas(): Promise<Record<'TODAS' | StatusReserva, number>> {
  return api('/reservas/minhas/resumo')
}

export async function cancelarReserva(id: number): Promise<void> {
  return api<void>(`/reservas/${id}`, {
    method: 'DELETE',
  })
}

export interface ReservaRecebida {
  id: number
  status: StatusReserva
  dataReserva: string
  dataExpiracao: string
  dataColeta: string | null
  residuoId: number
  reservadoPor: string
  telefone: string | null
}

export async function listarReservasRecebidas(residuoIds: number[]): Promise<ReservaRecebida[]> {
  if (residuoIds.length === 0) return []
  return api<ReservaRecebida[]>(`/reservas/recebidas${query({ residuoIds: residuoIds.join(',') })}`)
}

export async function confirmarColeta(id: number): Promise<Reserva> {
  return api<Reserva>(`/reservas/${id}`, {
    method: 'PUT',
    body: JSON.stringify({ status: 'COLETADA' }),
  })
}

export async function estenderReserva(id: number): Promise<ReservaRecebida> {
  return api<ReservaRecebida>(`/reservas/${id}/estender`, {
    method: 'PATCH',
  })
}
