package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.models.CuentaCliente.Orden;
import static org.junit.jupiter.api.Assertions.*;

class ConsultaCuentasTest {
    private final LocalDate fecha = LocalDate.of(2025, 2, 3);
    private final ConsultaCuentas consulta = new ConsultaCuentas(CuentaCliente.agrupar(
            List.of(new Cliente(7, "Gráfica 1", null, null, null, null, null),
                    new Cliente(8, "Taller", null, null, null, null, null)),
            List.of(new Venta(10, 7, "Cartel", 20, 10, fecha, ""),
                    new Venta(1, 8, "Lona", 50, 50, fecha, ""))));

    @Test void noConfundeNumerosNiModificaElTotalAlFiltrar() {
        assertEquals(1000, consulta.total());
        assertTrue(consulta.filtrar("#1", true, Orden.DEUDA, null, null, true).visibles().isEmpty());
        var filtro = consulta.filtrar("# 1", false, Orden.DEUDA, 7, 10, true);
        assertEquals(1, filtro.visibles().size());
        assertEquals(8, filtro.elegida().id());
        assertEquals(1, filtro.ventaId());
        // El 1 también aparece en el nombre del primer cliente, que tiene la venta #10.
        var porNumero = consulta.filtrar("1", false, Orden.NOMBRE, 7, 10, true);
        assertEquals(2, porNumero.visibles().size());
        assertEquals(8, porNumero.elegida().id());
        assertEquals(1, porNumero.ventaId());
        assertEquals(1000, consulta.total());
    }

    @Test void ubicaUnBorradorAunqueLaCuentaNoEsteEnElFiltroVisible() {
        assertTrue(consulta.filtrar("otro", true, Orden.NOMBRE, null, null, false).visibles().isEmpty());
        assertEquals(7, consulta.porVenta(10).orElseThrow().id());
        assertTrue(consulta.porVenta(100).isEmpty());
        assertEquals(8, consulta.porCliente(8).orElseThrow().id());
        assertTrue(consulta.porCliente(9).isEmpty());
    }

    @Test void conservaLaSeleccionVisibleYBuscaSinTildes() {
        var todos = consulta.filtrar("", false, Orden.NOMBRE, 8, 1, false);
        assertEquals(2, todos.visibles().size());
        assertEquals(8, todos.elegida().id());
        assertEquals(1, todos.ventaId());
        var filtro = consulta.filtrar("GRAFICA", true, Orden.NOMBRE, 8, 1, true);
        assertEquals(7, filtro.elegida().id());
        assertNull(consulta.filtrar("xyz", false, Orden.NOMBRE, null, null, true).elegida());
    }
}
