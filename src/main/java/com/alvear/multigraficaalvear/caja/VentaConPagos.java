package com.alvear.multigraficaalvear.caja;

import com.alvear.multigraficaalvear.caja.Cierre.Abono;
import java.time.LocalDate;
import java.util.List;

/** Historial completo de una venta, incluidos los pagos posteriores al período consultado. */
public record VentaConPagos(int id, int clienteId, String cliente, String detalle, LocalDate fecha,
                           long total, long recibido, List<Abono> pagos) {
    public VentaConPagos { pagos = List.copyOf(pagos); }
}
