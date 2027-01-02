package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.actualizacion.FichaDemo;
import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import com.alvear.multigraficaalvear.interfaz.EntornoFX;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EntornoFX.class)
class ActualizacionesFXTest {
    @TempDir Path raiz;
    private BorderPane marco;
    private Button acceso;
    private PanelActualizaciones panel;
    private KeyPair claves;
    private Path prueba;

    private void preparar(Supplier<List<String>> pendientes) throws Exception {
        prueba = Files.createDirectory(raiz.resolve("prueba"));
        claves = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var canal = new Publicacion.Canal("demo", "1.0.0", claves.getPublic());
        assertTrue(canal.local());
        montar(new Actualizador(raiz, canal), pendientes);
    }

    private void montar(Actualizador servicio, Supplier<List<String>> pendientes) {
        marco = new BorderPane();
        acceso = new Button();
        marco.setTop(acceso);
        marco.setCenter(new StackPane());
        new Scene(marco, 1280, 720);
        panel = new PanelActualizaciones(marco, acceso, servicio, pendientes);
    }

    private Path anunciar(String version) throws Exception {
        var ruta = Files.writeString(prueba.resolve(Publicacion.archivo(version)), "demo");
        Files.write(prueba.resolve("actualizacion.mg"), FichaDemo.firmar(ruta, version, claves));
        return ruta;
    }

    private void pulsar(String id) {
        var boton = assertInstanceOf(Button.class, marco.lookup("#" + id), id);
        assertFalse(boton.isDisabled(), id);
        boton.fire();
    }

    // El trabajo asíncrono termina en Platform.runLater. Dejar que JavaFX procese sus eventos.
    private void esperar(String id) {
        Object clave = new Object();
        long inicio = System.nanoTime();
        var pulsos = new AnimationTimer() {
            @Override public void handle(long ahora) {
                if (marco.lookup("#" + id) != null || System.nanoTime() - inicio > TimeUnit.SECONDS.toNanos(5)) {
                    stop();
                    Platform.exitNestedEventLoop(clave, null);
                }
            }
        };
        pulsos.start();
        try {
            Platform.enterNestedEventLoop(clave);
        } finally {
            pulsos.stop();
        }
        assertNotNull(marco.lookup("#" + id), "No apareció " + id);
    }

    private void etiqueta(String id, String esperado) {
        marco.applyCss();
        marco.layout();
        assertEquals(esperado, assertInstanceOf(Label.class, marco.lookup("#" + id)).getText());
    }

    private void sinInstalacion() {
        assertFalse(panel.ocupado());
        assertEquals(0, Actualizador.codigoSalida());
        assertFalse(Files.exists(raiz.resolve("programa/pendiente.mg")));
        assertFalse(Files.exists(raiz.resolve("respaldos")));
        assertFalse(Files.exists(raiz.resolve("multigrafica.db")));
    }

    @Test void elModoDesarrolloNoOfreceDescargasYDevuelveElControlAlMenu() {
        montar(null, List::of);
        acceso.fire();
        assertTrue(marco.getCenter().isDisabled());
        assertTrue(acceso.isDisabled());
        etiqueta("estadoActualizacion", "Modo de desarrollo");
        assertNull(marco.lookup("#instalarVersion"));
        assertNull(marco.lookup("#revisarVersion"));
        pulsar("volverActualizaciones");
        assertNull(marco.lookup("#panelActualizaciones"));
        assertFalse(marco.getCenter().isDisabled());
        assertFalse(acceso.isDisabled());
        sinInstalacion();
    }

    @Test void unaFichaInvalidaPermiteReintentarConLaVersionActual() throws Exception {
        preparar(List::of);
        anunciar("1.0.3");
        var ficha = prueba.resolve("actualizacion.mg");
        var datos = Files.readAllBytes(ficha);
        datos[datos.length - 1] ^= 1;
        Files.write(ficha, datos);
        acceso.fire();
        esperar("revisarVersion");
        etiqueta("estadoActualizacion", "Actualización no verificada");
        assertNull(marco.lookup("#instalarVersion"));
        anunciar("1.0.0");
        pulsar("revisarVersion");
        esperar("revisarVersion");
        etiqueta("estadoActualizacion", "El sistema está al día");
        assertNull(marco.lookup("#instalarVersion"));
        sinInstalacion();
    }

    @Test void posponerConservaLaOfertaYPermiteSeguirTrabajando() throws Exception {
        preparar(List::of);
        anunciar("1.0.3");
        acceso.fire();
        esperar("posponerVersion");
        etiqueta("versionDisponible", "1.0.3");
        pulsar("posponerVersion");
        assertEquals("Nueva versión", acceso.getText());
        assertFalse(marco.getCenter().isDisabled());
        assertFalse(acceso.isDisabled());
        acceso.fire();
        etiqueta("versionDisponible", "1.0.3");
        pulsar("cerrarPanel");
        assertNull(marco.lookup("#panelActualizaciones"));
        sinInstalacion();
    }

    @Test void losBorradoresImpidenIniciarLaInstalacion() throws Exception {
        preparar(() -> List.of("Ventas", "Cuentas corrientes"));
        anunciar("1.0.3");
        acceso.fire();
        esperar("instalarVersion");
        pulsar("instalarVersion");
        etiqueta("estadoActualizacion", "Hay cambios sin guardar");
        var aviso = assertInstanceOf(Label.class, marco.lookup(".act-descripcion")).getText();
        assertTrue(aviso.contains("Ventas") && aviso.contains("Cuentas corrientes"));
        pulsar("volverActualizaciones");
        assertFalse(marco.getCenter().isDisabled());
        sinInstalacion();
    }

    @Test void elPanelExplicaElBloqueoSinReiniciar() throws Exception {
        preparar(List::of);
        var programa = Files.createDirectory(raiz.resolve("programa"));
        var actual = Files.writeString(programa.resolve(Publicacion.archivo("1.0.0")), "original");
        var ficha = FichaDemo.firmar(actual, "1.0.0", claves);
        Files.write(programa.resolve("actual.mg"), ficha);
        anunciar("1.0.3");
        try (var db = java.sql.DriverManager.getConnection("jdbc:sqlite:" + raiz.resolve("multigrafica.db"));
             var st = db.createStatement()) {
            com.alvear.multigraficaalvear.config.DatabaseInitializer.initializeDatabase(db);
            st.execute("INSERT INTO ventas(monto_total,monto_recibido,fecha) VALUES(100000,80000,'2026-12-28')");
            st.execute("INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES(1,110000,'2026-12-29')");
        }
        acceso.fire();
        esperar("instalarVersion");
        pulsar("instalarVersion");
        esperar("revisarVersion");
        etiqueta("estadoActualizacion", "No se pudo verificar el respaldo");
        pulsar("detalleRespaldo");
        assertTrue(assertInstanceOf(Label.class,marco.lookup("#motivoRespaldo")).getText().contains("venta #1"));
        assertArrayEquals(ficha,Files.readAllBytes(programa.resolve("actual.mg")));
        assertFalse(Files.exists(programa.resolve("pendiente.mg")));
        assertEquals(0,Actualizador.codigoSalida());
        pulsar("volverActualizaciones");
        assertFalse(marco.getCenter().isDisabled());
    }

    @Test void unPaqueteDistintoAlAnunciadoNoReiniciaNiDejaDescargasParciales() throws Exception {
        preparar(List::of);
        var programa = Files.createDirectory(raiz.resolve("programa"));
        var actual = Files.writeString(programa.resolve(Publicacion.archivo("1.0.0")), "original");
        var ficha = FichaDemo.firmar(actual, "1.0.0", claves);
        Files.write(programa.resolve("actual.mg"), ficha);
        var siguiente = anunciar("1.0.3");
        Files.writeString(siguiente, "otro");
        acceso.fire();
        esperar("instalarVersion");
        pulsar("instalarVersion");
        assertTrue(panel.ocupado());
        assertTrue(marco.lookup("#cerrarPanel").isDisabled());
        esperar("revisarVersion");
        etiqueta("estadoActualizacion", "Archivo no verificado");
        assertArrayEquals(ficha, Files.readAllBytes(programa.resolve("actual.mg")));
        assertEquals("original", Files.readString(actual));
        assertFalse(Files.exists(programa.resolve(siguiente.getFileName())));
        try (var archivos = Files.list(programa)) {
            assertFalse(archivos.anyMatch(p -> p.toString().endsWith(".part")));
        }
        pulsar("volverActualizaciones");
        assertFalse(marco.getCenter().isDisabled());
        sinInstalacion();
    }
}
