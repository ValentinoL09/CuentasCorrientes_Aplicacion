package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CalculadoraServicioTest {
    private final CalculadoraServicio calculadora = new CalculadoraServicio();
    private final FichaServicio vinilo = new FichaServicio(12, "Impresión", "Vinilos", 12500.0, null, null);

    @Test void reiniciaSoloSiCambiaLaFichaPresentada() {
        assertTrue(calculadora.mostrar(vinilo));
        assertEquals(3750000, calculadora.estimar(3).orElseThrow());
        assertFalse(calculadora.mostrar(vinilo.conPrecio(1375000)));
        assertEquals(4125000, calculadora.estimar(3).orElseThrow());
        assertTrue(calculadora.mostrar(vinilo.conId(27).conPrecio(800000)));
        assertEquals(800000, calculadora.estimar(1).orElseThrow());
    }

    @Test void evitaUnProductoFueraDeRangoAntesDeMultiplicar() {
        calculadora.mostrar(vinilo.conPrecio(999_999_999_999_999L));
        assertTrue(calculadora.estimar(999999).isEmpty());
        assertEquals(999_999_999_999_999L, calculadora.estimar(1).orElseThrow());
    }

    @Test void noCotizaSiFaltaPrecioOCantidad() {
        assertTrue(calculadora.estimar(1).isEmpty());
        calculadora.mostrar(vinilo);
        assertTrue(calculadora.estimar(0).isEmpty());
        calculadora.mostrar(new FichaServicio(31, "Diseño", null, null, null, null));
        assertTrue(calculadora.estimar(1).isEmpty());
    }
}
