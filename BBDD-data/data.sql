-- Script para popular la base de datos con datos de ejemplo
-- Este script se ejecutará automáticamente al iniciar la aplicación

-- Limpiar tablas (comentar si no quieres perder datos)
-- DELETE FROM producto;
-- DELETE FROM usuario_grupo;
-- DELETE FROM usuario_amigo;
-- DELETE FROM lista;
-- DELETE FROM grupo;
-- DELETE FROM usuario;

-- Insertar Usuarios
INSERT INTO usuario (usuario_id, nombre, apellidos, email, password, fecha_creacion) VALUES
(1, 'Juan', 'Pérez García', 'juan.perez@email.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcg7b3XeKeUxWdeS86E36DxJiFm', NOW()),
(2, 'María', 'López Rodríguez', 'maria.lopez@email.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcg7b3XeKeUxWdeS86E36DxJiFm', NOW()),
(3, 'Carlos', 'Martínez Ruiz', 'carlos.martinez@email.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcg7b3XeKeUxWdeS86E36DxJiFm', NOW()),
(4, 'Ana', 'González Díaz', 'ana.gonzalez@email.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcg7b3XeKeUxWdeS86E36DxJiFm', NOW())
ON CONFLICT (usuario_id) DO NOTHING;

-- Insertar Grupos
INSERT INTO grupo (grupo_id, nombre, descripcion, fecha_creacion) VALUES
(1, 'Casa', 'Grupo para la compra de la casa', NOW()),
(2, 'Oficina', 'Grupo para la compra de la oficina', NOW()),
(3, 'Viaje', 'Grupo para el viaje de verano', NOW());

-- Insertar Listas
-- tipo: COMPRA (la compra habitual) o EVENTO (algo puntual); fecha_evento solo en los eventos y es opcional.
INSERT INTO lista (lista_id, nombre, descripcion, tipo, fecha_evento, grupo_id, fecha_creacion) VALUES
(1, 'Compra semanal', 'Productos para la semana', 'COMPRA', NULL, 1, NOW()),
(2, 'Desayuno', 'Productos para el desayuno', 'COMPRA', NULL, 1, NOW()),
(3, 'Limpieza', 'Productos de limpieza', 'COMPRA', NULL, 1, NOW()),
(4, 'Material de oficina', 'Útiles y material para la oficina', 'COMPRA', NULL, 2, NOW()),
(5, 'Comida de viaje', 'Snacks y bebidas para el viaje', 'EVENTO', CURRENT_DATE + 14, 3, NOW());

-- Insertar relaciones Usuario-Grupo (usuario_grupo)
INSERT INTO usuario_grupo (usuario_id, grupo_id) VALUES
(1, 1), (1, 2), (1, 3),
(2, 1), (2, 2),
(3, 1),
(4, 3);

-- Insertar relaciones Usuario-Amigo (usuario_amigo)
INSERT INTO usuario_amigo (usuario_id, amigo_id) VALUES
(1, 2), (1, 3),
(2, 1), (2, 3),
(3, 1), (3, 2),
(4, 1);

-- Insertar Productos de cada lista
-- creado_por_id y comprado_por_id son siempre miembros del grupo de la lista.
-- Los comprados llevan quién y cuándo; los pendientes, NULL en ambos.
INSERT INTO producto (producto_id, lista_id, nombre, cantidad, unidad, nota, comprado, creado_por_id, comprado_por_id, fecha_creacion, fecha_compra) VALUES
-- Lista 1: Compra semanal (grupo Casa: Juan, María, Carlos)
(1, 1, 'Leche', 6, 'L', 'Desnatada', FALSE, 1, NULL, NOW(), NULL),
(2, 1, 'Pan integral', 1, 'UNIDADES', NULL, TRUE, 2, 1, NOW(), NOW()),
(3, 1, 'Tomates', 1.5, 'KG', 'De rama', FALSE, 3, NULL, NOW(), NULL),
(4, 1, 'Pechuga de pollo', 500, 'G', NULL, FALSE, 2, NULL, NOW(), NULL),
(5, 1, 'Arroz', 1, 'PAQUETES', 'Integral', TRUE, 1, 3, NOW(), NOW()),
-- Lista 2: Desayuno
(6, 2, 'Café molido', 2, 'PAQUETES', NULL, FALSE, 2, NULL, NOW(), NULL),
(7, 2, 'Manzanas', 1, 'KG', NULL, FALSE, 3, NULL, NOW(), NULL),
(8, 2, 'Queso manchego', 250, 'G', 'Semicurado', TRUE, 1, 2, NOW(), NOW()),
-- Lista 3: Limpieza
(9, 3, 'Papel higiénico', 1, 'PAQUETES', 'Pack de 12', FALSE, 1, NULL, NOW(), NULL),
(10, 3, 'Detergente', 1.5, 'L', NULL, FALSE, 2, NULL, NOW(), NULL),
-- Lista 4: Material de oficina (grupo Oficina: Juan, María)
(11, 4, 'Folios A4', 2, 'PAQUETES', NULL, FALSE, 1, NULL, NOW(), NULL),
(12, 4, 'Bolígrafos azules', NULL, NULL, 'Los de punta fina', TRUE, 2, 2, NOW(), NOW()),
-- Lista 5: Comida de viaje (grupo Viaje: Juan, Ana)
(13, 5, 'Agua', 6, 'L', NULL, FALSE, 4, NULL, NOW(), NULL),
(14, 5, 'Bocadillos', 4, 'UNIDADES', NULL, FALSE, 1, NULL, NOW(), NULL),
(15, 5, 'Fruta', NULL, NULL, 'La que haya de temporada', FALSE, 4, NULL, NOW(), NULL);

-- Ajustar las secuencias de los id: los INSERT con id explícito no las avanzan,
-- y sin esto el primer usuario, grupo, lista o producto creado desde la app chocaría con el id 1.
SELECT setval(pg_get_serial_sequence('usuario', 'usuario_id'), (SELECT MAX(usuario_id) FROM usuario));
SELECT setval(pg_get_serial_sequence('grupo', 'grupo_id'), (SELECT MAX(grupo_id) FROM grupo));
SELECT setval(pg_get_serial_sequence('lista', 'lista_id'), (SELECT MAX(lista_id) FROM lista));
SELECT setval(pg_get_serial_sequence('producto', 'producto_id'), (SELECT MAX(producto_id) FROM producto));
