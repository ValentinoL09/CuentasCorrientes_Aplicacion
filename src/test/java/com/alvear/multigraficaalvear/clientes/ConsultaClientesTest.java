package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.clientes.ConsultaClientes.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsultaClientesTest {
    private static Cliente cliente(int id, String nombre) {
        return new Cliente(id, nombre, null, null, null, null, null);
    }
    private static Venta venta(int id, int cliente, double recibido) {
        return new Venta(id, cliente, "", 100, recibido, LocalDate.of(2026, 12, 28), "");
    }
    private final List<Entrada> lista = agrupar(
            List.of(cliente(1, "Taller  Sur"), cliente(10, "TÁLLER Sur"), cliente(12, "Alvear")),
            List.of(venta(1, 1, 30), venta(2, 10, 100)));

    @Test void unificaEspaciosEnBusquedaSinModificarLosDatosNiMezclarSaldos() {
        var resultado = filtrar(lista, " TALLER sur ", Estado.TODOS, Orden.NOMBRE);
        assertEquals(2, resultado.size());
        var uno = filtrar(lista, "# 001", Estado.TODOS, Orden.NOMBRE).get(0);
        assertEquals("Taller  Sur", uno.ficha().nombre());
        assertEquals("Taller  Sur · #1", uno.cuenta().nombre());
        assertEquals(7000, uno.cuenta().deuda());
        assertEquals(0, filtrar(lista, "#10", Estado.TODOS, Orden.NOMBRE).get(0).cuenta().deuda());
    }

    @Test void losCincoOrdenesConservanClientesSinVentas() {
        assertEquals(List.of(12, 10, 1), ids(Orden.ALTAS));
        assertEquals(List.of(10, 1, 12), ids(Orden.ACTIVIDAD));
        assertEquals(List.of(12, 1, 10), ids(Orden.NOMBRE));
        assertEquals(List.of(10, 1, 12), ids(Orden.INVERSO));
        assertEquals(List.of(1, 12, 10), ids(Orden.DEUDA));
    }

    @Test void dosClientesSinVentasSeOrdenanPorAltaMasReciente() {
        var sinVentas = agrupar(List.of(cliente(1, "Primero"), cliente(3, "Último")), List.of());
        var resultado = filtrar(sinVentas, "", Estado.SIN_VENTAS, Orden.ACTIVIDAD);
        assertEquals(List.of(3, 1), resultado.stream().map(Entrada::id).toList());
    }

    private List<Integer> ids(Orden orden) {
        return filtrar(lista, "", Estado.TODOS, orden).stream().map(Entrada::id).toList();
    }

    @Test void despuesDeSaldarConservaLaFichaYLaBusquedaQueTodaviaCoincide() {
        var r = seleccionar(lista, "Taller", Estado.DEUDA, Orden.NOMBRE, 10, true);
        assertEquals(Estado.TODOS, r.estado());
        assertEquals("Taller", r.busqueda());
        assertEquals(10, r.elegida().id());
        assertEquals(1, r.conDeuda());
    }

    @Test void unaEdicionSoloLimpiaLosFiltrosQueOcultanAlCliente() {
        var r = seleccionar(lista, "anterior", Estado.DEUDA, Orden.NOMBRE, 1, true);
        assertEquals("", r.busqueda());
        assertEquals(Estado.DEUDA, r.estado());
        assertEquals(1, r.elegida().id());
        var alta = seleccionar(lista, "otro", Estado.TODOS, Orden.ALTAS, 12, true);
        assertEquals(12, alta.elegida().id());
        assertEquals(3, alta.visibles().size());
    }

    @Test void alFiltrarManualmenteRespetaLaListaVaciaYLaSeleccionAlternativa() {
        var vacia = seleccionar(lista, "nada", Estado.DEUDA, Orden.INVERSO, 1, false);
        assertNull(vacia.elegida());
        assertEquals("nada", vacia.busqueda());
        assertEquals(0, vacia.conDeuda());
        var r = seleccionar(lista, "", Estado.AL_DIA, Orden.NOMBRE, null, true);
        assertEquals(10, r.elegida().id());
        var borrado = seleccionar(lista, "Alvear", Estado.TODOS, Orden.ALTAS, 99, true);
        assertEquals("Alvear", borrado.busqueda());
        assertEquals(12, borrado.elegida().id());
    }
}
