package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.clientes.ServicioClientes;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.models.FichaCliente;
import org.junit.jupiter.api.*;

import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;

class ProteccionClientesTest {
    private Connection db;
    private ClienteDAO dao;
    private ServicioClientes servicio;
    private FichaCliente original;

    @BeforeEach void crear() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        dao = new ClienteDAO(db);
        servicio = new ServicioClientes(dao);
        original = servicio.guardar(null, nueva(0, "Taller Sur", null)).despues();
    }

    @AfterEach void cerrar() throws SQLException { db.close(); }

    private void ejecutar(String sql) throws SQLException {
        try (var s = db.createStatement()) { s.execute(sql); }
    }

    private FichaCliente nueva(int id, String nombre, String cuit) {
        return new FichaCliente(id, nombre, null, null, null, cuit, null);
    }

    private FichaCliente leer() throws SQLException { return FichaCliente.de(dao.listar().get(0)); }

    @Test void editarYDeshacerNoTocanLosDosPagosNiLaVentaParcial() throws SQLException {
        ejecutar("INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido) VALUES(1,'2026-12-27',100000,80000)");
        ejecutar("INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado) VALUES" +
                "(1,'2026-12-27',60000),(1,'2026-12-28',20000)");
        var cambio = servicio.guardar(original, nueva(1, "Sur", null));
        assertEquals("Sur", leer().nombre());
        servicio.deshacer(cambio);
        assertEquals(original, leer());
        try (var s = db.createStatement(); var rs = s.executeQuery("""
                SELECT v.id, v.cliente_id, v.monto_total, v.monto_recibido, p.id, p.fecha, p.monto_pagado
                FROM ventas v JOIN pagos_cuenta_corriente p ON v.id=p.venta_id ORDER BY p.id
                """)) {
            for (int i=1; i<=2; i++) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
                assertEquals(1, rs.getInt(2));
                assertEquals(100000, rs.getDouble(3));
                assertEquals(80000, rs.getDouble(4));
                assertEquals(i, rs.getInt(5));
                assertEquals("2026-12-" + (26 + i), rs.getString(6));
                assertEquals(i == 1 ? 60000 : 20000, rs.getDouble(7));
            }
            assertFalse(rs.next());
        }
    }

    @Test void compartirNombreTelefonoYCorreoNoTransfiereLaDeuda() throws SQLException {
        ejecutar("INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido) VALUES(1,'2026-12-28',500,0)");
        var titular = new FichaCliente(1, "Taller Sur", "Ana", "2625 555 101", null, null, "taller@sur.example");
        servicio.guardar(original, titular);
        var otra = servicio.guardar(null, titular.conId(0)).despues();
        var entradas = servicio.consultar();
        assertEquals(2, entradas.size());
        assertEquals(50000, entradas.stream().filter(e -> e.id() == 1).findFirst().orElseThrow().cuenta().deuda());
        assertTrue(entradas.stream().filter(e -> e.id() == otra.id()).findFirst().orElseThrow().cuenta().ventas().isEmpty());
        servicio.deshacer(servicio.cambios().get(0));
        assertEquals(1, servicio.consultar().size());
        assertEquals(50000, servicio.consultar().get(0).cuenta().deuda());
    }

    @Test void errorPosteriorALaEscrituraRevierteLaFichaYNoAgregaUnCambio() throws SQLException {
        ejecutar("CREATE TRIGGER fallo AFTER UPDATE ON clientes BEGIN SELECT RAISE(FAIL,'prueba'); END");
        var historial = servicio.cambios();
        assertThrows(SQLException.class, () -> servicio.guardar(original, nueva(1, "Sur", null)));
        assertEquals(original, leer());
        assertEquals(historial, servicio.cambios());
        assertTrue(db.getAutoCommit());
    }

    @Test void unCambioPosteriorImpideEditarYEliminarDesdeUnaFichaDesactualizada() throws SQLException {
        ejecutar("UPDATE clientes SET encargado='Ana' WHERE id=1");
        assertThrows(IllegalArgumentException.class, () -> servicio.guardar(original, nueva(1, "Otro", null)));
        assertThrows(IllegalArgumentException.class, () -> servicio.guardar(original, null));
        assertEquals("Ana", leer().encargado());
        assertEquals(1, servicio.cambios().size());
    }

    @Test void vuelveAValidarElCuitAlEscribirAunqueElDirectorioNoLoTuviera() throws SQLException {
        ejecutar("INSERT INTO clientes(nombre_empresa,cuit) VALUES('Otro','30715500013')");
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardar(original, nueva(1, "Sur", "30-71550001-3")));
        assertEquals(2, dao.listar().size());
        assertEquals(1, servicio.cambios().size());
        assertTrue(dao.listar().stream().anyMatch(c -> FichaCliente.de(c).equals(original)));
    }
}
