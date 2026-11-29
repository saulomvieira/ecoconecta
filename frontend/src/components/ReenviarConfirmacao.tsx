import { useState } from 'react'
import { authApi } from '../api/auth'
import { ApiError } from '../api/client'

export function ReenviarConfirmacao({ email }: { email: string }) {
  const [estado, setEstado] = useState<'parado' | 'enviando' | 'enviado'>('parado')
  const [erro, setErro] = useState<string | null>(null)

  async function reenviar() {
    setEstado('enviando')
    setErro(null)
    try {
      await authApi.reenviarConfirmacao(email)
      setEstado('enviado')
    } catch (e) {
      setErro(e instanceof ApiError ? e.message : 'Não foi possível reenviar o e-mail.')
      setEstado('parado')
    }
  }

  if (estado === 'enviado') {
    return <p className="success" role="status">Pronto! Se a conta ainda não estiver confirmada, um novo link chega em instantes. Confira também a caixa de spam.</p>
  }
  return (
    <>
      <button type="button" className="btn auth-submit" onClick={reenviar} disabled={estado === 'enviando' || !email}>
        {estado === 'enviando' ? 'Reenviando…' : 'Reenviar e-mail de confirmação'}
      </button>
      {erro && <p className="error" role="alert">{erro}</p>}
    </>
  )
}
