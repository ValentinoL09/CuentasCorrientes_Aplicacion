package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;

import java.time.LocalDate;
import java.util.List;

public final class ReglasVenta {
    private ReglasVenta() {}

    public static boolean fechaValida(LocalDate fecha, LocalDate hoy) {
        return fecha != null && !fecha.isAfter(hoy);
    }

    /** Un carrito vacío se puede mostrar, pero no registrar. */
    public static long total(List<DetalleVenta> detalles) {
        long suma = 0;
        try {
            for (DetalleVenta detalle : detalles) {
                suma = Math.addExact(suma, detalle.subtotalCentavos());
            }
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("El total de la venta es demasiado grande.", e);
        }
        Importes.validar(suma / 100.0);
        return suma;
    }

    public static void validarRegistro(Venta venta, List<DetalleVenta> detalles, LocalDate hoy) {
        if (!fechaValida(venta.getFecha(), hoy)) {
            throw new IllegalArgumentException("Seleccione una fecha de venta hasta hoy.");
        }
        long total = total(detalles);
        // Comparación exacta en el límite del modelo histórico. No redondear el total declarado.
        if (detalles.isEmpty() || total / 100.0 != venta.getMontoTotal()) {
            throw new IllegalArgumentException("Verifique los artículos y el total de la venta.");
        }
        var cobro = new CobroVenta(total, Importes.validar(venta.getMontoRecibido()));
        cobro.validar();
    }
}
