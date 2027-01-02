package com.alvear.multigraficaalvear.interfaz;

import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Atiende los diálogos modales que abre una acción, incluso si aparecen en secuencia. */
public final class DialogosFX {
    private DialogosFX() {}

    @SafeVarargs
    public static void responder(Runnable abrir, Consumer<DialogPane>... pasos) {
        var pendientes = new ArrayDeque<Consumer<DialogPane>>();
        for (var paso : pasos) pendientes.add(paso);
        var fallo = new AtomicReference<Throwable>();
        ListChangeListener<Window> observar = cambios -> {
            while (cambios.next()) {
                for (var ventana : cambios.getAddedSubList()) {
                    if (!(ventana.getScene().getRoot() instanceof DialogPane panel)) continue;
                    // showAndWait procesa esta tarea una vez que el diálogo está disponible.
                    Platform.runLater(() -> {
                        try {
                            assertFalse(pendientes.isEmpty(), "Se abrió un diálogo inesperado");
                            pendientes.remove().accept(panel);
                            assertFalse(ventana.isShowing(), "La acción dejó el diálogo abierto");
                        } catch (Throwable error) {
                            fallo.compareAndSet(null, error);
                            ventana.hide();
                        }
                    });
                }
            }
        };
        Window.getWindows().addListener(observar);
        try {
            abrir.run();
        } finally {
            Window.getWindows().removeListener(observar);
        }
        if (fallo.get() != null) throw new AssertionError("Falló la revisión del diálogo", fallo.get());
        assertTrue(pendientes.isEmpty(), "Faltó un diálogo de confirmación");
    }

    public static Button boton(DialogPane panel, ButtonBar.ButtonData dato) {
        var tipo = panel.getButtonTypes().stream().filter(b -> b.getButtonData() == dato)
                .findFirst().orElseThrow(() -> new AssertionError("Falta la acción " + dato));
        return (Button) panel.lookupButton(tipo);
    }

    public static Consumer<DialogPane> aceptar(String titulo) {
        return panel -> {
            assertEquals(titulo, ((Stage) panel.getScene().getWindow()).getTitle());
            var accion = boton(panel, titulo.equals("Revisar venta")
                    ? ButtonBar.ButtonData.FINISH : ButtonBar.ButtonData.OK_DONE);
            assertFalse(accion.isDisabled(), titulo);
            accion.fire();
        };
    }

    public static void cancelar(DialogPane panel) {
        boton(panel, ButtonBar.ButtonData.CANCEL_CLOSE).fire();
    }

    static TextField nuevoMonto(DialogPane panel) {
        return assertInstanceOf(TextField.class, panel.lookup("#txtNuevoMonto"));
    }
}
