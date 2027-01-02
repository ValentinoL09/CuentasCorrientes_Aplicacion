package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Uso;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.servicios.ConsultaServicios.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsultaServiciosTest {
    private final List<Entrada> lista = List.of(
            entrada(12, "Impresión", "Vinilos", 12500.0, 1),
            entrada(27, "Impresión", "Lonas", 12500.0, 2),
            entrada(42, "Tarjetas", "  lónas ", 8000.0, 0),
            entrada(31, "Diseño", null, null, 0));

    private static Entrada entrada(int id, String nombre, String grupo, Double precio, int dia) {
        var ficha = new FichaServicio(id, nombre, grupo, precio, null, null);
        List<Uso> ventas = dia == 0 ? List.of() :
                List.of(new Uso(id, LocalDate.of(2026, 12, dia), "Taller Sur", 100, 100));
        return new Entrada(ficha, ventas.size(), ventas);
    }

    private List<Integer> ids(Orden orden) {
        return filtrar(lista, "", null, orden).stream().map(Entrada::id).toList();
    }

    @Test void distingueLosHomonimosPorIdEnAmbosSentidos() {
        assertEquals(List.of(31, 12, 27, 42), ids(Orden.NOMBRE));
        assertEquals(List.of(42, 27, 12, 31), ids(Orden.INVERSO));
        assertEquals(List.of(42, 31, 27, 12), ids(Orden.ALTAS));
        assertEquals("Últimos agregados", Orden.ALTAS.toString());
    }

    @Test void desempataPorUltimaVentaYAdmiteServiciosSinUso() {
        assertEquals(List.of(27, 12, 31, 42), ids(Orden.USO));
    }

    @Test void dejaCotizacionesAlFinalAlOrdenarPorPrecio() {
        assertEquals(List.of(12, 27, 42, 31), ids(Orden.MAYOR));
        assertEquals(List.of(42, 12, 27, 31), ids(Orden.MENOR));
    }

    @Test void buscaElNumeroConOSinNumeralYCerosIniciales() {
        for (String consulta : List.of("12", "012", " 0012 ", "#12", "#012", "# 012")) {
            assertEquals(List.of(lista.get(0)), filtrar(lista, consulta, null, Orden.USO), consulta);
        }
    }

    @Test void unNumeroSoloBuscaLaFichaExactaAunqueAparezcaEnOtrosNombres() {
        var otra = entrada(120, "Vinilo 12", "Lonas 12", 2000.0, 0);
        var filas = List.of(otra, lista.get(0));
        assertEquals(List.of(lista.get(0)), filtrar(filas, "12", null, Orden.NOMBRE));
        assertTrue(filtrar(filas, "1", null, Orden.NOMBRE).isEmpty());
        assertTrue(filtrar(filas, "99999999999999999999", null, Orden.NOMBRE).isEmpty());
        assertEquals(List.of(otra), filtrar(filas, "vinilo 12", null, Orden.NOMBRE));
        assertEquals(List.of(otra), filtrar(filas, "lonas 12", null, Orden.NOMBRE));
    }

    @Test void buscarPorNumeroRespetaLaCategoriaActiva() {
        assertTrue(filtrar(lista, "012", "Lonas", Orden.ALTAS).isEmpty());
        assertEquals(List.of(lista.get(0)), filtrar(lista, "12", "Vinilos", Orden.ALTAS));
        assertEquals(List.of(lista.get(3)), filtrar(lista, "31", null, Orden.NOMBRE));
    }

    @Test void agrupaCategoriasYCombinaElFiltroConLaBusqueda() {
        assertEquals(List.of("Lonas", "Sin categoría", "Vinilos"), categorias(lista));
        assertEquals(27, filtrar(lista, "IMPRESION", "lonas", Orden.USO).get(0).id());
        assertTrue(filtrar(lista, "#012", "Lonas", Orden.USO).isEmpty());
    }
}
