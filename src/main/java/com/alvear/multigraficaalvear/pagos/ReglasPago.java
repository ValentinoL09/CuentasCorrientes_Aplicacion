package com.alvear.multigraficaalvear.pagos;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;

import java.time.LocalDate;

public final class ReglasPago {
    private ReglasPago() {}

    public static boolean fechaValida(LocalDate venta, LocalDate pago, LocalDate hoy) {
        return venta != null && pago != null && !pago.isBefore(venta) && !pago.isAfter(hoy);
    }

    public static CobroVenta alta(Venta venta, Pago pago, LocalDate hoy) {
        if (pago.getVentaId() != venta.getId() || pago.getId() != 0) {
            throw new IllegalArgumentException("El pago debe ser nuevo y corresponder a esta venta.");
        }
        if (!fechaValida(venta.getFecha(), pago.getFecha(), hoy)) {
            throw new IllegalArgumentException("La fecha del pago debe estar entre la venta y hoy.");
        }
        return venta.cobroConCambio(0, pago.getMontoPagado());
    }

    public static CobroVenta correccion(Venta venta, Pago pago, double monto) {
        if (pago.getVentaId() != venta.getId() || pago.getId() <= 0 || pago.getFecha() == null) {
            throw new IllegalArgumentException("Seleccione un pago de esta venta.");
        }
        if (Importes.validar(monto) == Importes.centavos(pago.getMontoPagado())) {
            throw new IllegalArgumentException("El importe no cambió.");
        }
        return venta.cobroConCambio(pago.getMontoPagado(), monto);
    }
}
