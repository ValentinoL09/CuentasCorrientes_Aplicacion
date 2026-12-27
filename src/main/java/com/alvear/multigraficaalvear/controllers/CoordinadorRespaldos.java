package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.respaldos.GestorRespaldos;
import com.alvear.multigraficaalvear.respaldos.GestorRespaldos.Panel;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.stage.Window;

import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Una única cola para la agenda, el historial y las operaciones del usuario. */
final class CoordinadorRespaldos {
    interface Trabajo<T> { T ejecutar(GestorRespaldos gestor) throws Exception; }

    private final ScheduledExecutorService cola=Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t=new Thread(r,"Multigrafica-respaldos");
        t.setDaemon(true);
        return t;
    });
    private final Consumer<String> avisoMenu;
    private final String version;
    private final boolean casa;
    private GestorRespaldos gestor;
    private Consumer<Panel> vista;
    private Panel ultimo;
    private boolean ocupado;
    private boolean cerrado;

    CoordinadorRespaldos(String version,boolean casa,Consumer<String> avisoMenu) {
        this.version=version;
        this.casa=casa;
        this.avisoMenu=avisoMenu;
        cola.execute(()->ciclo(true));
        cola.scheduleWithFixedDelay(()->ciclo(false),30,30,TimeUnit.SECONDS);
    }

    private GestorRespaldos gestor() throws Exception {
        if (gestor==null) gestor=new GestorRespaldos(Path.of("."),version,casa);
        return gestor;
    }

    boolean ocupado() { return ocupado; }

    void observar(Consumer<Panel> receptor) {
        vista=receptor;
        if (vista!=null && ultimo!=null) vista.accept(ultimo);
    }

    private void notificar(Panel panel) {
        if (cerrado || panel.equals(ultimo)) return;
        ultimo=panel;
        avisoMenu.accept(!panel.aviso().isEmpty()?"Revisá los respaldos.":
                panel.pendientes()>0?"Hay copias externas pendientes.":"Guardá una copia de tus datos.");
        if (vista!=null) vista.accept(panel);
    }

    private void ciclo(boolean inicio) {
        try {
            gestor().programar(inicio,false);
            var panel=gestor.panel();
            Platform.runLater(()->notificar(panel));
        } catch (Exception ex) {
            var panel=gestor==null?null:gestor.panel();
            Platform.runLater(()->{
                if (panel!=null) notificar(panel);
                if (!cerrado) avisoMenu.accept("Revisá los respaldos.");
            });
        }
    }

    <T> void ejecutar(Trabajo<T> tarea,Consumer<T> hecho,Consumer<Exception> error) {
        if (cerrado || ocupado) return;
        ocupado=true;
        cola.execute(()->{
            try {
                T resultado=tarea.ejecutar(gestor());
                Panel panel=gestor.panel();
                Platform.runLater(()->{
                    ocupado=false;
                    notificar(panel);
                    hecho.accept(resultado);
                });
            } catch (Exception ex) {
                var panel=gestor==null?null:gestor.panel();
                Platform.runLater(()->{
                    ocupado=false;
                    if (panel!=null) notificar(panel);
                    error.accept(ex);
                });
            }
        });
    }

    boolean alSalir(Window owner) {
        if (ocupado) return false;
        if (cerrado) return true;
        var d=Dialogos.crear(owner,"Respaldos",418);
        var msg=Dialogos.parrafo("Comprobando si hay cambios para respaldar…","ayuda");
        d.getDialogPane().setContent(msg);
        var volver=Dialogos.boton(d,"Volver",ButtonBar.ButtonData.CANCEL_CLOSE,"limpiar");
        var salir=Dialogos.boton(d,"Salir sin copia",ButtonBar.ButtonData.OTHER,"peligro");
        salir.setVisible(false);
        volver.setDisable(true);
        d.setOnCloseRequest(event->{if (ocupado) event.consume();});
        boolean[] listo={false};
        ejecutar(g->{g.programar(false,true);return true;},ok->{
            listo[0]=true; d.close();
        },ex->{
            msg.setText("No se pudo comprobar el respaldo de cierre. Podés volver a revisar la carpeta y el espacio disponible.");
            salir.setVisible(true);
            volver.setDisable(false);
            owner.requestFocus();
            d.getDialogPane().getScene().getWindow().sizeToScene();
        });
        var res=d.showAndWait();
        return listo[0] || res.map(b->b.getButtonData()==ButtonBar.ButtonData.OTHER).orElse(false);
    }

    void detener() {
        cerrado=true;
        cola.shutdown();
    }
}
