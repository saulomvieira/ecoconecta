import { api } from './client'

export interface NovoUsuario {
  nome: string
  email: string
  senha: string
  regiao: string
  telefone: string
  aceitouTermos: boolean
}

export const authApi = {
  cadastrar: (dados: NovoUsuario) =>
    api<{ emailConfirmado?: boolean }>('/usuarios', { method: 'POST', body: JSON.stringify(dados) }),
  confirmarEmail: (token: string) =>
    api<null>('/auth/confirmar-email', { method: 'POST', body: JSON.stringify({ token }) }),
  reenviarConfirmacao: (email: string) =>
    api<{ mensagem: string }>('/auth/reenviar-confirmacao', { method: 'POST', body: JSON.stringify({ email }) }),
  esqueciSenha: (email: string) =>
    api<{ mensagem: string }>('/auth/esqueci-senha', { method: 'POST', body: JSON.stringify({ email }) }),
  redefinirSenha: (token: string, novaSenha: string) =>
    api<null>('/auth/redefinir-senha', { method: 'POST', body: JSON.stringify({ token, novaSenha }) }),
}

export const SENHA_MIN = 8
