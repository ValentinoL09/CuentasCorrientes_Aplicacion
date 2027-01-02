package com.alvear.multigraficaalvear.caja;

import java.time.LocalDate;
import java.util.List;

/** Importes en centavos. Los cobros de ventas anteriores no reducen el pendiente del período. */
public record Cierre(long vendido, long propio, long anteriores, int cantidad, List<Movimiento> movimientos) {
    public Cierre {
        Math.addExact(propio, anteriores);
        movimientos = List.copyOf(movimientos);
    }

    public long pendiente() { return vendido - propio; }
    public long cobrado() { return Math.addExact(propio, anteriores); }

    public record Abono(int id, LocalDate fecha, long monto, boolean anticipoHistorico) {}

    public record VentaAlCierre(int id, int clienteId, String cliente, String detalle, LocalDate fecha,
                                long total, long saldo, List<Abono> abonos) {
        public VentaAlCierre { abonos = List.copyOf(abonos); }
    }

    public enum Tipo { VENTA, PAGO, ANTERIOR }

    public record Movimiento(LocalDate fecha, VentaAlCierre venta, Tipo tipo, long cobrado) {
        public long vendido() { return tipo == Tipo.VENTA ? venta.total() : 0; }
    }

    /** Conversión a pesos para los consumidores del resumen anterior. */
    public record Resumen(double ventas, double pendiente, double cobrado) {}

    public Resumen resumen() {
        return new Resumen(vendido / 100d, pendiente() / 100d, cobrado() / 100d);
    }
}
