package com.alvear.multigraficaalvear.caja;

import com.alvear.multigraficaalvear.caja.Cierre.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.caja.FiltroMovimientos.Filtro.*;
import static org.junit.jupiter.api.Assertions.*;

class FiltroMovimientosTest {
    private final LocalDate dia = LocalDate.of(2025, 3, 10);
    private final List<Movimiento> movimientos = List.of(
            fila(21, "Café del Parque", "Calendarios 2027", Tipo.VENTA, 0),
            fila(20, "Ruta 1", "Lona para el frente", Tipo.VENTA, 1_500_000),
            fila(11, "Estudio Lago", "Cartel exterior", Tipo.VENTA, 1_000_000),
            fila(10, "Gráfica Norte", "Logo en vinilo", Tipo.VENTA, 2_500_000),
            fila(1, "Taller Sur", "Ploteo de vidriera", Tipo.ANTERIOR, 2_000_000));
    private final FiltroMovimientos indice = new FiltroMovimientos(movimientos);

    private Movimiento fila(int id, String cliente, String detalle, Tipo tipo, long cobrado) {
        var fecha = tipo == Tipo.VENTA ? dia : dia.minusDays(1);
        var pagos = cobrado == 0 ? List.<Abono>of() : List.of(new Abono(id, dia, cobrado, false));
        var venta = new VentaAlCierre(id, id, cliente, detalle, fecha, 10_000_000,
                10_000_000 - cobrado, pagos);
        return new Movimiento(dia, venta, tipo, cobrado);
    }

    @Test void elNumeroEsExactoAunqueAparezcaEnElNombreDeOtroCliente() {
        for (String texto : List.of("1", "#1", " # 1 ", "#   1")) {
            var resultado = indice.aplicar(texto, TODOS);
            assertEquals(List.of(movimientos.get(4)), resultado.filas(), texto);
            assertEquals(2_000_000, resultado.cobrado());
            assertTrue(resultado.filtrado());
        }
        assertEquals(List.of(movimientos.get(3)), indice.aplicar("10", TODOS).filas());
        assertEquals(List.of(movimientos.get(2)), indice.aplicar("#11", TODOS).filas());
    }

    @Test void unNumeroInexistenteNoBuscaTextoNiDesborda() {
        for (String texto : List.of("2027", "#0", "0", "2", "#01", "9".repeat(80))) {
            var resultado = indice.aplicar(texto, TODOS);
            assertTrue(resultado.filas().isEmpty(), texto);
            assertEquals(0, resultado.cobrado());
        }
    }

    @Test void admiteNombresDetallesYPalabrasConNumerosSinExigirTildes() {
        assertEquals(List.of(movimientos.get(1)), indice.aplicar(" ruta 1 ", TODOS).filas());
        assertEquals(List.of(movimientos.get(0)), indice.aplicar("Calendarios 2027", TODOS).filas());
        assertEquals(List.of(movimientos.get(0)), indice.aplicar("CAFE", TODOS).filas());
        assertEquals(List.of(movimientos.get(3)), indice.aplicar("GRAFICA", TODOS).filas());
        assertEquals(2_500_000, indice.aplicar("vinilo", COBROS).cobrado());
    }

    @Test void combinaFiltrosSinModificarElCierre() {
        assertTrue(indice.aplicar("1", VENTAS).filas().isEmpty());
        assertEquals(2_000_000, indice.aplicar("#1", ANTERIORES).cobrado());
        assertTrue(indice.aplicar("21", COBROS).filas().isEmpty());
        assertEquals(4, indice.aplicar("", COBROS).filas().size());
        assertEquals(5_000_000, indice.aplicar("", VENTAS).cobrado());
        assertTrue(indice.aplicar("", VENTAS).filtrado());
        var todos = indice.aplicar("  ", TODOS);
        assertFalse(todos.filtrado());
        assertEquals(movimientos, todos.filas());
        assertEquals(7_000_000, todos.cobrado());
        assertThrows(UnsupportedOperationException.class, todos.filas()::clear);
    }

    @Test void conservaTodosLosPagosDeLaMismaVentaYLosCentavos() {
        var venta = new VentaAlCierre(1, 2, "Sur", "Lona", dia.minusDays(1), 500, 198, List.of(
                new Abono(1, dia.minusDays(1), 101, false), new Abono(2, dia, 201, false)));
        var filas = List.of(new Movimiento(dia, venta, Tipo.PAGO, 201),
                new Movimiento(venta.fecha(), venta, Tipo.VENTA, 101));
        var filtro = new FiltroMovimientos(filas);
        assertEquals(filas, filtro.aplicar("1", TODOS).filas());
        assertEquals(302, filtro.aplicar("#1", COBROS).cobrado());
        assertEquals(101, filtro.aplicar("Sur", VENTAS).cobrado());
    }
}
