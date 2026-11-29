-- RESERVA_CANCELADA_POR_MANUTENCAO (SPEC 0004) nao cabe nos 30 caracteres originais.
ALTER TABLE notificacao.notificacao ALTER COLUMN tipo TYPE varchar(50);
