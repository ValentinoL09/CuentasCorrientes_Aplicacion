package com.alvear.multigraficaalvear.config;

import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TransaccionTest {
    private DatabaseConnection base;
    private final LocalDate hoy = LocalDate.now();
    private final Venta venta = new Venta(1, "Prueba", 100, 20, hoy, "Muestra");
    private final List<DetalleVenta> filas = List.of(new DetalleVenta(0, 1, 1, 100));

    @BeforeEach void preparar(@TempDir Path carpeta) throws SQLException {
        base = DatabaseConnection.abrir(carpeta.resolve("datos.db"), true);
        try (var st = base.obtener().createStatement()) {
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Sur')");
            st.executeUpdate("INSERT INTO servicios(nombre) VALUES('Diseño')");
        }
    }

    @AfterEach void cerrar() throws SQLException { base.close(); }

    // La pérdida de respuesta se simula después del COMMIT real, el fallo de rollback antes.
    private Connection conFalla(String punto) throws SQLException {
        var real = base.obtener();
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class},
                (obj, metodo, args) -> {
                    boolean falla = metodo.getName().equals(punto);
                    if (falla && punto.equals("rollback")) throw new SQLException("Sin rollback");
                    if (falla && punto.equals("setAutoCommit") && Boolean.TRUE.equals(args[0]))
                        throw new SQLException("No se pudo restablecer el modo");
                    try {
                        var resultado = metodo.invoke(real, args);
                        if (falla && punto.equals("commit")) throw new SQLException("Respuesta perdida");
                        return resultado;
                    } catch (InvocationTargetException ex) {
                        throw ex.getCause();
                    }
                });
    }

    @Test void ventaConAnticipoUsaUnaSolaConexionYNoSeRepiteSiSePierdeLaRespuesta() throws Exception {
        var intentos = new AtomicInteger();
        var ventas = new VentaDAO(() -> {
            intentos.incrementAndGet();
            return conFalla("commit");
        });
        assertThrows(Transaccion.ResultadoIncierto.class, () -> ventas.registrar(venta, filas));
        assertEquals(1, intentos.get());
        assertEquals(1, new VentaDAO(base).obtenerTodas().size());
        assertEquals(1, new PagoDAO(base).obtenerPorVenta(1).size());
        try (var st = base.obtener().createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM detalle_ventas")) {
            assertEquals(1, rs.getInt(1));
        }
    }

    @Test void abonoSinRespuestaQuedaUnaSolaVez() throws Exception {
        var ventas = new VentaDAO(base);
        ventas.registrar(venta, filas);
        var original = ventas.obtenerTodas().get(0);
        var pagos = new PagoDAO(() -> conFalla("commit"));
        assertThrows(Transaccion.ResultadoIncierto.class, () -> pagos.registrar(original, new Pago(1, 30, hoy)));
        assertEquals(50, ventas.obtenerTodas().get(0).getMontoRecibido());
        assertEquals(2, new PagoDAO(base).obtenerPorVenta(1).size());
    }

    @Test void rollbackFallidoDescartaConexionSinConfirmarTrabajoParcial() throws Exception {
        var c = conFalla("rollback");
        var causa = new SQLException("Error original");
        var fallo = assertThrows(Transaccion.ResultadoIncierto.class, () -> Transaccion.ejecutar(c, () -> {
            try (var st = c.createStatement()) { st.executeUpdate("DELETE FROM clientes"); }
            throw causa;
        }));
        assertSame(causa, fallo.getCause());
        assertEquals("Sin rollback", causa.getSuppressed()[0].getMessage());
        assertTrue(c.isClosed());
        try (var st = base.obtener().createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM clientes")) {
            assertEquals(1, rs.getInt(1));
        }
    }

    @Test void trasCommitConfirmadoUnFalloDeLimpiezaNoInvitaARepetirLaVenta() throws Exception {
        var c = conFalla("setAutoCommit");
        new VentaDAO(() -> c).registrar(venta, filas);
        assertTrue(c.isClosed());
        assertEquals(1, new VentaDAO(base).obtenerTodas().size());
    }

    @Test void rollbackConservaCausaYPermiteUnaNuevaOperacion() throws Exception {
        var c = base.obtener();
        var causa = new IllegalArgumentException("Inválido");
        assertSame(causa, assertThrows(IllegalArgumentException.class,
                () -> Transaccion.ejecutar(c, () -> { throw causa; })));
        assertSame(c, base.obtener());
        new VentaDAO(base).registrar(venta, filas);
        assertEquals(1, new VentaDAO(base).obtenerTodas().size());
    }

    @Test void unaTransaccionAnidadaNoInterfiereConLaExterior() throws Exception {
        var c = base.obtener();
        Transaccion.ejecutar(c, () -> {
            assertThrows(SQLException.class, () -> Transaccion.ejecutar(c, () -> fail("No debe ejecutarse")));
            assertFalse(c.getAutoCommit());
        });
        assertTrue(c.getAutoCommit());
    }

    @Test void falloDeLimpiezaTrasRollbackNoOcultaElErrorDelUsuario() throws Exception {
        var c = conFalla("setAutoCommit");
        var causa = new IllegalArgumentException("Datos inválidos");
        assertSame(causa, assertThrows(IllegalArgumentException.class,
                () -> Transaccion.ejecutar(c, () -> { throw causa; })));
        assertEquals(1, causa.getSuppressed().length);
        assertTrue(c.isClosed());
        assertTrue(base.obtener().getAutoCommit());
    }
}
