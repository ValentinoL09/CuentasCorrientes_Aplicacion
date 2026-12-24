package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CajaDAO {
    public record Resumen(double ventas, double pendiente, double cobrado) {}

    // El detalle usa centavos. Solo se convierte a pesos para el informe existente.
    public record Abono(int id, LocalDate fecha, long monto, boolean anticipoHistorico) {}
    public record VentaAlCierre(int id, int clienteId, String cliente, String detalle, LocalDate fecha,
                                long total, long saldo, List<Abono> abonos) {
        public VentaAlCierre { abonos = List.copyOf(abonos); }
    }
    public enum Tipo { VENTA, PAGO, ANTERIOR }
    public record Movimiento(LocalDate fecha, VentaAlCierre venta, Tipo tipo, long cobrado) {
        public long vendido() { return tipo == Tipo.VENTA ? venta.total() : 0; }
    }
    public record Cierre(long vendido, long propio, long anteriores, int cantidad, List<Movimiento> movimientos) {
        public Cierre { movimientos = List.copyOf(movimientos); }
        public long pendiente() { return vendido - propio; }
        public long cobrado() { return Math.addExact(propio, anteriores); }
        public Resumen resumen() { return new Resumen(vendido / 100d, pendiente() / 100d, cobrado() / 100d); }
    }

    private final Connection connection;

    public CajaDAO() {
        this(DatabaseConnection.getInstance().getConnection());
    }

    CajaDAO(Connection connection) {
        this.connection = connection;
    }

    public Resumen calcular(LocalDate inicio, LocalDate fin) throws SQLException {
        return consultar(inicio, fin).resumen();
    }

    // Una lectura para la tabla, las tarjetas y el detalle. También necesitamos los abonos
    // posteriores al cierre para identificar anticipos históricos sin duplicar importes.
    private static final String CONSULTA = """
            WITH relevantes AS (
                SELECT id FROM ventas WHERE fecha BETWEEN ? AND ?
                UNION
                SELECT venta_id FROM pagos_cuenta_corriente WHERE fecha BETWEEN ? AND ?
            )
            SELECT r.id, v.cliente_id, v.fecha, v.monto_total, v.monto_recibido,
                   COALESCE(NULLIF(TRIM(c.nombre_empresa), ''), 'Cliente #' || v.cliente_id, 'Sin cliente') AS cliente,
                   COALESCE(NULLIF(TRIM(v.detalle), ''), v.descripcion, '') AS detalle,
                   p.id AS pago, p.fecha AS fecha_pago, p.monto_pagado
            FROM relevantes r
            LEFT JOIN ventas v ON v.id = r.id
            LEFT JOIN clientes c ON c.id = v.cliente_id
            LEFT JOIN pagos_cuenta_corriente p ON p.venta_id = r.id
            ORDER BY r.id DESC, p.fecha, p.id
            """;

    public Cierre consultar(LocalDate inicio, LocalDate fin) throws SQLException {
        if (inicio == null || fin == null || inicio.isAfter(fin) || fin.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Elegí un período válido hasta hoy.");
        }
        List<Movimiento> filas = new ArrayList<>();
        long vendido = 0, propio = 0, anteriores = 0;
        int cantidad = 0;
        try (var stmt = connection.prepareStatement(CONSULTA)) {
            stmt.setString(1, inicio.toString());
            stmt.setString(2, fin.toString());
            stmt.setString(3, inicio.toString());
            stmt.setString(4, fin.toString());
            try (var rs = stmt.executeQuery()) {
                boolean hayFila = rs.next();
                while (hayFila) {
                    int id = rs.getInt("id");
                    int clienteId = rs.getInt("cliente_id");
                    String nombre = rs.getString("cliente");
                    String detalle = rs.getString("detalle");
                    LocalDate fecha = fecha(rs, "fecha", id);
                    long total = Importes.centavos(rs.getDouble("monto_total"));
                    long recibido = Importes.centavos(rs.getDouble("monto_recibido"));
                    if (recibido < 0 || recibido > total) throw inconsistente(id);
                    List<Abono> abonos = new ArrayList<>();
                    long sinRegistro = recibido, saldo = total - recibido;
                    do {
                        if (rs.getObject("pago") != null) {
                            LocalDate dia = fecha(rs, "fecha_pago", id);
                            long monto = Importes.centavos(rs.getDouble("monto_pagado"));
                            if (dia.isBefore(fecha) || monto < 0 || monto > sinRegistro) throw inconsistente(id);
                            sinRegistro -= monto;
                            if (dia.isAfter(fin)) saldo += monto;
                            else abonos.add(new Abono(rs.getInt("pago"), dia, monto, false));
                        }
                        hayFila = rs.next();
                    } while (hayFila && rs.getInt("id") == id);

                    if (sinRegistro > 0) abonos.add(0, new Abono(0, fecha, sinRegistro, true));
                    var venta = new VentaAlCierre(id, clienteId, nombre, detalle, fecha, total, saldo, abonos);
                    boolean anterior = fecha.isBefore(inicio);
                    long entrega = 0;
                    for (Abono abono : abonos) {
                        if (abono.fecha().isBefore(inicio)) continue;
                        if (anterior) anteriores = Math.addExact(anteriores, abono.monto());
                        else propio = Math.addExact(propio, abono.monto());
                        // La fila de venta reúne lo recibido ese día. El detalle conserva cada pago.
                        if (abono.fecha().equals(fecha)) entrega += abono.monto();
                        else filas.add(new Movimiento(abono.fecha(), venta, anterior ? Tipo.ANTERIOR : Tipo.PAGO, abono.monto()));
                    }
                    if (!anterior) {
                        cantidad++;
                        vendido = Math.addExact(vendido, total);
                        filas.add(new Movimiento(fecha, venta, Tipo.VENTA, entrega));
                    }
                }
            }
            Math.addExact(propio, anteriores);
        } catch (ArithmeticException ex) {
            throw new SQLException("El total supera el límite permitido. Elegí un período más corto.", ex);
        }
        filas.sort(Comparator.comparing(Movimiento::fecha).thenComparingInt(m -> m.venta().id()).reversed());
        return new Cierre(vendido, propio, anteriores, cantidad, filas);
    }

    private static LocalDate fecha(ResultSet rs, String campo, int id) throws SQLException {
        String valor = rs.getString(campo);
        if (valor == null) throw inconsistente(id);
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException ex) {
            throw inconsistente(id);
        }
    }

    private static SQLException inconsistente(int id) {
        return new SQLException("Revisá los importes y las fechas de la venta #" + id + " y sus pagos.");
    }
}
