package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.models.CobroVenta.Estado.*;
import static org.junit.jupiter.api.Assertions.*;

class ReglasVentaTest {
    @Test void subtotalCoincideConElTotalMonetarioDelRenglon() {
        assertEquals(0.30, new DetalleVenta(0, 1, 3, 0.10).getSubtotal());
    }

    @Test void historialRedondeaAlFinalSiElPrecioAntiguoTieneMasDecimales() {
        var historico = new DetalleVenta(1, 1, 3, 1.234);
        assertEquals(370, Importes.centavos(historico.getSubtotal()));
    }

    @Test void cobroDelFormularioDistingueVacioParcialCompletoYErrores() {
        assertEquals(VACIA, CobroVenta.desdeTexto(0, "").estado());
        assertEquals(SIN_PAGOS, CobroVenta.desdeTexto(300, "  ").estado());
        var parcial = CobroVenta.desdeTexto(123457, " 1.234,56 ");
        assertEquals(PARCIAL, parcial.estado());
        assertEquals(1, parcial.saldo());
        assertEquals(SALDADA, CobroVenta.desdeTexto(300, "3,00").estado());
        for (String valor : List.of("-1", "3,01", "2.50", "1,001", "texto")) {
            assertEquals(INVALIDA, CobroVenta.desdeTexto(300, valor).estado(), valor);
        }
    }

    @Test void fechaDeVentaIncluyeHoy() {
        var hoy = LocalDate.of(2026, 1, 1);
        assertTrue(ReglasVenta.fechaValida(hoy.minusDays(1), hoy));
        assertTrue(ReglasVenta.fechaValida(hoy, hoy));
        assertFalse(ReglasVenta.fechaValida(hoy.plusDays(1), hoy));
        assertFalse(ReglasVenta.fechaValida(null, hoy));
    }

    @Test void limitaLaSumaAunqueCadaSubtotalSeaValido() {
        var d = new DetalleVenta(0, 1, 1, 5_000_000_000_000d);
        assertThrows(IllegalArgumentException.class, () -> ReglasVenta.total(List.of(d, d)));
    }

    @Test void desbordamientoAlSumarDosProductosQueCabenEnLong() {
        var d = new DetalleVenta(0, 1, 10_000, 5_000_000_000_000d);
        var error = assertThrows(IllegalArgumentException.class, () -> ReglasVenta.total(List.of(d, d)));
        assertInstanceOf(ArithmeticException.class, error.getCause());
    }

    @Test void validaElTotalDeclaradoSinAbrirUnaBase() {
        var dia = LocalDate.of(2025, 3, 1);
        var articulos = List.of(new DetalleVenta(0, 1, 3, 0.10));
        var venta = new Venta(1, "Venta", 0.30, 0.20, dia, "");
        ReglasVenta.validarRegistro(venta, articulos, dia);
        venta.setMontoTotal(0.31);
        assertThrows(IllegalArgumentException.class, () -> ReglasVenta.validarRegistro(venta, articulos, dia));
    }
}
