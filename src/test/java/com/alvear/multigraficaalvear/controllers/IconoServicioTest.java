package com.alvear.multigraficaalvear.controllers;

import org.junit.jupiter.api.Test;
import java.util.HashSet;

import static com.alvear.multigraficaalvear.controllers.IconoServicio.*;
import static org.junit.jupiter.api.Assertions.*;

class IconoServicioTest {
    @Test void cadaIconoTieneClaveEstableYSeReconocePorSuNombre() {
        var claves = new HashSet<String>();
        assertEquals(24, values().length);
        for (var icono : values()) {
            assertTrue(claves.add(icono.clave));
            assertSame(icono, resolver(icono.clave, "Lona", "Impresión"));
            assertSame(icono, resolver(null, icono.nombre, null), icono.nombre);
        }
    }

    @Test void sugerirElTrabajoMasEspecificoAntesQueLaCategoria() {
        assertSame(VEHICULO, resolver(null, "PLOTEO DE VEHICULO", "Vinilos"));
        assertSame(ETIQUETAS, resolver(null, "Etiquetas para cajas", "Impresión"));
        assertSame(LUMINOSO, resolver(null, "Cartel luminoso", "Cartelería"));
        assertSame(CORPOREAS, resolver(null, "Letras corpóreas", "Diseño"));
        assertSame(VINILO, resolver(null, "Vinilos de corte", "Corte"));
        assertSame(COLOCACION, resolver(null, "Colocación en altura", null));
    }

    @Test void categoriaGeneralYOpcionFijaSonDistintas() {
        assertSame(IMPRESION, resolver(null, "Trabajo a medida", "Impresión"));
        assertSame(GENERAL, resolver(null, null, null));
        assertSame(GENERAL, resolver(null, "Trabajo a medida", "Otros"));
        assertSame(GENERAL, resolver("general", "Lona", "Cartelería"));
        assertSame(LONA, resolver("clave-desconocida", "Lona", null));
    }
}
