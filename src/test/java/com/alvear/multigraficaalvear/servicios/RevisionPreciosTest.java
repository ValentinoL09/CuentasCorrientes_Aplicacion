package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Edicion;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.alvear.multigraficaalvear.servicios.AjustePrecios.*;
import static org.junit.jupiter.api.Assertions.*;

class RevisionPreciosTest {
    private final Entrada vinilo = entrada(12, "Vinilos", 12500.0);
    private final Entrada lona = entrada(27, "Lonas", 12500.0);
    private final Entrada papel = entrada(42, "Papelería", 8000.0);
    private final Entrada cotizar = entrada(31, "Diseño", null);
    private final SeleccionServicios seleccion = new SeleccionServicios();

    private static Entrada entrada(int id, String grupo, Double precio) {
        return new Entrada(new FichaServicio(id, "Impresión", grupo, precio, "Original", "lona"), 0, List.of());
    }

    private Cambio aumento(Entrada... filas) {
        return anticipar(List.of(filas).stream().map(Entrada::ficha).toList(), porcentaje("10", false));
    }

    @Test void conUnSoloCambioNoHaceFaltaElegir() {
        var r = new RevisionPrecios(aumento(vinilo), List.of(vinilo, lona));
        assertFalse(r.multiple());
        assertEquals(0, r.ocultos());
        assertEquals(1, r.cantidad());
        assertEquals(1375000, r.confirmar().ediciones().get(0).despues().centavos());
    }

    @Test void elModeloDependeDeLosPreciosQueRealmenteCambian() {
        var minimo = entrada(9, "Papel", 0.01);
        var r = new RevisionPrecios(aumento(minimo, lona), List.of(minimo));
        assertFalse(r.multiple());
        assertEquals(1, r.ocultos());
        assertEquals(Set.of(27), r.confirmar().ids());
    }

    @Test void muestraAmbosHomonimosYConservaLaEleccionAlFiltrar() {
        var filtro = new ArrayList<>(List.of(vinilo));
        var r = new RevisionPrecios(aumento(vinilo, lona), filtro);
        filtro.clear();
        assertTrue(r.multiple());
        assertFalse(r.oculto(12));
        assertTrue(r.oculto(27));
        assertEquals(1, r.ocultos());
        assertEquals(Set.of(12, 27), r.confirmar().ids());
    }

    @Test void alQuedarUnoMantieneLasCasillasYPermiteReincorporar() {
        var propuesta = aumento(vinilo, lona);
        var r = new RevisionPrecios(propuesta, List.of(vinilo));
        r.incluir(27, false);
        assertTrue(r.multiple());
        assertEquals(0, r.ocultos());
        assertFalse(r.incluido(27));
        var primero = r.confirmar();
        r.incluir(27, true);
        assertEquals(Set.of(12), primero.ids());
        assertEquals(propuesta, r.confirmar());
    }

    @Test void soloVisiblesNoVuelveAMarcarUnServicioQuitadoAMano() {
        var r = new RevisionPrecios(aumento(vinilo, papel, lona), List.of(vinilo, papel));
        r.incluir(12, false);
        r.soloVisibles();
        assertEquals(Set.of(42), r.confirmar().ids());
        assertEquals(0, r.ocultos());
        r.incluirTodos();
        assertEquals(List.of(12, 42, 27), r.confirmar().ediciones().stream().map(Edicion::id).toList());
    }

    @Test void ningunaFilaVisibleNoDescartaLaSeleccionAlAbrir() {
        var r = new RevisionPrecios(aumento(vinilo, lona), List.of());
        assertEquals(2, r.ocultos());
        r.soloVisibles();
        assertEquals(0, r.cantidad());
        assertThrows(IllegalArgumentException.class, r::confirmar);
        r.incluirTodos();
        assertEquals(2, r.cantidad());
    }

    @Test void noIncorporaServiciosAjenosALaPropuesta() {
        var r = new RevisionPrecios(aumento(vinilo, lona), List.of(papel));
        assertThrows(IllegalArgumentException.class, () -> r.incluir(42, true));
        assertEquals(2, r.cantidad());
    }

    @Test void seleccionPorFiltroExcluyeCotizacionesYRespetaLosOtrosGrupos() {
        seleccion.alternar(cotizar);
        assertTrue(seleccion.vacia());
        seleccion.alternar(vinilo);
        var filas = List.of(lona, cotizar);
        seleccion.alternarVisibles(filas);
        assertEquals(2, seleccion.cantidad());
        assertEquals(1, seleccion.visibles(filas));
        assertTrue(seleccion.contiene(12));
        assertFalse(seleccion.contiene(31));
        seleccion.alternarVisibles(filas);
        assertEquals(Set.of(12), seleccion.anticipar(porcentaje("15", false)).ids());
        seleccion.alternar(vinilo);
        assertTrue(seleccion.vacia());
    }

    @Test void refrescaSoloLasFichasQueSiguenDisponiblesYConPrecio() {
        seleccion.alternarVisibles(List.of(vinilo, papel, lona));
        seleccion.sincronizar(List.of(entrada(12, "Vinilos", 15000.0), entrada(27, "Lonas", null), cotizar));
        assertEquals(1, seleccion.cantidad());
        var ajuste = seleccion.anticipar(porcentaje("20", true));
        assertEquals(1200000, ajuste.ediciones().get(0).despues().centavos());
        seleccion.vaciar();
        assertTrue(seleccion.vacia());
    }

    @Test void volverConservaLaCorreccionSinEscribirNiBorrarLosQueNoCambian() {
        seleccion.alternarVisibles(List.of(vinilo, lona, entrada(8, "Muestra", 0.01)));
        var r = new RevisionPrecios(seleccion.anticipar(porcentaje("10", false)), List.of(lona));
        r.soloVisibles();
        seleccion.actualizar(r);
        assertTrue(seleccion.contiene(8));
        assertFalse(seleccion.contiene(12));
        assertTrue(seleccion.contiene(27));
    }

    @Test void elHistorialRecibeSoloLoConfirmadoYRevierteEnUnSoloPaso() throws SQLException {
        var guardados = new ArrayList<List<Edicion>>();
        var catalogo = new CatalogoServicios(new RepositorioServicios() {
            public List<Entrada> catalogo() { return List.of(vinilo, lona); }
            public List<Edicion> aplicar(List<Edicion> cambios) {
                guardados.add(cambios);
                return cambios;
            }
        });
        var r = new RevisionPrecios(aumento(vinilo, lona, papel), catalogo.listar());
        r.soloVisibles();
        assertTrue(guardados.isEmpty());
        var cambio = catalogo.aplicar(r.confirmar());
        assertEquals(List.of(cambio), catalogo.historial());
        assertEquals(Set.of(12, 27), cambio.ids());
        assertThrows(UnsupportedOperationException.class, () -> cambio.ediciones().clear());
        catalogo.deshacer(cambio);
        assertEquals(2, guardados.size());
        assertEquals(guardados.get(0).stream().map(Edicion::inversa).toList(), guardados.get(1));
        assertTrue(catalogo.historial().isEmpty());
        assertFalse(catalogo.reversible(cambio));
    }

    @Test void unaEdicionSoloPuedeAfectarAUnServicio() {
        assertThrows(IllegalArgumentException.class, () -> new Edicion(null, null));
        assertThrows(IllegalArgumentException.class, () -> new Edicion(lona.ficha(), papel.ficha()));
    }
}
