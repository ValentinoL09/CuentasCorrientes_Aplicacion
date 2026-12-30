package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.config.Transaccion;
import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.pagos.ReglasPago;
import com.alvear.multigraficaalvear.pagos.RepositorioPagos;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PagoDAO implements RepositorioPagos {
    private final FuenteConexion fuente;

    public PagoDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    PagoDAO(Connection connection) {
        this(() -> connection);
    }

    @Override
    public void registrar(Venta venta, Pago pago) throws SQLException {
        var cobro = ReglasPago.alta(venta, pago, LocalDate.now());
        var connection = fuente.obtener();
        Transaccion.ejecutar(connection, () -> {
            actualizarRecibido(connection, venta, cobro.recibido() / 100.0);
            insertarMovimiento(connection, pago);
        });
    }

    @Override
    public CobroVenta corregirMonto(Venta venta, Pago pago, double nuevoMonto) throws SQLException {
        var cobro = ReglasPago.correccion(venta, pago, nuevoMonto);
        var connection = fuente.obtener();
        Transaccion.ejecutar(connection, () -> {
            actualizarRecibido(connection, venta, cobro.recibido() / 100.0);
            String sql = """
                    UPDATE pagos_cuenta_corriente SET monto_pagado = ?
                    WHERE id = ? AND venta_id = ? AND monto_pagado = ? AND fecha = ?
                    """;
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setDouble(1, nuevoMonto);
                stmt.setInt(2, pago.getId());
                stmt.setInt(3, venta.getId());
                stmt.setDouble(4, pago.getMontoPagado());
                stmt.setString(5, pago.getFecha().toString());
                verificarCambio(stmt.executeUpdate());
            }
            auditarCambio(connection, pago, nuevoMonto);
        });
        return cobro;
    }

    // Los importes y la fecha deben seguir siendo los que vio el operador.
    // Si otra PC cobró o modificó la venta, se cancela toda la operación.
    private void actualizarRecibido(Connection connection, Venta venta, double recibido) throws SQLException {
        String sql = """
                UPDATE ventas SET monto_recibido = ?
                WHERE id = ? AND COALESCE(cliente_id, 0) = ? AND monto_total = ?
                  AND COALESCE(monto_recibido, 0) = ? AND fecha = ?
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setDouble(1, recibido);
            stmt.setInt(2, venta.getId());
            stmt.setInt(3, venta.getClienteId());
            stmt.setDouble(4, venta.getMontoTotal());
            stmt.setDouble(5, venta.getMontoRecibido());
            stmt.setString(6, venta.getFecha().toString());
            verificarCambio(stmt.executeUpdate());
        }
        // Comparar con lo que había antes de este cambio, aún sin tocar el historial.
        String movimientos = "SELECT SUM(ROUND(monto_pagado * 100)) FROM pagos_cuenta_corriente WHERE venta_id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(movimientos)) {
            stmt.setInt(1, venta.getId());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next() && rs.getLong(1) > Importes.centavos(venta.getMontoRecibido())) {
                    throw new IllegalStateException("El historial supera el total cobrado. Revise esta venta antes de modificarla.");
                }
            }
        }
    }

    private void verificarCambio(int filas) {
        if (filas != 1) {
            throw new IllegalStateException("La venta o el pago cambió. Revise los datos actualizados antes de continuar.");
        }
    }

    private void auditarCambio(Connection connection, Pago pago, double nuevoMonto) throws SQLException {
        String sql = """
                INSERT INTO auditoria (tabla_afectada, registro_id, tipo_operacion, datos_anteriores, fecha_hora)
                VALUES ('pagos_cuenta_corriente', ?, 'UPDATE', ?, datetime('now', 'localtime'))
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, pago.getId());
            stmt.setString(2, String.format(Locale.ROOT,
                    "{\"venta_id\":%d,\"fecha\":\"%s\",\"monto_pagado\":%.2f,\"monto_nuevo\":%.2f}",
                    pago.getVentaId(), pago.getFecha(), pago.getMontoPagado(), nuevoMonto));
            if (stmt.executeUpdate() != 1) throw new SQLException("No se registró la corrección.");
        }
    }

    // Solo se invoca dentro de la transacción de venta o de cobro.
    static void insertarMovimiento(Connection connection, Pago pago) throws SQLException {
        String sql = "INSERT INTO pagos_cuenta_corriente (venta_id, monto_pagado, fecha) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, pago.getVentaId());
            stmt.setDouble(2, pago.getMontoPagado());
            stmt.setString(3, pago.getFecha().toString());
            if (stmt.executeUpdate() != 1) throw new SQLException("No se pudo registrar el pago.");
        }
    }

    public List<Pago> obtenerPorVenta(int ventaId) throws SQLException {
        var connection = fuente.obtener();
        List<Pago> pagos = new ArrayList<>();
        String sql = "SELECT * FROM pagos_cuenta_corriente WHERE venta_id = ? ORDER BY fecha, id";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, ventaId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    pagos.add(new Pago(rs.getInt("id"), ventaId, rs.getDouble("monto_pagado"),
                            LocalDate.parse(rs.getString("fecha"))));
                }
            }
        }
        return pagos;
    }
}
