package com.alvear.multigraficaalvear.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseInitializer {

    public static void initializeDatabase() throws SQLException {
        initializeDatabase(DatabaseConnection.getInstance().getConnection());
    }

    public static void initializeDatabase(Connection connection) throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON");
        }
        Transaccion.ejecutar(connection, () -> crearTablas(connection));
    }

    private static boolean tieneColumna(Statement stmt, String tabla, String columna) throws SQLException {
        try (ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + tabla + ")")) {
            while (rs.next()) {
                if (columna.equalsIgnoreCase(rs.getString("name"))) return true;
            }
        }
        return false;
    }

    private static void crearTablas(Connection connection) throws SQLException {

        try (Statement stmt = connection.createStatement()) {
            String createClientesTable = "CREATE TABLE IF NOT EXISTS clientes (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "nombre_empresa TEXT NOT NULL," +
                    "encargado TEXT," +
                    "telefono_alternativo TEXT," +
                    "telefono TEXT," +
                    "cuit TEXT UNIQUE," +
                    "correo TEXT" +
                    ")";
            stmt.execute(createClientesTable);

            // Las instalaciones antiguas creaban nombre_cliente con restricción NOT NULL.
            if (!tieneColumna(stmt, "clientes", "nombre_empresa")) {
                stmt.execute("ALTER TABLE clientes RENAME COLUMN nombre_cliente TO nombre_empresa");
            }
            for (String columna : new String[]{"encargado", "telefono_alternativo", "detalle"}) {
                if (!tieneColumna(stmt, "clientes", columna)) {
                    stmt.execute("ALTER TABLE clientes ADD COLUMN " + columna + " TEXT");
                }
            }

            String createTiposVentaTable = "CREATE TABLE IF NOT EXISTS tipos_venta (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "nombre TEXT UNIQUE NOT NULL" +
                    ")";
            stmt.execute(createTiposVentaTable);

            String createVentasTable = "CREATE TABLE IF NOT EXISTS ventas (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "cliente_id INTEGER," +
                    "tipo_venta_id INTEGER," +
                    "descripcion TEXT," +
                    "monto_total REAL," +
                    "monto_recibido REAL," +
                    "fecha TEXT," +
                    "FOREIGN KEY (cliente_id) REFERENCES clientes(id)," +
                    "FOREIGN KEY (tipo_venta_id) REFERENCES tipos_venta(id)" +
                    ")";
            stmt.execute(createVentasTable);

            String createPagosTable = "CREATE TABLE IF NOT EXISTS pagos_cuenta_corriente (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "venta_id INTEGER," +
                    "monto_pagado REAL," +
                    "fecha TEXT," +
                    "FOREIGN KEY (venta_id) REFERENCES ventas(id)" +
                    ")";
            stmt.execute(createPagosTable);

            String createAuditoriaTable = "CREATE TABLE IF NOT EXISTS auditoria (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "tabla_afectada TEXT," +
                    "registro_id INTEGER," +
                    "tipo_operacion TEXT," +
                    "datos_anteriores TEXT," +
                    "fecha_hora TEXT" +
                    ")";
            stmt.execute(createAuditoriaTable);

            String createServiciosTable = "CREATE TABLE IF NOT EXISTS servicios (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "nombre TEXT NOT NULL," +
                    "categoria TEXT," +
                    "precio_sugerido REAL," +
                    "detalle TEXT" + 
                    ")";
            stmt.execute(createServiciosTable);

            if (!tieneColumna(stmt, "servicios", "detalle")) {
                stmt.execute("ALTER TABLE servicios ADD COLUMN detalle TEXT");
            }

            // NULL mantiene la sugerencia automática, incluso para los servicios anteriores.
            if (!tieneColumna(stmt, "servicios", "icono")) {
                stmt.execute("ALTER TABLE servicios ADD COLUMN icono TEXT");
            }

            String createDetalleVentasTable = "CREATE TABLE IF NOT EXISTS detalle_ventas (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "venta_id INTEGER NOT NULL," +
                    "servicio_id INTEGER NOT NULL," +
                    "cantidad INTEGER NOT NULL," +
                    "precio_unitario REAL NOT NULL," +
                    "FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE CASCADE," +
                    "FOREIGN KEY (servicio_id) REFERENCES servicios(id)" +
                    ")";
            stmt.execute(createDetalleVentasTable);

            // Las ventas anteriores solo conocen el nombre que tiene el servicio al migrar.
            if (!tieneColumna(stmt, "detalle_ventas", "nombre_servicio")) {
                stmt.execute("ALTER TABLE detalle_ventas ADD COLUMN nombre_servicio TEXT");
                stmt.execute("""
                        UPDATE detalle_ventas
                           SET nombre_servicio = (SELECT nombre FROM servicios WHERE id = detalle_ventas.servicio_id)
                        """);
            }
            // También cubre las ventas que se carguen con una versión anterior tras una reversión.
            stmt.execute("""
                    CREATE TRIGGER IF NOT EXISTS guardar_nombre_servicio
                    AFTER INSERT ON detalle_ventas WHEN NEW.nombre_servicio IS NULL
                    BEGIN
                        UPDATE detalle_ventas SET nombre_servicio =
                            (SELECT nombre FROM servicios WHERE id = NEW.servicio_id)
                        WHERE id = NEW.id;
                    END
                    """);
            stmt.execute("CREATE INDEX IF NOT EXISTS detalle_por_servicio ON detalle_ventas(servicio_id, venta_id)");

            if (!tieneColumna(stmt, "ventas", "detalle")) {
                stmt.execute("ALTER TABLE ventas ADD COLUMN detalle TEXT");
            }
            stmt.execute("CREATE INDEX IF NOT EXISTS pagos_venta_fecha ON pagos_cuenta_corriente(venta_id, fecha)");
        }
    }
}
