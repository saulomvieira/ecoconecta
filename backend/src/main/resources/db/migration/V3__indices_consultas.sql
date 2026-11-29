CREATE INDEX IF NOT EXISTS idx_residuos_usuario ON residuos (usuario_id);
CREATE INDEX IF NOT EXISTS idx_residuos_regiao ON residuos (LOWER(regiao));
CREATE INDEX IF NOT EXISTS idx_reservas_residuo_status ON reservas (residuo_id, status);
CREATE INDEX IF NOT EXISTS idx_reservas_usuario_data ON reservas (usuario_id, data_reserva);
CREATE INDEX IF NOT EXISTS idx_reservas_status_expiracao ON reservas (status, data_expiracao);
CREATE INDEX IF NOT EXISTS idx_assinaturas_usuario_status ON assinaturas (usuario_id, status);
