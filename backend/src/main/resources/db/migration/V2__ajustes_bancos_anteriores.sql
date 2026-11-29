ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS ativo BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE assinaturas DROP CONSTRAINT IF EXISTS assinaturas_status_check;
ALTER TABLE assinaturas ADD CONSTRAINT assinaturas_status_check
    CHECK (status IN ('ATIVA', 'INADIMPLENTE', 'CANCELADA', 'EXPIRADA'));

ALTER TABLE reservas ADD COLUMN IF NOT EXISTS data_expiracao TIMESTAMP(6);
ALTER TABLE reservas DROP CONSTRAINT IF EXISTS reservas_status_check;
ALTER TABLE reservas ADD CONSTRAINT reservas_status_check
    CHECK (status IN ('RESERVADA', 'COLETADA', 'CANCELADA', 'EXPIRADA'));

UPDATE reservas SET data_expiracao = data_reserva + INTERVAL '7 days'
WHERE data_expiracao IS NULL;

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS telefone VARCHAR(11);
