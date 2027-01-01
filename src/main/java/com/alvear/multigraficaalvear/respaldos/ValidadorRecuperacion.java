package com.alvear.multigraficaalvear.respaldos;

import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Controles de negocio exclusivos de la recuperación. No modifica la copia. */
final class ValidadorRecuperacion {
    private ValidadorRecuperacion() {}

    // Incluir ventas sin pagos y pagos huérfanos, incluso en esquemas sin claves foráneas.
    private static final String VENTAS = """
            SELECT v.id, v.fecha, v.monto_total, v.monto_recibido,
                   p.venta_id, p.id AS pago, p.fecha AS fecha_pago, p.monto_pagado
            FROM ventas v FULL OUTER JOIN pagos_cuenta_corriente p ON p.venta_id = v.id
            ORDER BY v.id, p.id
            """;

    static String validar(Statement st) throws SQLException {
        validarVentas(st);
        validarPrecios(st);
        ReferenciasRespaldo.validar(st);
        return TotalesRespaldo.validar(st);
    }

    private static void validarVentas(Statement st) throws SQLException {
        try (var filas = st.executeQuery(VENTAS)) {
            boolean hayFila = filas.next();
            while (hayFila) {
                long id = filas.getLong("id");
                if (filas.wasNull()) {
                    throw new SQLException("El pago #" + filas.getLong("pago") + " no tiene una venta válida.");
                }
                String venta = "venta #" + id;
                LocalDate dia = fecha(filas.getObject("fecha"), venta);
                long recibido = recibidoDeVenta(filas, venta);
                long disponible = recibido;
                do {
                    if (filas.getObject("venta_id") != null) {
                        long pago = validarPago(filas, venta, dia);
                        if (pago > disponible) {
                            throw new SQLException("Los pagos de la " + venta + " superan el importe recibido de $"
                                    + Importes.formato(recibido / 100d) + ".");
                        }
                        disponible -= pago;
                    }
                    hayFila = filas.next();
                } while (hayFila && filas.getLong("id") == id);
                // El remanente puede ser un anticipo histórico sin movimiento individual.
            }
        }
    }

    private static long recibidoDeVenta(ResultSet fila, String venta) throws SQLException {
        long total = importe(fila.getObject("monto_total"), "total", venta);
        // VentaDAO y PagoDAO interpretan el NULL histórico como ausencia de cobros.
        Object acumulado = fila.getObject("monto_recibido");
        long recibido = acumulado == null ? 0 : importe(acumulado, "recibido", venta);
        if (recibido > total) {
            throw new SQLException("El importe recibido en la " + venta + " supera el total.");
        }
        return recibido;
    }

    private static long validarPago(ResultSet fila, String venta, LocalDate diaVenta) throws SQLException {
        long id = fila.getLong("pago");
        if (fila.wasNull()) throw new SQLException("Hay un pago sin identificador en la " + venta + ".");
        String pago = "pago #" + id + " de la " + venta;
        if (fecha(fila.getObject("fecha_pago"), pago).isBefore(diaVenta)) {
            throw new SQLException("La fecha del " + pago + " es anterior a la venta.");
        }
        return importe(fila.getObject("monto_pagado"), "pagado", pago);
    }

    private static void validarPrecios(Statement st) throws SQLException {
        try (var detalles = st.executeQuery("SELECT id, venta_id, cantidad, precio_unitario FROM detalle_ventas")) {
            while (detalles.next()) {
                String detalle = "detalle #" + detalles.getLong("id");
                Object cantidad = detalles.getObject("cantidad");
                if (!(cantidad instanceof Number numero) || numero.doubleValue() < 1
                        || numero.doubleValue() != numero.intValue()) {
                    throw new SQLException("La cantidad del " + detalle + " de la venta #"
                            + detalles.getLong("venta_id") + " debe ser un entero positivo hasta 2.147.483.647.");
                }
                importe(detalles.getObject("precio_unitario"), "precio unitario", detalle);
            }
        }
        try (var servicios = st.executeQuery("SELECT id, precio_sugerido FROM servicios")) {
            while (servicios.next()) {
                Object precio = servicios.getObject("precio_sugerido");
                // Un servicio a cotizar puede no tener precio sugerido.
                if (precio != null) importe(precio, "precio sugerido", "servicio #" + servicios.getLong("id"));
            }
        }
    }

    // getDouble puede convertir texto o NULL en cero. Verificar el tipo antes de redondear.
    private static long importe(Object valor, String campo, String registro) throws SQLException {
        String mensaje = "Hay un importe inválido (" + campo + ") en " + registro + ".";
        if (!(valor instanceof Number numero) || numero.doubleValue() < 0) throw new SQLException(mensaje);
        try {
            return Importes.centavos(numero.doubleValue());
        } catch (IllegalArgumentException ex) {
            throw new SQLException(mensaje, ex);
        }
    }

    private static LocalDate fecha(Object dato, String registro) throws SQLException {
        // getString puede ocultar un BLOB que Caja no encuentra al filtrar por fecha.
        if (dato != null && !(dato instanceof String)) {
            throw new SQLException("La fecha en " + registro + " debe estar guardada como texto.");
        }
        String valor = (String) dato;
        if (valor == null || valor.isBlank()) throw new SQLException("Falta la fecha en " + registro + ".");
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException ex) {
            throw new SQLException("Hay una fecha inválida en " + registro + " (" + valor + ").", ex);
        }
    }
}
