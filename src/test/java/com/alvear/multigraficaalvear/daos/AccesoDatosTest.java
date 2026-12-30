package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.TipoVenta;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AccesoDatosTest {
    @TempDir Path carpeta;

    @Test void losMismosComponentesVenVentaAbonoYCorreccionTrasReconectar() throws Exception {
        try (var base = DatabaseConnection.abrir(carpeta.resolve("operaciones.db"), true)) {
            var clientes = new ClienteDAO(base);
            var ventas = new VentaDAO(base);
            var consulta = new ConsultasVentaSQLite(clientes, new ServicioDAO(base), ventas, new DetalleVentaDAO(base));
            var pagos = new PagoDAO(base);
            var caja = new CajaDAO(base);
            var hoy = LocalDate.now();
            try (var st = base.obtener().createStatement()) {
                st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Sur')");
                st.executeUpdate("INSERT INTO servicios(nombre) VALUES('Impresión')");
            }
            assertTrue(consulta.historial().isEmpty());
            base.obtener().close();
            assertEquals(1, consulta.clientes().size());
            assertEquals(1, consulta.servicios().size());
            ventas.registrar(new Venta(1, "Trabajo", 100, 20, hoy, "Cartel"),
                    List.of(new DetalleVenta(0, 1, 1, 100)));
            base.obtener().close();
            assertEquals(1, consulta.detalles(1).size());
            assertEquals(Map.of(1, 8000L), consulta.saldosPorCliente());
            var venta = consulta.historial().get(0);
            base.obtener().close();
            pagos.registrar(venta, new Pago(1, 40, hoy));
            var abono = pagos.obtenerPorVenta(1).get(1);
            var actualizada = clientes.ventas().get(0);
            base.obtener().close();
            pagos.corregirMonto(actualizada, abono, 30);
            base.obtener().close();
            assertEquals(5000, caja.consultar(hoy, hoy).cobrado());
            assertEquals(5000, ventas.resumenInicio().pendiente());
            assertEquals(2, pagos.obtenerPorVenta(1).size());
        }
    }

    @Test void tiposDeVentaPropagaElErrorSiLaFilaYaNoExiste() throws Exception {
        try (var base = DatabaseConnection.abrir(carpeta.resolve("tipos.db"), true)) {
            var tipos = new TipoVentaDAO(base);
            var tipo = new TipoVenta();
            tipo.setNombre("Mostrador");
            tipos.insertar(tipo);
            base.obtener().close();
            var guardado = tipos.obtenerTodos().get(0);
            guardado.setNombre("Taller");
            tipos.actualizar(guardado);
            assertEquals("Taller", tipos.obtenerTodos().get(0).getNombre());
            tipos.eliminar(guardado.getId());
            assertThrows(SQLException.class, () -> tipos.eliminar(guardado.getId()));
            assertThrows(SQLException.class, () -> tipos.actualizar(guardado));
        }
    }

    @Test void unaConsultaFallidaNoDevuelveUnListadoVacio() {
        var error = new SQLException("Sin acceso");
        FuenteConexion fuente = () -> { throw error; };
        var consulta = new ConsultasVentaSQLite(new ClienteDAO(fuente), new ServicioDAO(fuente),
                new VentaDAO(fuente), new DetalleVentaDAO(fuente));
        assertSame(error, assertThrows(SQLException.class, consulta::clientes));
        assertSame(error, assertThrows(SQLException.class, consulta::servicios));
        assertSame(error, assertThrows(SQLException.class, consulta::historial));
        assertSame(error, assertThrows(SQLException.class, () -> consulta.detalles(1)));
        assertSame(error, assertThrows(SQLException.class, consulta::saldosPorCliente));
    }
}
