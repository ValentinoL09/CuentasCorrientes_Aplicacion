package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.interfaz.EntornoFX;
import com.alvear.multigraficaalvear.respaldos.GestorRespaldos;
import com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static com.alvear.multigraficaalvear.interfaz.DialogosFX.*;
import static javafx.scene.control.ButtonBar.ButtonData.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EntornoFX.class)
class RespaldosFXTest {
    @TempDir Path raiz;
    @Test void exigeReconocerLaAdvertenciaAntesDeRecuperar() throws Exception {
        var g=gestor();
        try (var db=DatabaseConnection.abrir(raiz.resolve("multigrafica.db"),true);
             var st=db.obtener().createStatement()) {
            st.executeUpdate("INSERT INTO ventas(fecha,monto_total) VALUES('2025-08-12',100)");
            var copia=g.manual(raiz.resolve("anterior.db"));
            var revision=g.revisar(copia.local());
            var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/com/alvear/multigraficaalvear/views/RespaldosView.fxml"));
            loader.load();
            RespaldosController controller = loader.getController();
            controller.mostrar(g.panel());
            assertEquals("Con advertencias", ((Label)loader.getNamespace().get("sello")).getText());
            assertFalse(((Button)loader.getNamespace().get("btnRevisar")).isDisabled());
            responder(() -> assertFalse(DialogosRespaldos.confirmar(null,revision,copia)), p -> {
                ((TextField)p.lookup("#confirmacion")).setText("RECUPERAR");
                var aplicar=boton(p,OK_DONE);
                assertTrue(aplicar.isDisabled());
                var aviso=(CheckBox)p.lookup("#aceptarAdvertencia");
                aviso.fire();
                assertFalse(aplicar.isDisabled());
                aviso.fire();
                assertTrue(aplicar.isDisabled());
                cancelar(p);
            });
        }
    }
    @Test void historialDistingueArchivoIntegroDeRecuperacionBloqueada() throws Exception {
        try (var db = DatabaseConnection.abrir(raiz.resolve("multigrafica.db"), true);
             var st = db.obtener().createStatement()) {
            var g = gestor();
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES('Ejemplo')");
            st.executeUpdate("INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido) VALUES(1,'2026-12-20',100000,60000)");
            st.executeUpdate("INSERT INTO servicios(nombre) VALUES('Lona')");
            st.executeUpdate("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,1,100000)");
            g.programar(true,false);
            st.executeUpdate("INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado) VALUES(1,'2026-12-20',80000)");
            g.programar(false,true);
            var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/com/alvear/multigraficaalvear/views/RespaldosView.fxml"));
            loader.load();
            RespaldosController controller = loader.getController();
            controller.mostrar(gestor().consultar());
            var vista = loader.getNamespace();
            var filtro = (ComboBox<?>) vista.get("tipo");
            var skin = (javafx.scene.control.skin.ComboBoxListViewSkin<?>) filtro.getSkin();
            assertEquals(190, ((ListView<?>) skin.getPopupContent()).getMinWidth());
            assertEquals("Todos los tipos", filtro.getValue());
            var sello = (Label) vista.get("sello");
            var revisar = (Button) vista.get("btnRevisar");
            assertEquals("Bloqueada", sello.getText());
            assertTrue(revisar.isDisabled());
            assertTrue(((Label) vista.get("estado")).getText().contains("venta #1"));
            ((ListView<?>) vista.get("listaCopias")).getSelectionModel().select(1);
            assertEquals("Protegida", sello.getText());
            assertFalse(revisar.isDisabled());
        }
    }

    private GestorRespaldos gestor() throws Exception {
        return new GestorRespaldos(raiz, "1.1.0", false);
    }

    @Test void noPermiteGuardarUnPendriveSinDestinoYConservaLaCarpetaLocal() throws Exception {
        var g = gestor();
        var opciones = g.panel().opciones();
        responder(() -> {
            var nuevas = DialogosRespaldos.configurar(null, g.panel()).orElseThrow();
            assertEquals(Frecuencia.MANUAL, nuevas.frecuencia());
            assertEquals(opciones.carpeta(), nuevas.carpeta());
            assertNull(nuevas.usb());
        }, p -> {
            var externo = (CheckBox) p.lookup("#externo");
            externo.fire();
            assertTrue(boton(p, OK_DONE).isDisabled());
            externo.fire();
            var frecuencia = (ComboBox<?>) p.lookup("#frecuencia");
            frecuencia.getSelectionModel().select(frecuencia.getItems().indexOf(Frecuencia.MANUAL));
            assertTrue(p.lookup("#conservar").isDisabled());
            aceptar("Configurar respaldos").accept(p);
        });
    }

    @Test void laRetencionElegidaSeConservaAlReabrirYCancelarOtraEdicion() throws Exception {
        var g = gestor();
        g.configurar(Frecuencia.MANUAL, 7, Files.createDirectory(raiz.resolve("Locales")), null);
        var seleccion = new AtomicReference<Preferencias>();
        responder(() -> seleccion.set(DialogosRespaldos.configurar(null, g.panel()).orElseThrow()), p -> {
            var frecuencia = (ComboBox<?>) p.lookup("#frecuencia");
            frecuencia.getSelectionModel().select(frecuencia.getItems().indexOf(Frecuencia.CIERRE));
            var cantidad = (ComboBox<?>) p.lookup("#conservar");
            assertFalse(cantidad.isDisabled());
            cantidad.getSelectionModel().select(cantidad.getItems().indexOf(30));
            aceptar("Configurar respaldos").accept(p);
        });
        var o = seleccion.get();
        g.configurar(o.frecuencia(), o.conservar(), o.carpeta(), o.usb());
        var panel = gestor().panel();
        responder(() -> assertTrue(DialogosRespaldos.configurar(null, panel).isEmpty()), p -> {
            assertEquals(Frecuencia.CIERRE, ((ComboBox<?>) p.lookup("#frecuencia")).getValue());
            var cantidad = (ComboBox<?>) p.lookup("#conservar");
            assertEquals(30, cantidad.getValue());
            cantidad.getSelectionModel().selectFirst();
            cancelar(p);
        });
        assertEquals(30, gestor().panel().opciones().conservar());
    }

    private Copia preparar(GestorRespaldos g) throws Exception {
        try (var db = DatabaseConnection.abrir(raiz.resolve("multigrafica.db"), true);
             var st = db.obtener().createStatement()) {
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES ('Sur')");
            var copia = g.manual(raiz.resolve("Manual.db"));
            st.executeUpdate("INSERT INTO clientes(nombre_empresa) VALUES ('Norte')");
            st.executeUpdate("INSERT INTO servicios(nombre,precio_sugerido) VALUES ('Lonas',500)");
            return copia;
        }
    }

    @Test void cancelarEsLaOpcionPredeterminadaInclusoConLaConfirmacionEscrita() throws Exception {
        var g = gestor();
        var copia = preparar(g);
        var revision = g.revisar(copia.local());
        responder(() -> assertFalse(DialogosRespaldos.confirmar(null, revision, copia)), p -> {
            var campo = (TextField) p.lookup("#confirmacion");
            var aplicar = boton(p, OK_DONE);
            for (String texto : List.of("", "RECUPERA", "recuperar", "RECUPERAR ", "RECUPERAR", "RE")) {
                campo.setText(texto);
                assertEquals(!texto.equals("RECUPERAR"), aplicar.isDisabled());
            }
            campo.setText("RECUPERAR");
            assertFalse(aplicar.isDefaultButton());
            assertTrue(boton(p, CANCEL_CLOSE).isDefaultButton());
            cancelar(p);
        });
        assertEquals(revision, g.revisar(copia.local()));
        assertEquals(1, g.panel().copias().size());
    }

    @Test void comparaLosRegistrosYPermiteVolverAlEstadoPrevio() throws Exception {
        var g = gestor();
        var copia = preparar(g);
        var revision = g.revisar(copia.local());
        assertEquals(new Totales(2, 0, 0, 1), revision.actual());
        assertEquals(new Totales(1, 0, 0, 0), revision.copia());
        responder(() -> assertTrue(DialogosRespaldos.confirmar(null, revision, copia)), p -> {
            var despues = ((VBox) p.lookup(".despues")).getChildren().stream()
                    .filter(n -> n.getStyleClass().contains("dato"))
                    .map(n -> ((Label) n).getText()).toList();
            assertEquals(List.of("1", "0", "0", "0"), despues);
            ((TextField) p.lookup("#confirmacion")).setText("RECUPERAR");
            aceptar("Revisar recuperación").accept(p);
        });
        var previa = g.recuperar(revision);
        assertEquals(Tipo.PREVIA, previa.tipo());
        var vuelta = g.revisar(previa.local());
        assertEquals(revision.copia(), vuelta.actual());
        assertEquals(revision.actual(), vuelta.copia());
        responder(() -> DialogosRespaldos.completada(null, previa.local()), p -> {
            assertTrue(p.lookupAll(".proteccion").stream().anyMatch(n ->
                    ((Label) n).getText().equals(previa.local().toString())));
            aceptar("Recuperación completada").accept(p);
        });
        g.recuperar(vuelta);
        assertEquals(revision.actual(), g.revisar(copia.local()).actual());
    }
}
