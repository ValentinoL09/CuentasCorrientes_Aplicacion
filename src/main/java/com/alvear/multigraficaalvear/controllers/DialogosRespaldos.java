package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;
import java.nio.file.Path;
import java.util.Optional;
import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;
import static javafx.scene.control.ButtonBar.ButtonData.*;

final class DialogosRespaldos {
    private DialogosRespaldos() {}

    private static Dialog<ButtonType> crearDialogo(Window w, String titulo) {
        var d = crear(w, titulo, 548);
        d.getDialogPane().getStylesheets().add(DialogosRespaldos.class.getResource(
                "/com/alvear/multigraficaalvear/css/respaldos.css").toExternalForm());
        return d;
    }

    private static HBox ubicacion(Window w, TextField campo, String titulo, Path ruta) {
        campo.setText(ruta == null ? "" : ruta.toString());
        campo.setEditable(false);
        var rutaCompleta = new Tooltip();
        rutaCompleta.textProperty().bind(campo.textProperty());
        campo.setTooltip(rutaCompleta);
        campo.setAccessibleText(titulo);
        campo.setPromptText("Sin configurar");
        campo.getStyleClass().add("entrada");
        HBox.setHgrow(campo, Priority.ALWAYS);
        var elegir = new Button("Elegir carpeta");
        elegir.getStyleClass().addAll("accion-venta", "limpiar");
        elegir.setOnAction(e -> {
            var selector = new DirectoryChooser();
            selector.setTitle(titulo);
            var f = selector.showDialog(w);
            if (f != null) campo.setText(f.toString());
        });
        var fila = new HBox(10, campo, elegir);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    static Optional<Preferencias> configurar(Window owner, Panel panel) {
        var d = crearDialogo(owner, "Configurar respaldos");
        var opciones = panel.opciones();
        var frecuencia = new ComboBox<Frecuencia>();
        frecuencia.setId("frecuencia");
        frecuencia.getItems().setAll(Frecuencia.values());
        frecuencia.setValue(opciones.frecuencia());
        var cantidad = new ComboBox<Integer>();
        cantidad.setId("conservar");
        cantidad.getItems().setAll(7,15,30);
        cantidad.setValue(opciones.conservar());
        for (var combo : new ComboBox<?>[]{frecuencia,cantidad}) {
            combo.getStyleClass().add("opcion-copia");
            combo.setMaxWidth(Double.MAX_VALUE);
            EstiloRespaldos.selector(combo);
        }
        var horarios = new VBox(7,texto("Frecuencia", "etiqueta"),frecuencia);
        HBox.setHgrow(horarios, Priority.ALWAYS);
        var conservar = new VBox(7,texto("Copias automáticas", "etiqueta"),cantidad);
        var local = new TextField();
        var externo = new TextField();
        var usb = new CheckBox("Guardar también en un pendrive");
        usb.setId("externo");
        usb.setSelected(opciones.usb()!=null);
        var segunda = ubicacion(owner, externo, "Carpeta del pendrive", opciones.usb());
        segunda.disableProperty().bind(usb.selectedProperty().not());
        var explicacion = parrafo("", "ayuda");
        Runnable ajustar = () -> {
            boolean manual = frecuencia.getValue() == Frecuencia.MANUAL;
            conservar.setDisable(manual);
            explicacion.setText(manual ? "Las copias automáticas quedan desactivadas. Se conservan las copias anteriores." :
                    "También se revisan los cambios al abrir. Solo se limpian las automáticas locales verificadas y sin envíos pendientes.");
        };
        frecuencia.setOnAction(e -> ajustar.run());
        ajustar.run();
        String nota = panel.pendientes()>0 ?
                "En espera de envío · " + panel.pendientes() + ". Si cambiás el destino, las pendientes esperarán al pendrive original." :
                "Se crea una marca en la carpeta para reconocerla. Si desconectás el pendrive, se guarda la copia local y el envío queda pendiente.";
        var caja = new VBox(11, texto("Configurar respaldos","titulo-edicion"),
                new HBox(19, horarios, conservar), explicacion, texto("Carpeta local de las copias automáticas","etiqueta"),
                ubicacion(owner, local, "Carpeta en esta computadora",opciones.carpeta()), usb, segunda,
                parrafo(nota, "proteccion"));
        d.getDialogPane().setContent(caja);
        boton(d,"Cancelar", CANCEL_CLOSE,"limpiar");
        var aceptar = boton(d,"Guardar cambios", OK_DONE,"confirmar");
        aceptar.disableProperty().bind(usb.selectedProperty().and(externo.textProperty().isEmpty()));
        return d.showAndWait().filter(b -> b.getButtonData()==OK_DONE).map(b ->
                new Preferencias(frecuencia.getValue(),cantidad.getValue(),Path.of(local.getText()),
                        usb.isSelected() ? Path.of(externo.getText()) : null,""));
    }

    private static VBox columna(String titulo, String a, String b, String c, String d) {
        var v = new VBox(7,texto(titulo,"etiqueta"),texto(a,"dato"),texto(b,"dato"),texto(c,"dato"),texto(d,"dato"));
        v.setPrefWidth(145);
        return v;
    }

    private static VBox columna(String titulo, Totales n) {
        var v = columna(titulo,""+n.clientes(),""+n.ventas(),""+n.pagos(),""+n.servicios());
        v.setAlignment(Pos.TOP_RIGHT);
        return v;
    }

    static boolean confirmar(Window owner, Revision r, Copia seleccion) {
        var d = crearDialogo(owner, "Revisar recuperación");
        var despues = columna("Con la copia", r.copia());
        despues.getStyleClass().add("despues");
        var datos = new HBox(6, columna("Registros","Clientes","Ventas","Pagos","Servicios"),
                columna("Ahora", r.actual()), despues);
        datos.getStyleClass().add("comparacion");
        var nombre = texto(r.archivo().getFileName().toString(),"ayuda");
        nombre.setTooltip(new Tooltip(r.archivo().toString()));
        nombre.setMaxWidth(480);
        var confirmar = new TextField();
        confirmar.setId("confirmacion");
        confirmar.getStyleClass().add("entrada");
        confirmar.setPromptText("RECUPERAR");
        confirmar.setAccessibleText("Escribí RECUPERAR para continuar");
        var reconocer = new CheckBox("Revisé los importes de las ventas sin artículos");
        reconocer.setId("aceptarAdvertencia");
        boolean advertencia = !r.advertencia().isEmpty();
        reconocer.setVisible(advertencia);
        reconocer.setManaged(advertencia);
        d.getDialogPane().setContent(new VBox(11,texto("Revisar recuperación","titulo-edicion"),
                new VBox(4, texto(seleccion.tipo()+" · "+EstiloRespaldos.fecha(seleccion.fecha()),"negrita"),nombre),
                datos, parrafo((advertencia ? r.advertencia() + "\n" : "") + "Se reemplazarán los datos actuales. Los movimientos posteriores dejarán de aparecer. Primero se guardará una copia para volver atrás.", "proteccion"),
                reconocer, texto("Escribí RECUPERAR para confirmar","etiqueta"), confirmar));
        var cancelar = boton(d,"Cancelar",CANCEL_CLOSE,"limpiar");
        var aplicar = boton(d,"Recuperar",OK_DONE,"peligro");
        var faltaTexto = confirmar.textProperty().isNotEqualTo("RECUPERAR");
        aplicar.disableProperty().bind(advertencia ? faltaTexto.or(reconocer.selectedProperty().not()) : faltaTexto);
        aplicar.setDefaultButton(false);
        cancelar.setDefaultButton(true);
        return d.showAndWait().map(b -> b.getButtonData()==OK_DONE).orElse(false);
    }

    static void completada(Window owner, Path previa) {
        var d = crear(owner, "Recuperación completada", 490);
        d.getDialogPane().setContent(new VBox(12,texto("Datos recuperados","titulo-edicion"),
                parrafo("Para volver al estado anterior, entrá en Respaldos y elegí la copia «Antes de recuperar».","ayuda"),
                parrafo(previa.toString(),"proteccion")));
        boton(d,"Aceptar",OK_DONE,"confirmar");
        d.showAndWait();
    }
}
