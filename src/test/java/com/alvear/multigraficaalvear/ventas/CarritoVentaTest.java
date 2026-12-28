package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CarritoVentaTest {
    private final List<DetalleVenta> filas = new ArrayList<>();
    private final CarritoVenta carrito = new CarritoVenta(filas);
    private final Servicio corte = new Servicio(5, "Corte", "Vinilo", 0);

    @Test void agregarSimularEditarYQuitarMantienePrecioYOrden() {
        assertEquals(0, carrito.total());
        carrito.agregar(corte, " 02 ", " 1.234,56 ");
        carrito.agregar(corte, "1", "0,05");
        assertEquals(246917, carrito.total());
        var primero = filas.get(0);
        assertEquals(30, carrito.simularEdicion(0, "3", "0,10").subtotalCentavos());
        assertSame(primero, filas.get(0));
        assertEquals(246917, carrito.total());

        carrito.editar(0, "3", "0,10");
        assertEquals("Corte", filas.get(0).getNombreServicio());
        assertEquals(5, filas.get(0).getServicioId());
        assertEquals(35, carrito.total());
        carrito.quitar(filas.get(0));
        assertEquals(5, carrito.total());
        carrito.vaciar();
        assertEquals(0, carrito.total());
    }

    @Test void noAlteraElCarritoAnteErroresDeCantidadPrecioOTotal() {
        carrito.agregar(corte, "2", "30");
        var original = filas.get(0);
        for (String cantidad : List.of("", "0", "-1", "1,5", "2147483648", "1e2")) {
            assertThrows(IllegalArgumentException.class, () -> carrito.editar(0, cantidad, "30"));
        }
        for (String precio : List.of("", "-1", "0", "1.50", "1,234", "10.000.000.000.000")) {
            assertThrows(IllegalArgumentException.class, () -> carrito.agregar(corte, "1", precio));
        }
        assertThrows(IllegalArgumentException.class, () -> carrito.agregar(corte, "1", "9.999.999.999.999"));
        assertThrows(IllegalArgumentException.class, () -> carrito.editar(0, "2147483647", "9000000000000"));
        assertEquals(List.of(original), filas);
        assertEquals(6000, carrito.total());
    }

    @Test void losBotonesRespetanElMinimoYDetectanDesbordamiento() {
        assertEquals(1, CarritoVenta.cambiarCantidad("", 1));
        assertEquals(1, CarritoVenta.cambiarCantidad("1", -1));
        assertEquals(3, CarritoVenta.cambiarCantidad("2", 1));
        assertThrows(ArithmeticException.class, () -> CarritoVenta.cambiarCantidad("2147483647", 1));
    }
}
