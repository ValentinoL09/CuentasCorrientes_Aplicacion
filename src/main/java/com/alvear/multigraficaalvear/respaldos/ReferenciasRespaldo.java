package com.alvear.multigraficaalvear.respaldos;

import java.sql.SQLException;
import java.sql.Statement;

/** También cubre bases antiguas que no declaraban todas las claves foráneas. */
final class ReferenciasRespaldo {
    private ReferenciasRespaldo() {}

    static void validar(Statement st) throws SQLException {
        // Cliente y tipo pueden faltar, pero si hay un identificador debe existir.
        try (var r = st.executeQuery("""
                SELECT v.id, v.cliente_id, v.tipo_venta_id, c.id AS cliente
                FROM ventas v
                LEFT JOIN clientes c ON c.id = v.cliente_id
                LEFT JOIN tipos_venta t ON t.id = v.tipo_venta_id
                WHERE (v.cliente_id IS NOT NULL AND c.id IS NULL)
                   OR (v.tipo_venta_id IS NOT NULL AND t.id IS NULL)
                LIMIT 1
                """)) {
            if (r.next()) {
                String falta = r.getObject("cliente_id") != null && r.getObject("cliente") == null
                        ? "cliente #" + r.getLong("cliente_id") : "tipo de venta #" + r.getLong("tipo_venta_id");
                throw new SQLException("La venta #" + r.getLong("id") + " hace referencia a un " + falta + " inexistente.");
            }
        }
        try (var r = st.executeQuery("""
                SELECT d.id, d.venta_id, d.servicio_id, v.id AS venta
                FROM detalle_ventas d
                LEFT JOIN ventas v ON v.id = d.venta_id
                LEFT JOIN servicios s ON s.id = d.servicio_id
                WHERE v.id IS NULL OR s.id IS NULL LIMIT 1
                """)) {
            if (r.next()) {
                boolean venta = r.getObject("venta") == null;
                String campo = venta ? "venta" : "servicio";
                Object id = r.getObject(campo + "_id");
                String problema = id == null ? " no tiene " + campo :
                        " apunta a " + campo + " #" + id + " que no existe";
                throw new SQLException("El detalle #" + r.getLong("id") + problema + ".");
            }
        }
    }
}
