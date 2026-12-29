package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.clientes.ServicioClientes;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.models.*;
import org.junit.jupiter.api.*;

import java.sql.*;
import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.clientes.ConsultaClientes.*;
import static org.junit.jupiter.api.Assertions.*;

class DirectorioClientesTest {
    private Connection db;
    private ClienteDAO dao;
    private ServicioClientes directorio;

    @BeforeEach void iniciar() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        dao = new ClienteDAO(db);
        directorio = new ServicioClientes(dao);
    }

    @AfterEach void cerrar() throws SQLException { db.close(); }

    private void ejecutar(String sql) throws SQLException {
        try (var s = db.createStatement()) { s.execute(sql); }
    }

    private FichaCliente guardar(FichaCliente antes, String nombre, String cuit) throws SQLException {
        return directorio.guardar(antes,
                new FichaCliente(antes == null ? 0 : antes.id(), nombre, null, null, null, cuit, null)).despues();
    }

    private FichaCliente ficha(int id) throws SQLException {
        return FichaCliente.de(dao.listar().stream().filter(c -> c.getId() == id).findFirst().orElseThrow());
    }

    @Test void soloNombreEsObligatorio() throws SQLException {
        var a = guardar(null, " BGC SRL ", "");
        assertEquals("BGC SRL", a.nombre());
        assertNull(ficha(a.id()).cuit());
        assertNotEquals(a.id(), guardar(null, "Otra", null).id());
        assertEquals("BGC Sur SRL", guardar(ficha(a.id()), "BGC Sur SRL", "").nombre());
        assertThrows(IllegalArgumentException.class, () -> guardar(null, "  ", null));
        assertThrows(IllegalArgumentException.class, () -> guardar(null, "Empresa", "30-X-1"));
        assertThrows(IllegalArgumentException.class, () -> directorio.guardar(null,
                new FichaCliente(0,"Prueba",null,null,null,null,"a@")));
        assertEquals(2, dao.listar().size());
    }

    @Test void noInvalidaUnaFichaAntiguaAlCambiarOtroDato() throws SQLException {
        ejecutar("INSERT INTO clientes(nombre_empresa,cuit,correo) VALUES ('Sur','DNI viejo','a@')");
        var original = ficha(1);
        var nueva = new FichaCliente(1,"Sur","Ana","","","DNI viejo","a@");
        directorio.guardar(original,nueva);
        assertEquals("Ana", ficha(1).encargado());
        assertEquals("DNI viejo", ficha(1).cuit());
        assertNull(ficha(1).telefono());
    }

    @Test void cuitUnicoConYSinSeparadoresEnAltasYEdiciones() throws SQLException {
        ejecutar("INSERT INTO clientes(nombre_empresa,cuit) VALUES ('Centro','30715500013')");
        var a = guardar(null,"Cliente", "30 71550002 1");
        assertEquals("30-71550002-1", a.cuit());
        var error = assertThrows(IllegalArgumentException.class, () -> guardar(null,"Otro","30-71550001-3"));
        assertTrue(error.getMessage().contains("Centro"));
        assertThrows(IllegalArgumentException.class, () -> guardar(a,"Nombre fallido","30 71550001 3"));
        assertEquals(a,ficha(a.id()));
        assertEquals(1,directorio.cambios().size());
        assertTrue(db.getAutoCommit());
    }

    @Test void deshacerEnOrdenPorClienteYRestaurarElId() throws SQLException {
        var a = guardar(null, "A", null);
        var b = guardar(a, "B", null);
        var anterior = directorio.cambios().get(0);
        var c = guardar(b,"C",null);
        var ultimo = directorio.cambios().get(0);
        var otro = guardar(null,"Otro",null);
        assertThrows(IllegalArgumentException.class, () -> directorio.deshacer(anterior));
        assertEquals(c, ficha(c.id()));
        directorio.deshacer(ultimo);
        assertEquals(b, ficha(c.id()));
        directorio.deshacer(anterior);
        assertEquals(a, ficha(c.id()));
        assertEquals(otro, ficha(otro.id()));
        directorio.deshacer(directorio.guardar(a, null));
        assertEquals(a, ficha(a.id()));
    }

    @Test void ventasImpidenEliminarYDeshacerAltaInclusoSiEstanSaldadas() throws SQLException {
        var a = guardar(null,"Cliente",null);
        ejecutar("INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido) VALUES (1,'2026-12-24',25,25)");
        ejecutar("INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado) VALUES (1,'2026-12-24',25)");
        assertThrows(IllegalArgumentException.class, () -> directorio.guardar(a,null));
        assertThrows(IllegalArgumentException.class, () -> directorio.deshacer(directorio.cambios().get(0)));
        assertEquals(a, ficha(a.id()));
        guardar(a,"Comercio",null);
        try (var s = db.createStatement(); var rs = s.executeQuery(
                "SELECT cliente_id,monto_recibido,monto_pagado FROM ventas v JOIN pagos_cuenta_corriente p ON p.venta_id=v.id")) {
            assertTrue(rs.next());
            assertEquals(1,rs.getInt(1));
            assertEquals(25,rs.getDouble(2));
            assertEquals(25,rs.getDouble(3));
        }
    }

    @Test void noPisaUnaEdicionPosteriorNiConsumeElHistorialAlFallar() throws SQLException {
        var a = guardar(null,"Uno",null);
        guardar(a,"Dos",null);
        ejecutar("UPDATE clientes SET nombre_empresa='Tres' WHERE id=1");
        assertThrows(IllegalArgumentException.class, () -> directorio.deshacer(directorio.cambios().get(0)));
        assertEquals("Tres",ficha(1).nombre());
        assertEquals(2,directorio.cambios().size());
    }

    @Test void noRestauraUnCuitYaReutilizado() throws SQLException {
        var a = guardar(null,"Uno","30715500013");
        var baja = directorio.guardar(a,null);
        guardar(null,"Dos","30-71550001-3");
        assertThrows(IllegalArgumentException.class, () -> directorio.deshacer(baja));
        assertEquals(1,dao.listar().size());
        assertTrue(directorio.esUltimo(baja));
    }

    @Test void conservaCincoCambiosReales() throws SQLException {
        for(int i=0; i<7; i++) guardar(null,"Local " + i,null);
        assertNull(directorio.guardar(ficha(7),ficha(7)));
        assertEquals(5,directorio.cambios().size());
        assertEquals(3,directorio.cambios().get(4).id());
    }

    @Test void buscaEnLosSeisCamposYSinConfundirNumeros() {
        var a = new Cliente(1,"Café","Inés","2625 421 508","650-413","30-71550001-3","cafe@sol.example");
        var b = new Cliente(10,"Otro",null,null,null,null,null);
        var lista = agrupar(List.of(a,b),List.of());
        for(String q:List.of(" cafe ","ines","26254215","650 413","30715500013","30-71550001-3","@sol","#001","#1")) {
            assertEquals(List.of(1),filtrar(lista,q,Estado.TODOS,Orden.NOMBRE).stream().map(Entrada::id).toList(),q);
        }
    }

    @Test void diferenciaSinVentasYSaldadasYOrdenaPorFechaLuegoNumero() {
        var lista = agrupar(List.of(new Cliente(1,"Sur",null,null,null,null,null),
                        new Cliente(2,"Sur",null,null,null,null,null),new Cliente(3,"Norte",null,null,null,null,null)),
                List.of(new Venta(4,1,"",200.25,50,LocalDate.of(2026,12,24),""),
                        new Venta(9,2,"",500,500,LocalDate.of(2026,12,24),""),
                        new Venta(20,1,"",10,3.25,LocalDate.of(2026,12,20),"")));
        assertEquals(15700, filtrar(lista,"",Estado.DEUDA,Orden.DEUDA).get(0).cuenta().deuda());
        assertEquals(2,filtrar(lista,"",Estado.TODOS,Orden.ACTIVIDAD).get(0).id());
        assertEquals(3,filtrar(lista,"",Estado.SIN_VENTAS,Orden.ALTAS).get(0).id());
        assertEquals(2,filtrar(lista,"",Estado.AL_DIA,Orden.NOMBRE).get(0).id());
    }
}
