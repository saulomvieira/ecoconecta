import { useState } from 'react'
import { useParams } from 'react-router-dom'
import { DetalhesResiduo } from './DetalhesResiduo'
import { FeedResiduos } from './FeedResiduos'

export function FeedComDetalhes() {
  const { id } = useParams<{ id: string }>()
  const [atualizacao, setAtualizacao] = useState(0)

  return (
    <>
      <FeedResiduos atualizacao={atualizacao} />
      {id && <DetalhesResiduo key={id} onReservado={() => setAtualizacao((v) => v + 1)} />}
    </>
  )
}
