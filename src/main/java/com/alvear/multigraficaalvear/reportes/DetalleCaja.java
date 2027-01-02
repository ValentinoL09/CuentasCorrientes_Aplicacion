package com.alvear.multigraficaalvear.reportes;

import com.alvear.multigraficaalvear.caja.Cierre;
import com.alvear.multigraficaalvear.caja.Cierre.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/** Proyección del mismo cierre que ve el usuario. Los importes son centavos. */
record DetalleCaja(List<VentaAlCierre> ventas, List<Cobro> anteriores, int cantidadPagos,
                   int saldadas, int parciales, int sinPagos) {
    record Cobro(VentaAlCierre venta, Abono pago, long previo) {
        long saldo() { return previo - pago.monto(); }
    }

    static DetalleCaja de(Cierre cierre, LocalDate inicio, LocalDate fin) {
        var ventas = new ArrayList<VentaAlCierre>();
        var antiguas = new LinkedHashMap<Integer, VentaAlCierre>();
        int pagos = 0, saldadas = 0, parciales = 0, sinPagos = 0;
        long vendido = 0, propio = 0, anterior = 0;
        for (Movimiento fila : cierre.movimientos()) {
            VentaAlCierre v = fila.venta();
            if (fila.tipo() == Tipo.ANTERIOR) antiguas.putIfAbsent(v.id(), v);
            // Los pagos posteriores a la venta ya están incluidos en el historial de la fila VENTA.
            if (fila.tipo() != Tipo.VENTA) continue;
            ventas.add(v);
            vendido += v.total();
            propio += v.total() - v.saldo();
            pagos += v.abonos().size();
            if (v.saldo() == 0) saldadas++;
            else if (v.saldo() == v.total()) sinPagos++;
            else parciales++;
        }
        var abonos = new ArrayList<Cobro>();
        for (VentaAlCierre venta : antiguas.values()) {
            // Partir del saldo al cierre y deshacer cada pago en orden inverso.
            long saldo = venta.saldo();
            var historial = venta.abonos();
            for (int i = historial.size() - 1; i >= 0; i--) {
                Abono pago = historial.get(i);
                if (pago.fecha().isBefore(inicio) || pago.fecha().isAfter(fin)) continue;
                saldo += pago.monto();
                anterior += pago.monto();
                abonos.add(new Cobro(venta, pago, saldo));
            }
        }
        abonos.sort(Comparator.comparing((Cobro c) -> c.pago().fecha())
                .thenComparingInt(c -> c.venta().id()).thenComparingInt(c -> c.pago().id()).reversed());
        if (ventas.size() != cierre.cantidad() || vendido != cierre.vendido()
                || propio != cierre.propio() || anterior != cierre.anteriores()) {
            throw new IllegalArgumentException("Los movimientos no coinciden con el cierre.");
        }
        return new DetalleCaja(List.copyOf(ventas), List.copyOf(abonos), pagos + abonos.size(),
                saldadas, parciales, sinPagos);
    }
}
