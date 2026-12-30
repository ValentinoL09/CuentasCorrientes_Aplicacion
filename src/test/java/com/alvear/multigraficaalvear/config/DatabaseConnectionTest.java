package com.alvear.multigraficaalvear.config;

import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.daos.ServicioDAO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {
    @TempDir Path carpeta;

    @Test void dosRepositoriosYaConstruidosRecuperanLosDatosYLasClavesForaneas() throws Exception {
        var archivo = carpeta.resolve("base de prueba.db");
        try (var base = DatabaseConnection.abrir(archivo, true)) {
            var clientes = new ClienteDAO(base);
            var servicios = new ServicioDAO(base);
            var anterior = base.obtener();
            try (var st = anterior.createStatement()) {
                st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Taller')");
                st.executeUpdate("INSERT INTO servicios(nombre) VALUES('Diseño')");
            }
            assertEquals(1, clientes.listar().size());
            assertEquals(1, servicios.catalogo().size());
            assertSame(anterior, base.obtener());
            anterior.close();
            assertEquals("Taller", clientes.listar().get(0).getNombreEmpresa());
            assertEquals("Diseño", servicios.catalogo().get(0).ficha().nombre());
            assertNotSame(anterior, base.obtener());
            try (var st = base.obtener().createStatement(); var rs = st.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
        }
        try (var base = DatabaseConnection.abrir(archivo, false)) {
            assertEquals(1, new ClienteDAO(base).listar().size());
        }
    }

    @Test void instaladaNoCreaUnaBaseSiFaltaOEstaVacia() throws Exception {
        var ruta = carpeta.resolve("datos.db");
        assertThrows(SQLException.class, () -> DatabaseConnection.abrir(ruta, false));
        assertFalse(Files.exists(ruta));
        Files.createFile(ruta);
        assertThrows(SQLException.class, () -> DatabaseConnection.abrir(ruta, false));
        assertEquals(0, Files.size(ruta));
    }

    @Test void reconectarNoCreaNiInicializaOtroArchivo() throws Exception {
        var ruta = carpeta.resolve("datos.db");
        var original = carpeta.resolve("original.db");
        try (var base = DatabaseConnection.abrir(ruta, true)) {
            base.obtener().close();
            Files.move(ruta, original);
            assertThrows(SQLException.class, base::obtener);
            assertFalse(Files.exists(ruta));
            Files.createFile(ruta);
            assertThrows(SQLException.class, base::obtener);
            assertEquals(0, Files.size(ruta));
            Files.writeString(ruta, "archivo ajeno");
            assertThrows(SQLException.class, base::obtener);
            assertEquals("archivo ajeno", Files.readString(ruta));
            Files.delete(ruta);
            Files.move(original, ruta);
            assertTrue(base.obtener().getAutoCommit());
        }
    }

    @Test void noPrestaUnaConexionConTrabajoPendiente() throws Exception {
        try (var base = DatabaseConnection.abrir(carpeta.resolve("datos.db"), true)) {
            var c = base.obtener();
            c.setAutoCommit(false);
            assertThrows(SQLException.class, base::obtener);
            assertFalse(c.isClosed());
            assertFalse(c.getAutoCommit());
            c.rollback();
            c.setAutoCommit(true);
            assertSame(c, base.obtener());
        }
    }

    @Test void cierreDefinitivoEsIdempotenteYAislado() throws Exception {
        try (var otra = DatabaseConnection.abrir(carpeta.resolve("otra.db"), true)) {
            var base = DatabaseConnection.abrir(carpeta.resolve("datos.db"), true);
            var c = base.obtener();
            base.close();
            base.close();
            assertTrue(c.isClosed());
            assertThrows(SQLException.class, base::obtener);
            assertFalse(otra.obtener().isClosed());
        }
    }

    @Test void rechazaArchivoDanadoSinReemplazarlo() throws Exception {
        var ruta = Files.writeString(carpeta.resolve("datos.db"), "contenido de prueba");
        assertThrows(SQLException.class, () -> DatabaseConnection.abrir(ruta, false));
        assertEquals("contenido de prueba", Files.readString(ruta));
    }

    @Test void reconectarNoReinstalaUnaTablaFaltante() throws Exception {
        var ruta = carpeta.resolve("datos.db");
        try (var base = DatabaseConnection.abrir(ruta, true)) {
            try (var st = base.obtener().createStatement()) {
                st.execute("DROP TABLE pagos_cuenta_corriente");
            }
            base.obtener().close();
            assertThrows(SQLException.class, base::obtener);
            assertThrows(SQLException.class, base::obtener);
        }
    }
}
