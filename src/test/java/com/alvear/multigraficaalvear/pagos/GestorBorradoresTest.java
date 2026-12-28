package com.alvear.multigraficaalvear.pagos;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class GestorBorradoresTest {
    private final GestorBorradores gestor = new GestorBorradores();
    private final LocalDate hoy = LocalDate.of(2026, 1, 14);

    @Test void mantieneElOrdenDeCargaAlEditarYRecorreCircularmente() {
        assertTrue(gestor.siguiente(null).isEmpty());
        gestor.guardar(30, "20", hoy);
        gestor.guardar(12, "15", hoy);
        gestor.guardar(30, "20,50", hoy.minusDays(1));
        assertEquals(2, gestor.cantidad());
        assertEquals(30, gestor.siguiente(null).orElseThrow());
        assertEquals(30, gestor.siguiente(40).orElseThrow());
        assertEquals(12, gestor.siguiente(30).orElseThrow());
        assertEquals(30, gestor.siguiente(12).orElseThrow());
        assertEquals(new GestorBorradores.Borrador("20,50", hoy.minusDays(1)), gestor.obtener(30));
    }

    @Test void conservaEdicionesIncompletasYPermiteLimpiarCadaVentaPorSeparado() {
        gestor.guardar(2, "10,", null);
        gestor.guardar(4, "12", hoy);
        gestor.guardar(4, "  ", hoy);
        assertNull(gestor.obtener(4));
        assertEquals(2, gestor.siguiente(2).orElseThrow());
        assertEquals(new GestorBorradores.Borrador("10,", null), gestor.obtener(2));
        gestor.limpiar(2);
        assertEquals(0, gestor.cantidad());
    }
}
