package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.Venta;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.alvear.multigraficaalvear.controllers.EntradaHistorial.Estado.*;

class EntradaHistorialTest {
    private EntradaHistorial fila(int id, String cliente, String detalle, double pago) {
        var v = new Venta(id, 1, "Venta de 1 items", 32500, pago, LocalDate.of(2026,12,23), detalle);
        v.setNombreCliente(cliente);
        return EntradaHistorial.de(v);
    }

    @Test void buscaDetalleClienteYNumero() {
        var f = fila(37, "Impresión Sur", "Plóter · Prueba casa", 12000);
        for (String q : List.of("  PRUEBA casa ", "plotER", "impresion", "37", "#37", "Sur")) {
            assertTrue(f.coincide(SelectorVenta.normal(q), null), q);
        }
        assertFalse(f.coincide("otro", null));
    }

    @Test void aplicaAmbosFiltrosSinCambiarElSaldo() {
        var f = fila(1, "Taller Sur", "Prueba casa", 12000);
        assertTrue(f.coincide("prueba casa", PARCIAL));
        assertFalse(f.coincide("prueba casa", SALDADA));
        assertFalse(f.coincide("prueba casa", SIN_PAGOS));
        assertFalse(f.coincide("otro", PARCIAL));
        assertEquals(20500, f.venta().getSaldoPendiente());
    }

    @Test void admiteVentasAntiguasSinDetalle() {
        var f = fila(73, null, null, 0);
        assertTrue(f.coincide("", SIN_PAGOS));
        assertTrue(f.coincide("#73", null));
        assertFalse(f.coincide("null", null));
        assertEquals(SALDADA, fila(3, "Cliente", null, 32500).estado());
    }

    @Test void calculaEnCentavosSinClasificarMontosInconsistentesComoPagados() {
        assertEquals(PARCIAL, fila(1, "A", "", 32499.99).estado());
        assertEquals(SALDADA, fila(2, "B", "", 32499.999999).estado());
        assertEquals(INVALIDA, fila(3, "C", "", 32501).estado());
        assertEquals(INVALIDA, fila(4, "D", "", -1).estado());
        assertEquals(VACIA, EntradaHistorial.Estado.calcular(0, 0));
    }
}
