package com.alvear.multigraficaalvear.pagos;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

class ServicioPagosTest {
    private final LocalDate dia = LocalDate.of(2025, 1, 15);
    private final Venta venta = new Venta(7, 2, "Ploteo", 100000, 60000, dia, "");
    private final Pago entrega = new Pago(10, 7, 60000, dia);
    private final GestorBorradores borradores = new GestorBorradores();
    private final RegistroPrueba registro = new RegistroPrueba();
    private final ServicioPagos servicio = new ServicioPagos(registro, borradores);

    private class RegistroPrueba implements ServicioPagos.Registro {
        int llamadas;
        boolean falla;

        private void escribir() throws SQLException {
            llamadas++;
            assertNotNull(borradores.obtener(7), "El borrador se descartó antes de guardar");
            if (falla) throw new SQLException("Fallo de escritura");
        }

        @Override public void registrar(Venta v, Pago p) throws SQLException {
            assertEquals(7, p.getVentaId());
            assertEquals(15000, p.getMontoPagado());
            escribir();
        }

        @Override public CobroVenta corregirMonto(Venta v, Pago p, double monto) throws SQLException {
            var resultado = ReglasPago.correccion(v, p, monto);
            escribir();
            return resultado;
        }
    }

    @Test void alSaldarSoloEliminaElBorradorDeEsaVenta() throws SQLException {
        borradores.guardar(7, "40.000", dia);
        borradores.guardar(8, "10", dia.plusDays(2));
        assertTrue(servicio.confirmar(venta, entrega, OptionalDouble.of(100000)));
        assertEquals(1, registro.llamadas);
        assertNull(borradores.obtener(7));
        assertEquals(1, borradores.cantidad());
        assertEquals(new GestorBorradores.Borrador("10", dia.plusDays(2)), borradores.obtener(8));
    }

    @Test void corregirUnaCuotaHastaElUltimoCentavoTieneEnCuentaLasDemas() throws SQLException {
        var v = new Venta(7, 2, "Lona", 100.01, 80, dia, "");
        var cuota = new Pago(20, 7, 30, dia);
        borradores.guardar(7, "20,01", dia);
        servicio.confirmar(v, cuota, OptionalDouble.of(50));
        assertEquals("20,01", borradores.obtener(7).texto());
        v.setMontoRecibido(100);
        cuota.setMontoPagado(50);
        servicio.confirmar(v, cuota, OptionalDouble.of(50.01));
        assertEquals(0, borradores.cantidad());
    }

    @Test void unaCorreccionParcialConservaInclusoUnBorradorQueAhoraSuperaElSaldo() throws SQLException {
        borradores.guardar(7, "40.000", dia.plusDays(1));
        servicio.confirmar(venta, entrega, OptionalDouble.of(90000));
        assertEquals(new GestorBorradores.Borrador("40.000", dia.plusDays(1)), borradores.obtener(7));
    }

    @Test void cancelarNoEscribeNiDescarta() throws SQLException {
        borradores.guardar(7, "40.000", dia);
        assertFalse(servicio.confirmar(venta, entrega, OptionalDouble.empty()));
        assertFalse(servicio.confirmar(venta, new Pago(7, 40000, dia), OptionalDouble.empty()));
        assertEquals(0, registro.llamadas);
        assertEquals("40.000", borradores.obtener(7).texto());
    }

    @Test void unFalloAlGuardarOUnImporteInvalidoNoBorranElBorrador() {
        borradores.guardar(7, "15.000", dia);
        registro.falla = true;
        assertThrows(SQLException.class, () -> servicio.confirmar(venta, entrega, OptionalDouble.of(100000)));
        assertThrows(SQLException.class, () -> servicio.confirmar(venta, new Pago(7, 15000, dia), OptionalDouble.of(15000)));
        assertThrows(IllegalArgumentException.class, () -> servicio.confirmar(venta, entrega, OptionalDouble.of(100001)));
        assertEquals(new GestorBorradores.Borrador("15.000", dia), borradores.obtener(7));
    }

    @Test void noGuardaUnImporteDistintoAlRevisado() {
        borradores.guardar(7, "15.000", dia);
        var pago = new Pago(7, 15000, dia);
        assertThrows(IllegalArgumentException.class, () -> servicio.confirmar(venta, pago, OptionalDouble.of(15000.01)));
        assertEquals(0, registro.llamadas);
        assertEquals(1, borradores.cantidad());
    }

    @Test void registrarUnNuevoPagoConsumeSuBorradorInclusoSiQuedaDeuda() throws SQLException {
        borradores.guardar(7, "15.000", dia);
        borradores.guardar(8, "15.000", dia);
        assertTrue(servicio.confirmar(venta, new Pago(7, 15000, dia), OptionalDouble.of(15000)));
        assertEquals(1, registro.llamadas);
        assertNull(borradores.obtener(7));
        assertNotNull(borradores.obtener(8));
    }
}
