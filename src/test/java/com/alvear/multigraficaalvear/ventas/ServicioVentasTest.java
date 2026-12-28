package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ServicioVentasTest {
    private final LocalDate dia = LocalDate.of(2025, 4, 10);
    private final Servicio servicio = new Servicio(7, "Vinilo", "Corte", 300);
    private final Map<Integer, Servicio> catalogo = Map.of(7, servicio);
    private final List<DetalleVenta> filas = new ArrayList<>();
    private final CarritoVenta carrito = new CarritoVenta(filas);
    private final List<Venta> ventas = new ArrayList<>();
    private final List<DetalleVenta> detalles = new ArrayList<>();
    private final ServicioVentas ventasApp = new ServicioVentas((venta, items) -> {
        ventas.add(venta);
        detalles.addAll(items);
    });

    @Test void preparaSinEscribirYConservaLosDatosMostradosAlConfirmar() throws SQLException {
        carrito.agregar(servicio, "2", "120,55");
        var preparada = ventasApp.preparar(3, dia, "Nota", "100,05", filas, catalogo);
        assertEquals(24110, preparada.cobro().total());
        assertEquals(14105, preparada.cobro().saldo());
        assertTrue(ventas.isEmpty());
        carrito.editar(0, "1", "95");
        ventasApp.registrar(preparada);
        assertEquals(1, ventas.size());
        Venta venta = ventas.get(0);
        assertEquals(3, venta.getClienteId());
        assertEquals("Venta de 1 items", venta.getDescripcion());
        assertEquals("Nota", venta.getDetalle());
        assertEquals(dia, venta.getFecha());
        assertEquals(241.10, venta.getMontoTotal());
        assertEquals(100.05, venta.getMontoRecibido());
        assertEquals(1, detalles.size());
        assertEquals(2, detalles.get(0).getCantidad());
        assertEquals(120.55, detalles.get(0).getPrecioUnitario());
    }

    @Test void rechazaCarritoVacioFechasPagosYServiciosNoVigentes() {
        assertThrows(IllegalArgumentException.class, () -> ventasApp.preparar(3, dia, "", "", filas, catalogo));
        carrito.agregar(servicio, "1", "12,50");
        for (String texto : List.of("12,51", "-1", "texto")) {
            assertThrows(IllegalArgumentException.class, () -> ventasApp.preparar(3, dia, "", texto, filas, catalogo));
        }
        assertThrows(IllegalArgumentException.class, () -> ventasApp.preparar(3, null, "", "", filas, catalogo));
        assertThrows(IllegalArgumentException.class, () -> ventasApp.preparar(3, dia, "", "", filas, Map.of()));
        servicio.setNombre("Otro");
        assertThrows(IllegalArgumentException.class, () -> ventasApp.preparar(3, dia, "", "", filas, catalogo));
        assertTrue(ventas.isEmpty());
    }

    @Test void laPreparacionNoComparteArticulosMutablesConElFormulario() throws SQLException {
        carrito.agregar(servicio, "2", "10");
        var preparada = ventasApp.preparar(3, dia, "", "15", filas, catalogo);
        filas.get(0).setCantidad(9);
        filas.get(0).setPrecioUnitario(20);
        ventasApp.registrar(preparada);
        assertEquals(2, detalles.get(0).getCantidad());
        assertEquals(10, detalles.get(0).getPrecioUnitario());
        assertEquals(2000, detalles.get(0).subtotalCentavos());
    }

    @Test void propagaFalloSinVaciarElBorrador() {
        carrito.agregar(servicio, "2", "10");
        var fallo = new SQLException("Fallo ficticio");
        var app = new ServicioVentas((venta, items) -> { throw fallo; });
        var preparada = app.preparar(3, dia, "", "", filas, catalogo);
        assertSame(fallo, assertThrows(SQLException.class, () -> app.registrar(preparada)));
        assertEquals(2000, carrito.total());
    }
}
