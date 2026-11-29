import { ApiError, tokenStorage, UNAUTHORIZED_EVENT } from './client'

export type TipoRelatorio = 'CADASTRADAS' | 'COLETADAS'
export type Agrupamento = 'MES' | 'ANO'

export async function baixarRelatorioDoacoes(tipo: TipoRelatorio, agrupamento: Agrupamento, ano: number): Promise<void> {
  const params = new URLSearchParams({ tipo, agrupamento, ano: String(ano) })
  const token = tokenStorage.get()
  const headers = new Headers()
  if (token) headers.set('Authorization', `Bearer ${token}`)

  let resposta: Response
  try {
    resposta = await fetch(`/api/usuarios/me/relatorio?${params}`, { headers })
  } catch {
    throw new ApiError(0, 'Não foi possível conectar ao servidor.')
  }

  if (!resposta.ok) {
    if (resposta.status === 401 && token) window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
    const corpo = await resposta.json().catch(() => null) as { message?: string } | null
    throw new ApiError(resposta.status, corpo?.message ?? 'Não foi possível gerar o relatório.')
  }

  const nome = /filename="?([^";]+)"?/.exec(resposta.headers.get('Content-Disposition') ?? '')?.[1]
    ?? `doacoes-${tipo.toLowerCase()}.csv`
  const url = URL.createObjectURL(await resposta.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = nome
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
