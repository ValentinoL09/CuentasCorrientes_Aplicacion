package com.alvear.multigraficaalvear.pagos;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ReglasPagoTest {
    private final LocalDate fecha = LocalDate.of(2025, 2, 3);
    private final LocalDate hoy = fecha.plusDays(10);
    private final Venta venta = new Venta(5, 1, "Lona", 120.15, 100, fecha, "");

    @Test void losDosExtremosDelPeriodoSonValidos() {
        for (var dia : new LocalDate[]{fecha, hoy}) {
            assertTrue(ReglasPago.fechaValida(fecha, dia, hoy));
            assertEquals(new CobroVenta(12015, 12015), ReglasPago.alta(venta, new Pago(5, 20.15, dia), hoy));
        }
        assertEquals(100, venta.getMontoRecibido());
    }

    @Test void elCalendarioYElRegistroRechazanLasMismasFechas() {
        assertFalse(ReglasPago.fechaValida(null, fecha, hoy));
        for (var dia : new LocalDate[]{null, fecha.minusDays(1), hoy.plusDays(1)}) {
            assertFalse(ReglasPago.fechaValida(fecha, dia, hoy));
            assertThrows(IllegalArgumentException.class, () -> ReglasPago.alta(venta, new Pago(5, 10, dia), hoy));
        }
    }

    @Test void rechazaReingresarUnPagoOEditarUnoSinFecha() {
        var yaRegistrado = new Pago(7, 5, 10, fecha);
        assertThrows(IllegalArgumentException.class, () -> ReglasPago.alta(venta, yaRegistrado, hoy));
        var sinFecha = new Pago(7, 5, 10, null);
        assertThrows(IllegalArgumentException.class, () -> ReglasPago.correccion(venta, sinFecha, 20));
    }

    @Test void validaLaVentaYElImporteAntesDeModificar() {
        assertThrows(IllegalArgumentException.class, () -> ReglasPago.alta(venta, new Pago(6, 10, fecha), hoy));
        assertThrows(IllegalArgumentException.class, () -> ReglasPago.correccion(venta, new Pago(5, 10, fecha), 20));
        assertThrows(IllegalArgumentException.class, () -> ReglasPago.correccion(venta, new Pago(7, 6, 10, fecha), 20));
        var pago = new Pago(7, 5, 10, fecha);
        for (double valor : new double[]{0, 10, 30.16, 2.001}) {
            assertThrows(IllegalArgumentException.class, () -> ReglasPago.correccion(venta, pago, valor));
        }
        assertEquals(1, ReglasPago.correccion(venta, pago, 30.14).saldo());
        assertEquals(0, ReglasPago.correccion(venta, pago, 30.15).saldo());
    }
}
