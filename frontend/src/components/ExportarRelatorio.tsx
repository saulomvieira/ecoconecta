import { useState } from 'react'
import { mensagemErro } from '../api/admin'
import { baixarRelatorioDoacoes, type Agrupamento, type TipoRelatorio } from '../api/relatorios'
import { Modal } from './Modal'

const ANO_ATUAL = new Date().getFullYear()
const ANOS = Array.from({ length: 6 }, (_, i) => ANO_ATUAL - i)

export function ExportarRelatorio({ tipoInicial, onClose }: { tipoInicial: TipoRelatorio; onClose: () => void }) {
  const [tipo, setTipo] = useState<TipoRelatorio>(tipoInicial)
  const [agrupamento, setAgrupamento] = useState<Agrupamento>('MES')
  const [ano, setAno] = useState(ANO_ATUAL)
  const [baixando, setBaixando] = useState(false)
  const [erro, setErro] = useState('')

  async function exportar(e: React.FormEvent) {
    e.preventDefault()
    setBaixando(true)
    setErro('')
    try {
      await baixarRelatorioDoacoes(tipo, agrupamento, ano)
      onClose()
    } catch (err) {
      setErro(mensagemErro(err, 'Não foi possível gerar o relatório.'))
    } finally {
      setBaixando(false)
    }
  }

  return (
    <Modal titulo="Exportar relatório (CSV)" onClose={() => !baixando && onClose()}>
      <form className="exportar-form" onSubmit={exportar}>
        <p className="muted">Baixa uma planilha com quantas doações você cadastrou ou coletou em cada período, seguida da lista dos itens.</p>
        <label className="field">Doações
          <select className="select" value={tipo} onChange={(e) => setTipo(e.target.value as TipoRelatorio)}>
            <option value="CADASTRADAS">Que eu cadastrei</option>
            <option value="COLETADAS">Que eu coletei</option>
          </select>
        </label>
        <label className="field">Contar
          <select className="select" value={agrupamento} onChange={(e) => setAgrupamento(e.target.value as Agrupamento)}>
            <option value="MES">Por mês</option>
            <option value="ANO">Por ano</option>
          </select>
        </label>
        {agrupamento === 'MES' && (
          <label className="field">Ano
            <select className="select" value={ano} onChange={(e) => setAno(Number(e.target.value))}>
              {ANOS.map((a) => <option key={a} value={a}>{a}</option>)}
            </select>
          </label>
        )}
        {erro && <p className="error" role="alert">{erro}</p>}
        <div className="actions end">
          <button type="button" className="btn" onClick={onClose} disabled={baixando}>Cancelar</button>
          <button type="submit" className="btn primary" disabled={baixando}>{baixando ? 'Gerando…' : 'Baixar CSV'}</button>
        </div>
      </form>
    </Modal>
  )
}
