package com.alvear.multigraficaalvear.caja;

import com.alvear.multigraficaalvear.caja.Cierre.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Acumula un único cierre en centavos, sin acceder a la base ni a la interfaz. */
final class CalculadoraCierre {
    private final PeriodoCaja periodo;
    private final List<Movimiento> filas = new ArrayList<>();
    private long vendido, propio, anteriores;
    private int cantidad;

    CalculadoraCierre(PeriodoCaja periodo) {
        this.periodo = periodo;
    }

    void agregar(VentaConPagos datos) {
        var venta = alCierre(datos);
        boolean anterior = venta.fecha().isBefore(periodo.inicio());
        long entrega = 0;
        for (var pago : venta.abonos()) {
            if (pago.fecha().isBefore(periodo.inicio())) continue;
            if (anterior) anteriores = Math.addExact(anteriores, pago.monto());
            else propio = Math.addExact(propio, pago.monto());

            // Los pagos del día de venta comparten su fila, pero se mantienen separados en el detalle.
            if (pago.fecha().equals(venta.fecha())) entrega += pago.monto();
            else filas.add(new Movimiento(pago.fecha(), venta, anterior ? Tipo.ANTERIOR : Tipo.PAGO, pago.monto()));
        }
        if (!anterior) {
            vendido = Math.addExact(vendido, venta.total());
            cantidad++;
            filas.add(new Movimiento(venta.fecha(), venta, Tipo.VENTA, entrega));
        }
    }

    private VentaAlCierre alCierre(VentaConPagos venta) {
        long sinRegistro = venta.recibido();
        if (sinRegistro < 0 || sinRegistro > venta.total() || venta.fecha().isAfter(periodo.fin())) {
            throw inconsistente(venta.id());
        }
        long saldo = venta.total() - venta.recibido();
        var abonos = new ArrayList<Abono>();
        for (var pago : venta.pagos()) {
            if (pago.fecha().isBefore(venta.fecha()) || pago.monto() < 0 || pago.monto() > sinRegistro) {
                throw inconsistente(venta.id());
            }
            // Restar también los posteriores para que no se confundan con una entrega histórica.
            sinRegistro -= pago.monto();
            if (pago.fecha().isAfter(periodo.fin())) saldo += pago.monto();
            else abonos.add(pago);
        }
        if (sinRegistro > 0) abonos.add(0, new Abono(0, venta.fecha(), sinRegistro, true));
        return new VentaAlCierre(venta.id(), venta.clienteId(), venta.cliente(), venta.detalle(),
                venta.fecha(), venta.total(), saldo, abonos);
    }

    Cierre cerrar() {
        filas.sort(Comparator.comparing(Movimiento::fecha).thenComparingInt(m -> m.venta().id()).reversed());
        return new Cierre(vendido, propio, anteriores, cantidad, filas);
    }

    private static IllegalArgumentException inconsistente(int id) {
        return new IllegalArgumentException("Revisá los importes y las fechas de la venta #" + id + " y sus pagos.");
    }
}
