package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.FichaCliente;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.alvear.multigraficaalvear.clientes.DetectorDuplicados.Motivo.*;
import static org.junit.jupiter.api.Assertions.*;

class DetectorDuplicadosTest {
    private final FichaCliente ana = new FichaCliente(12, "Taller Sur", "Ana", "2625 555 101",
            null, "30-71550001-3", "ana@tallersur.example");
    private final FichaCliente bruno = new FichaCliente(27, "Taller  Sur", "Bruno", null,
            "2625-555-202", null, "bruno@tallersur.example");
    private final DetectorDuplicados detector = new DetectorDuplicados(List.of(bruno, ana));

    private FichaCliente alta(String nombre, String tel, String otro, String cuit, String correo) {
        return new FichaCliente(0, nombre, null, tel, otro, cuit, correo);
    }

    @Test void listaTodosLosHomonimosSinDependerDeAcentosMayusculasNiEspacios() {
        var r = detector.buscar(alta("  TÁLLER   sur ", null, null, "", ""));
        assertEquals(List.of(ana, bruno), r.stream().map(DetectorDuplicados.Coincidencia::ficha).toList());
        assertEquals(Set.of(NOMBRE), r.get(0).motivos());
        assertFalse(r.get(0).bloquea());
        assertEquals(2, detector.buscar(alta("Taller\u00a0Sur", null, null, null, null)).size());
    }

    @Test void cruzaAmbosTelefonosSinExigirElMismoFormatoNiRepetirFichas() {
        var r = detector.buscar(alta("Estudio", "(2625) 555.202", "2625-555-101", null, null));
        assertEquals(2, r.size());
        assertTrue(r.stream().allMatch(c -> c.motivos().equals(Set.of(TELEFONO))));
        var uno = detector.buscar(alta("Otro", "2625555202", "2625 555 202", "", ""));
        assertEquals(1, uno.size());
        assertEquals(bruno, uno.get(0).ficha());
    }

    @Test void correoSinDistinguirMayusculasYCoincidenciasMasFuertesPrimero() {
        var r = detector.buscar(alta("Taller Sur", "2625555202", null, null, " BRUNO@TALLERSUR.EXAMPLE "));
        assertEquals(2, r.size());
        assertEquals(bruno, r.get(0).ficha());
        assertEquals(Set.of(NOMBRE, TELEFONO, CORREO), r.get(0).motivos());
        assertEquals(ana, r.get(1).ficha());
        assertEquals(ana, detector.buscar(alta("", null, null, "", ana.correo())).get(0).ficha());
    }

    @Test void elCuitCompletoTienePrioridadSobreCualquierAviso() {
        var r = detector.buscar(alta("Taller Sur", "2625555202", null, "30715500013", bruno.correo()));
        assertEquals(ana, r.get(0).ficha());
        assertTrue(r.get(0).bloquea());
        assertEquals(Set.of(CUIT, NOMBRE), r.get(0).motivos());
        assertFalse(r.get(1).bloquea());
    }

    @Test void sinFalsasAlarmasPorCamposVaciosFragmentosNiNumerosIncompletos() {
        assertTrue(detector.buscar(alta(" ", " -- ", null, null, "")).isEmpty());
        assertTrue(detector.buscar(alta("Taller", "555 101", "202", "30-71550001", "ana@")).isEmpty());
        var antiguo = alta("Viejo", " - ", "", "123", null).conId(7);
        assertTrue(new DetectorDuplicados(List.of(antiguo)).buscar(alta("", "", null, "123", "")).isEmpty());
    }

    @Test void alEditarExcluyeLaPropiaFichaInclusoSiCoincidenVariosCampos() {
        var r = detector.buscar(ana);
        assertEquals(1, r.size());
        assertEquals(bruno, r.get(0).ficha());
        assertEquals(Set.of(NOMBRE), r.get(0).motivos());
        assertTrue(new DetectorDuplicados(List.of(ana)).buscar(ana).isEmpty());
        assertTrue(detector.buscar(ana.conId(bruno.id())).get(0).bloquea());
    }

    @Test void noSePierdenContactosCuandoHayMasDeDosFichasNiSeArrastranAvisos() {
        var d = new DetectorDuplicados(List.of(ana, bruno, ana.conId(55), bruno.conId(30)));
        var r = d.buscar(alta("Taller Sur", "", "", "", ""));
        assertEquals(4, r.size());
        assertTrue(d.buscar(alta("Río", "", "", "", "")).isEmpty());
        assertEquals(4, r.size());
    }
}
