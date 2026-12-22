package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public class CajaDAO {
    public record Resumen(double ventas, double pendiente, double cobrado) {}

    private final Connection connection;

    public CajaDAO() {
        this(DatabaseConnection.getInstance().getConnection());
    }

    CajaDAO(Connection connection) {
        this.connection = connection;
    }

    public Resumen calcular(LocalDate inicio, LocalDate fin) throws SQLException {
        if (inicio == null || fin == null || inicio.isAfter(fin) || fin.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Elija un período válido hasta hoy.");
        }
        // El historial incluye la entrega inicial. En ventas antiguas sin ese registro,
        // la diferencia entre el recibido y los movimientos corresponde a la entrega.
        // Un único SELECT evita combinar estados distintos durante un cobro concurrente.
        String sql = """
                WITH ventas_periodo AS (
                    SELECT v.id, ROUND(v.monto_total * 100) AS total,
                           ROUND(COALESCE(v.monto_recibido, 0) * 100) AS recibido,
                           COALESCE(SUM(ROUND(p.monto_pagado * 100)), 0) AS registrado,
                           SUM(CASE WHEN p.fecha > ? THEN ROUND(p.monto_pagado * 100) ELSE 0 END) AS posterior
                    FROM ventas v LEFT JOIN pagos_cuenta_corriente p ON p.venta_id = v.id
                    WHERE v.fecha BETWEEN ? AND ?
                    GROUP BY v.id
                )
                SELECT MIN(CASE WHEN registrado > recibido THEN id END) AS inconsistente,
                       COALESCE(SUM(total), 0) AS ventas,
                       COALESCE(SUM(total - recibido + posterior), 0) AS pendiente,
                       COALESCE(SUM(recibido - registrado), 0) + (
                           SELECT COALESCE(SUM(ROUND(monto_pagado * 100)), 0)
                           FROM pagos_cuenta_corriente WHERE fecha BETWEEN ? AND ?
                       ) AS cobrado
                FROM ventas_periodo
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, fin.toString());
            stmt.setString(2, inicio.toString());
            stmt.setString(3, fin.toString());
            stmt.setString(4, inicio.toString());
            stmt.setString(5, fin.toString());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) throw new SQLException("No se obtuvo el cierre de caja.");
                if (rs.getObject("inconsistente") != null) {
                    throw new SQLException("Los pagos de la venta Nº " + rs.getInt("inconsistente")
                            + " superan su total cobrado. Revise el historial.");
                }
                return new Resumen(rs.getDouble("ventas") / 100, rs.getDouble("pendiente") / 100,
                        rs.getDouble("cobrado") / 100);
            }
        }
    }
}
