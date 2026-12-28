package com.alvear.multigraficaalvear.actualizacion;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;
import java.security.KeyPairGenerator;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

class PruebaInternetTest {
    @TempDir Path raiz;

    private Actualizador crear(String tipo) throws Exception {
        var clave = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPublic();
        return new Actualizador(raiz,new Publicacion.Canal(tipo,"1.0.0",clave));
    }

    @Test void nuncaMezclaCanales() throws Exception {
        var prueba = crear("internet");
        var estable = crear("estable");
        assertTrue(prueba.url(null).getPath().endsWith("/download/v1.0.1-prueba.1/actualizacion.mg"));
        assertTrue(prueba.url("1.0.1").getPath().endsWith("/download/v1.0.1-prueba.1/Multigrafica-1.0.1.jar"));
        assertTrue(estable.url(null).getPath().endsWith("/latest/download/actualizacion.mg"));
        assertTrue(estable.url("1.0.1").getPath().endsWith("/download/v1.0.1/Multigrafica-1.0.1.jar"));
        assertThrows(IllegalStateException.class,()->crear("demo").url(null));
        assertThrows(IllegalArgumentException.class,()->crear("privado"));
    }

    @Test void soloInicializaUnaVez() throws Exception {
        Files.createDirectory(raiz.resolve("programa"));
        Files.createFile(raiz.resolve(Publicacion.INICIALIZAR));
        BaseDePrueba.abrir(raiz);
        assertFalse(Files.exists(raiz.resolve(Publicacion.INICIALIZAR)));
        var base = raiz.resolve("multigrafica.db");
        try(var conexion=DriverManager.getConnection("jdbc:sqlite:"+base);var st=conexion.createStatement()){
            st.execute("INSERT INTO ventas(cliente_id,monto_total,monto_recibido) VALUES(1,32500,12000)");
        }
        BaseDePrueba.abrir(raiz);
        try(var conexion=DriverManager.getConnection("jdbc:sqlite:"+base);var st=conexion.createStatement();
            var r=st.executeQuery("SELECT (SELECT COUNT(*) FROM clientes), (SELECT COUNT(*) FROM servicios), monto_total-monto_recibido FROM ventas")){
            assertTrue(r.next());assertEquals(2,r.getInt(1));assertEquals(2,r.getInt(2));assertEquals(20500,r.getInt(3));
        }
        Files.delete(base);
        assertThrows(IOException.class,()->BaseDePrueba.abrir(raiz));
        assertFalse(Files.exists(base));
    }

    @Test void rechazaUnaBasePreexistenteSinModificarla() throws Exception {
        Files.createDirectory(raiz.resolve("programa"));
        Path marca = Files.createFile(raiz.resolve(Publicacion.INICIALIZAR));
        Path base = raiz.resolve("multigrafica.db");
        try(var db=DriverManager.getConnection("jdbc:sqlite:"+base);var st=db.createStatement()){
            st.execute("CREATE TABLE solo_trabajo (id INTEGER)");
        }
        var original=Files.readAllBytes(base);
        assertThrows(IOException.class,()->BaseDePrueba.abrir(raiz));
        Files.delete(marca);
        assertThrows(IOException.class,()->BaseDePrueba.abrir(raiz));
        assertArrayEquals(original,Files.readAllBytes(base));
    }
}
