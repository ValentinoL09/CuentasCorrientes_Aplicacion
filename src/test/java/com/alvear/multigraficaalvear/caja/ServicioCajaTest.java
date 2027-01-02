package com.alvear.multigraficaalvear.caja;

import com.alvear.multigraficaalvear.caja.Cierre.Abono;
import com.alvear.multigraficaalvear.caja.Cierre.Movimiento;
import com.alvear.multigraficaalvear.caja.Cierre.Tipo;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ServicioCajaTest {
    private final LocalDate dia = LocalDate.of(2025, 3, 10);
    private final PeriodoCaja periodo = new PeriodoCaja(dia, dia);

    private VentaConPagos venta(int id, int dias, long total, long recibido, Abono... pagos) {
        return new VentaConPagos(id, 1, "Taller", "Cartel", dia.plusDays(dias), total, recibido, List.of(pagos));
    }

    private Cierre calcular(PeriodoCaja rango, VentaConPagos... ventas) throws SQLException {
        var servicio = new ServicioCaja((fechas, agregar) -> {
            assertEquals(rango, fechas);
            for (var v : ventas) agregar.accept(v);
        });
        return servicio.consultar(rango);
    }

    @Test void noConsultaFechasInvalidasNiFuturas() {
        var servicio = new ServicioCaja((fechas, destino) -> fail("No debe consultar"));
        assertThrows(IllegalArgumentException.class, () -> servicio.consultar(new PeriodoCaja(dia, dia.minusDays(1))));
        assertThrows(IllegalArgumentException.class, () -> servicio.consultar(new PeriodoCaja(dia, LocalDate.now().plusDays(1))));
        assertThrows(IllegalArgumentException.class, () -> servicio.consultar(new PeriodoCaja(null, dia)));
    }

    @Test void unaLecturaPorCierreYUnResultadoNuevoAlActualizar() throws SQLException {
        var lecturas = new AtomicInteger();
        var servicio = new ServicioCaja((fechas, destino) -> {
            if (lecturas.incrementAndGet() == 1) destino.accept(venta(1, 0, 1200, 0));
        });
        var primero = servicio.consultar(periodo);
        assertEquals(1200, primero.pendiente());
        assertEquals(new Cierre(0, 0, 0, 0, List.of()), servicio.consultar(periodo));
        assertEquals(2, lecturas.get());
        assertThrows(UnsupportedOperationException.class, primero.movimientos()::clear);
    }

    @Test void entregaHistoricaYPagosPosterioresSoloSeCuentanCuandoCorresponde() throws SQLException {
        var v = venta(1, 0, 10000, 9501, new Abono(1, dia, 1200, false),
                new Abono(2, dia, 300, false), new Abono(3, dia.plusDays(1), 6001, false));
        var cierre = calcular(periodo, v);
        assertEquals(3500, cierre.cobrado());
        assertEquals(6500, cierre.pendiente());
        assertEquals(1, cierre.movimientos().size());
        var fila = cierre.movimientos().get(0);
        assertEquals(3500, fila.cobrado());
        assertEquals(3, fila.venta().abonos().size());
        assertEquals(new Abono(0, dia, 2000, true), fila.venta().abonos().get(0));
        var siguiente = dia.plusDays(1);
        var ambos = calcular(new PeriodoCaja(dia, siguiente), v);
        assertEquals(499, ambos.pendiente());
        assertEquals(9501, ambos.propio());
        assertEquals(0, ambos.anteriores());
        assertEquals(Tipo.PAGO, ambos.movimientos().get(0).tipo());
        assertEquals(0, ambos.movimientos().get(0).vendido());
        var soloPago = calcular(new PeriodoCaja(siguiente, siguiente), v);
        assertEquals(6001, soloPago.anteriores());
        assertEquals(0, soloPago.pendiente());
        assertEquals(0, soloPago.cantidad());
    }

    @Test void cobrosDeUnaVentaAnteriorNoReducenElPendienteDeLasNuevas() throws SQLException {
        var anterior = venta(4, -1, 900, 800, new Abono(7, dia, 300, false), new Abono(8, dia, 250, false));
        var cierre = calcular(periodo, anterior, venta(2, 0, 400, 0), venta(9, 0, 999, 120));
        assertEquals(2, cierre.cantidad());
        assertEquals(1279, cierre.pendiente());
        assertEquals(550, cierre.anteriores());
        assertEquals(670, cierre.cobrado());
        assertEquals(List.of(9, 4, 4, 2), cierre.movimientos().stream().map(m -> m.venta().id()).toList());
        assertEquals(List.of(120L, 300L, 250L, 0L), cierre.movimientos().stream().map(Movimiento::cobrado).toList());
    }

    @Test void seRechazanLosMovimientosInconsistentesSinDevolverCierresParciales() {
        for (var v : List.of(venta(4, 0, 50, -1), venta(4, 0, 50, 51), venta(4, 1, 50, 0),
                venta(4, 0, 50, 20, new Abono(1, dia.minusDays(1), 1, false)),
                venta(4, 0, 50, 20, new Abono(1, dia, -1, false)),
                venta(4, 0, 50, 20, new Abono(1, dia.plusDays(1), 21, false)))) {
            var e = assertThrows(SQLException.class, () -> calcular(periodo, venta(1, 0, 100, 10), v));
            assertTrue(e.getMessage().contains("#4"));
        }
    }

    @Test void alDesbordarElTotalSeAvisaEnLugarDeMostrarUnImporteNegativo() {
        assertThrows(SQLException.class, () -> calcular(periodo, venta(1, 0, Long.MAX_VALUE, 0), venta(2, 0, 1, 0)));
        var previo = venta(3, -1, 1, 1, new Abono(1, dia, 1, false));
        assertThrows(SQLException.class, () -> calcular(periodo, venta(1, 0, Long.MAX_VALUE, Long.MAX_VALUE), previo));
    }

    @Test void laEntradaConservaLaHistoriaAunqueElLectorReutiliceSuLista() throws SQLException {
        var pagos = new ArrayList<>(List.of(new Abono(5, dia, 100, false)));
        var v = new VentaConPagos(2, 4, "Norte", "Vinilo", dia, 100, 100, pagos);
        pagos.clear();
        var abonos = calcular(periodo, v).movimientos().get(0).venta().abonos();
        assertEquals(5, abonos.get(0).id());
        assertThrows(UnsupportedOperationException.class, abonos::clear);
    }
}
