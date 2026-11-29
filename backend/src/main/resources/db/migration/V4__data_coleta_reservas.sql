ALTER TABLE reservas ADD COLUMN IF NOT EXISTS data_coleta timestamp(6);

UPDATE reservas SET data_coleta = data_reserva
WHERE status = 'COLETADA' AND data_coleta IS NULL;

CREATE INDEX IF NOT EXISTS idx_reservas_usuario_status ON reservas (usuario_id, status);
