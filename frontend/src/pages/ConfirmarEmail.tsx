import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { authApi } from '../api/auth'
import { ApiError } from '../api/client'
import { AuthCard } from '../components/AuthCard'
import { CampoEmail } from '../components/AuthFields'
import { ReenviarConfirmacao } from '../components/ReenviarConfirmacao'

export function ConfirmarEmail() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const [resultado, setResultado] = useState<{ ok: boolean; mensagem?: string } | null>(null)
  const [email, setEmail] = useState('')
  const [emailEscolhido, setEmailEscolhido] = useState('')
  const enviado = useRef(false)

  useEffect(() => {
    if (!token || enviado.current) return
    enviado.current = true
    authApi.confirmarEmail(token)
      .then(() => setResultado({ ok: true }))
      .catch((e) => setResultado({ ok: false, mensagem: e instanceof ApiError ? e.message : 'Não foi possível confirmar o e-mail.' }))
  }, [token])

  function escolherEmail(e: FormEvent) {
    e.preventDefault()
    setEmailEscolhido(email.trim())
  }

  if (!token || (resultado && !resultado.ok)) {
    return (
      <AuthCard titulo="Link inválido" subtitulo="Informe seu e-mail para receber um novo link de confirmação.">
        <div className="auth-stack">
          <p className="error" role="alert">{resultado?.mensagem ?? 'Este link de confirmação está incompleto.'}</p>
          {emailEscolhido ? (
            <ReenviarConfirmacao email={emailEscolhido} />
          ) : (
            <form onSubmit={escolherEmail} className="auth-stack">
              <CampoEmail rotulo="E-mail" obrigatorio value={email} onChange={(e) => setEmail(e.target.value)} />
              <button type="submit" className="btn auth-submit">Continuar</button>
            </form>
          )}
          <Link to="/login" className="auth-link">Voltar para o login</Link>
        </div>
      </AuthCard>
    )
  }

  if (!resultado) {
    return <AuthCard titulo="Confirmando seu e-mail…"><p className="muted">Só um instante.</p></AuthCard>
  }

  return (
    <AuthCard titulo="E-mail confirmado!" subtitulo="Sua conta está ativa. Já pode entrar.">
      <div className="auth-stack">
        <Link to="/login" className="btn primary auth-submit">Entrar</Link>
      </div>
    </AuthCard>
  )
}
