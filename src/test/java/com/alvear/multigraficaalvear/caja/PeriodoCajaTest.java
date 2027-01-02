package com.alvear.multigraficaalvear.caja;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.alvear.multigraficaalvear.caja.PeriodoCaja.Opcion.*;
import static org.junit.jupiter.api.Assertions.*;

class PeriodoCajaTest {
    private final LocalDate hoy = LocalDate.of(2025, 1, 5); // domingo

    @Test void hoyYAyerSeRecalculanInclusoAlCambiarDeAnio() {
        LocalDate enero = hoy.withDayOfMonth(1);
        assertEquals(new PeriodoCaja(enero, enero), HOY.resolver(enero, null));
        var diciembre = enero.minusDays(1);
        assertEquals(new PeriodoCaja(diciembre, diciembre), AYER.resolver(enero, null));
    }

    @Test void semanaEmpiezaElLunesYTerminaHoy() {
        var lunes = LocalDate.of(2024, 12, 30);
        assertEquals(new PeriodoCaja(lunes, hoy), SEMANA.resolver(hoy, null));
        assertEquals(new PeriodoCaja(lunes, lunes), SEMANA.resolver(lunes, null));
    }

    @Test void mesIncluyeElUltimoDiaDeFebreroBisiesto() {
        var febrero = LocalDate.of(2024, 2, 29);
        assertEquals(new PeriodoCaja(febrero.withDayOfMonth(1), febrero), MES.resolver(febrero, null));
    }

    @Test void periodoPersonalizadoConservaLosExtremosAlVolverOtroDia() {
        var fijo = new PeriodoCaja(hoy.minusDays(3), hoy);
        assertEquals(fijo, OTRO.resolver(hoy.plusDays(1), fijo));
        assertTrue(PeriodoCaja.valido(hoy, hoy, hoy));
        assertFalse(PeriodoCaja.valido(null, hoy, hoy));
        assertFalse(PeriodoCaja.valido(hoy, null, hoy));
        assertFalse(PeriodoCaja.valido(hoy, hoy.minusDays(1), hoy));
        assertFalse(PeriodoCaja.valido(hoy, hoy.plusDays(1), hoy));
    }
}
