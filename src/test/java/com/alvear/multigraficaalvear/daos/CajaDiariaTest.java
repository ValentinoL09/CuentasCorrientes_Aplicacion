package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.respaldos.GestorRespaldos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;

import static com.alvear.multigraficaalvear.daos.CajaDAO.*;
import static org.junit.jupiter.api.Assertions.*;

class CajaDiariaTest {
    private final LocalDate dia = LocalDate.of(2025, 3, 10);
    private Connection conexion;
    private CajaDAO caja;

    @BeforeEach void preparar() throws SQLException {
        conexion = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(conexion);
        caja = new CajaDAO(conexion);
        ejecutar("INSERT INTO clientes(nombre_empresa) VALUES ('Gráfica Sur')");
        ejecutar("""
            INSERT INTO ventas(id,cliente_id,fecha,monto_total,monto_recibido,detalle) VALUES
            (1,1,'2025-03-09',80000,60000,'Lona'),
            (2,1,'2025-03-10',100000,100000,'Vidriera')
            """);
        // La primera venta incluye un anticipo de 10.000 sin asiento individual.
        ejecutar("""
            INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado) VALUES
            (1,'2025-03-09',20000),(1,'2025-03-10',30000),
            (2,'2025-03-10',10000),(2,'2025-03-10',50000),(2,'2025-03-11',40000)
            """);
    }

    private void ejecutar(String sql) throws SQLException {
        try (var st = conexion.createStatement()) { st.executeUpdate(sql); }
    }

    @AfterEach void cerrar() throws SQLException { conexion.close(); }

    @Test void muestraSoloLosPagosConocidosAlCierreSinDuplicarLasVentas() throws SQLException {
        var cierre = caja.consultar(dia, dia);
        assertEquals(new Resumen(100000, 40000, 90000), cierre.resumen());
        assertEquals(1, cierre.cantidad());
        assertEquals(6000000, cierre.propio());
        assertEquals(3000000, cierre.anteriores());
        assertEquals(2, cierre.movimientos().size());
        var venta = cierre.movimientos().get(0);
        assertEquals(Tipo.VENTA, venta.tipo());
        assertEquals(2, venta.venta().abonos().size());
        assertEquals(4000000, venta.venta().saldo());
        assertEquals(6000000, venta.cobrado());
        var anterior = cierre.movimientos().get(1);
        assertEquals(Tipo.ANTERIOR, anterior.tipo());
        assertEquals(0, anterior.vendido());
        assertEquals(3000000, anterior.cobrado());
        assertEquals(2000000, anterior.venta().saldo());
    }

    @Test void anticipoHistoricoSeCuentaUnaSolaVezEnLaFechaDeVenta() throws SQLException {
        var cierre = caja.consultar(dia.minusDays(1), dia.minusDays(1));
        assertEquals(new Resumen(80000, 50000, 30000), cierre.resumen());
        var mov = cierre.movimientos().get(0);
        assertEquals(2, mov.venta().abonos().size());
        assertEquals(new Abono(0, dia.minusDays(1), 1000000, true), mov.venta().abonos().get(0));
        assertEquals(3000000, mov.cobrado());
    }

    @Test void alAmpliarElRangoSeReclasificanLosCobros() throws SQLException {
        var cierre = caja.consultar(dia.minusDays(1), dia.plusDays(1));
        assertEquals(new Resumen(180000, 20000, 160000), cierre.resumen());
        assertEquals(0, cierre.anteriores());
        assertEquals(4, cierre.movimientos().size());
        assertEquals(Tipo.PAGO, cierre.movimientos().get(0).tipo());
        assertEquals(cierre.vendido(), cierre.movimientos().stream().mapToLong(Movimiento::vendido).sum());
        assertEquals(cierre.cobrado(), cierre.movimientos().stream().mapToLong(Movimiento::cobrado).sum());
    }

    @Test void cobrosSinVentasYPeriodoVacio() throws SQLException {
        var soloCobros = caja.consultar(dia.plusDays(1), dia.plusDays(1));
        assertEquals(new Resumen(0, 0, 40000), soloCobros.resumen());
        assertEquals(Tipo.ANTERIOR, soloCobros.movimientos().get(0).tipo());
        var vacio = caja.consultar(dia.plusDays(2), dia.plusDays(2));
        assertTrue(vacio.movimientos().isEmpty());
        assertEquals(new Resumen(0, 0, 0), vacio.resumen());
    }

    @Test void pagosConCentavosNoSePierdenSiSeCorrigen() throws SQLException {
        ejecutar("UPDATE pagos_cuenta_corriente SET monto_pagado = 29999.98 WHERE id = 2");
        ejecutar("UPDATE ventas SET monto_recibido = 59999.98 WHERE id = 1");
        var cierre = caja.consultar(dia, dia);
        assertEquals(2999998, cierre.anteriores());
        assertEquals(8999998, cierre.cobrado());
        assertEquals(4000000, cierre.pendiente());
    }

    @Test void detectaInconsistenciasTambienEnVentasDeOtrosDias() throws SQLException {
        ejecutar("UPDATE ventas SET monto_recibido = 25000 WHERE id = 1");
        assertThrows(SQLException.class, () -> caja.consultar(dia, dia));
        assertThrows(IllegalArgumentException.class, () -> caja.consultar(null, dia));
        assertThrows(IllegalArgumentException.class, () -> caja.consultar(dia, LocalDate.now().plusDays(1)));
    }

    @Test void recuperaAnticipoHistoricoSinDuplicarCobros(@TempDir Path raiz) throws Exception {
        var gestor = new GestorRespaldos(raiz, "1.1.0", false);
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + raiz.resolve("multigrafica.db"));
             var st = db.createStatement()) {
            DatabaseInitializer.initializeDatabase(db);
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Prueba')");
            st.executeUpdate("""
                    INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido)
                    VALUES(1,'2025-03-10',100000,60000)
                    """);
            st.executeUpdate("""
                    INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado)
                    VALUES(1,'2025-03-11',20000)
                    """);
            var copia = gestor.manual(raiz.resolve("historica.db"));
            st.executeUpdate("UPDATE ventas SET monto_recibido=20000");
            var previa = gestor.recuperar(gestor.revisar(copia.local()));
            assertEquals(GestorRespaldos.Tipo.PREVIA, previa.tipo());
            assertTrue(Files.isRegularFile(previa.local()));

            var ventas = new VentaDAO(db);
            assertEquals(dia, ventas.obtenerTodas().get(0).getFecha());
            assertEquals(4_000_000L, ventas.saldosPorCliente().get(1));
            var restaurada = new CajaDAO(db);
            assertEquals(4_000_000L, restaurada.consultar(dia, dia).cobrado());
            assertEquals(2_000_000L, restaurada.consultar(dia.plusDays(1), dia.plusDays(1)).cobrado());
            var cierre = restaurada.consultar(dia, dia.plusDays(1));
            assertEquals(new Resumen(100000, 40000, 60000), cierre.resumen());
            var venta = cierre.movimientos().get(0).venta();
            assertEquals(4_000_000L, venta.saldo());
            assertEquals(2, venta.abonos().size());
            assertEquals(new Abono(0, dia, 4_000_000L, true), venta.abonos().get(0));
            assertEquals(1, gestor.revisar(copia.local()).actual().pagos());

            gestor.recuperar(gestor.revisar(previa.local()));
            assertEquals(8_000_000L, ventas.saldosPorCliente().get(1));
        }
    }
}
