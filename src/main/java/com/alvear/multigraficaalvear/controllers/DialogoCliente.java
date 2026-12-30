package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.clientes.DetectorDuplicados;
import com.alvear.multigraficaalvear.clientes.HistorialClientes.Cambio;
import com.alvear.multigraficaalvear.clientes.ServicioClientes;
import com.alvear.multigraficaalvear.models.FichaCliente;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.sql.SQLException;
import java.util.List;
import java.util.function.Supplier;

import static com.alvear.multigraficaalvear.clientes.ConsultaClientes.*;
import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class DialogoCliente {
    private final ServicioClientes directorio;
    private final List<Entrada> lista;
    private final Window ventana;
    private Cambio resultado;

    DialogoCliente(Window ventana, ServicioClientes directorio, List<Entrada> lista) {
        this.ventana = ventana;
        this.directorio = directorio;
        this.lista = lista;
    }

    Cambio editar(Entrada entrada) {
        boolean alta = entrada == null;
        FichaCliente antes = alta ? null : entrada.ficha();
        var f = alta ? new FichaCliente(0, "", "", "", "", "", "") : antes;
        String titulo = alta ? "Nuevo cliente" : "Editar ficha #" + f.id();
        var d = crear(ventana, titulo, 660);
        var datos = new GridPane();
        datos.setHgap(17);
        datos.setVgap(15);
        for (int i = 0; i < 2; i++) {
            var col = new ColumnConstraints();
            col.setPercentWidth(50);
            datos.getColumnConstraints().add(col);
        }
        var nombre = campo(datos, 0, 0, "txtNombreEmpresa", "Empresa o nombre *", f.nombre(), "Ej. Taller Sur");
        var encargado = campo(datos, 1, 0, "txtEncargado", "Encargado", f.encargado(), "Nombre y apellido");
        var telefono = campo(datos, 0, 1, "txtTelefono", "Teléfono", f.telefono(), "Número principal");
        var otro = campo(datos, 1, 1, "txtTelefonoAlternativo", "Teléfono alternativo", f.alternativo(), "Otro número de contacto");
        var cuit = campo(datos, 0, 2, "txtCuit", "CUIT", f.cuit(), "00-00000000-0");
        var correo = campo(datos, 1, 2, "txtCorreo", "Correo electrónico", f.correo(), "nombre@empresa.com");
        var campos = List.of(nombre, encargado, telefono, otro, cuit, correo);
        var inicio = campos.stream().map(TextField::getText).toList();
        var aviso = parrafo("", "error-cliente");
        aviso.setId("errorCliente");
        aviso.setManaged(false);
        aviso.setVisible(false);
        var cuerpo = new VBox(16, new VBox(7, parrafo(titulo, "titulo-edicion"),
                parrafo("Solo el nombre es obligatorio.", "ayuda")), datos);
        if (!alta) {
            var eliminar = boton(d, "Eliminar", ButtonBar.ButtonData.LEFT, "eliminar");
            eliminar.setId("btnEliminar");
            eliminar.setGraphic(trazo("quitar"));
            if (!entrada.cuenta().ventas().isEmpty()) {
                eliminar.setDisable(true);
                cuerpo.getChildren().add(parrafo("Tiene ventas asociadas. Podés editar la ficha, pero no eliminarla.", "proteccion"));
            }
            eliminar.addEventFilter(ActionEvent.ACTION, e -> {
                if (!confirmar(padre(eliminar), "¿Eliminar a " + f.nombre() + "?",
                        "Se quitará la ficha #" + f.id() + ". Podés recuperarla desde Últimos cambios.", "Eliminar", true)
                        || !guardar(antes, null, d, aviso)) e.consume();
            });
        }
        var coincidencias = new PanelCoincidencias();
        cuerpo.getChildren().addAll(coincidencias, aviso);
        d.getDialogPane().setContent(conDesplazamiento(cuerpo, ventana));
        boton(d, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var guardar = boton(d, alta ? "Guardar cliente" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE, "confirmar");
        guardar.setId("btnGuardar");
        guardar.setGraphic(trazo("ok"));
        ButtonBar.setButtonUniformSize(guardar, false);
        Supplier<FichaCliente> ficha = () -> new FichaCliente(f.id(), nombre.getText(), encargado.getText(),
                telefono.getText(), otro.getText(), cuit.getText(), correo.getText());
        var detector = new DetectorDuplicados(lista.stream().map(Entrada::ficha).toList());
        Runnable revisar = () -> {
            boolean corregido = aviso.isVisible();
            aviso.setVisible(false);
            aviso.setManaged(false);
            var resultado = detector.buscar(ficha.get());
            boolean bloqueo = !resultado.isEmpty() && resultado.get(0).bloquea();
            guardar.setDisable(bloqueo);
            guardar.setDefaultButton(resultado.isEmpty());
            guardar.setText(!alta ? "Guardar cambios" : resultado.isEmpty() || bloqueo
                    ? "Guardar cliente" : "Guardar como otro cliente");
            if (coincidencias.actualizar(resultado) || corregido) ajustarAltura(d);
        };
        for (var campo : campos) {
            campo.textProperty().addListener((o, a, b) -> revisar.run());
            campo.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                // Con coincidencias se requiere una acción explícita en el botón.
                if (e.getCode() == KeyCode.ENTER && coincidencias.isVisible()) {
                    e.consume();
                    if (!guardar.isDisabled()) guardar.requestFocus();
                }
            });
        }
        guardar.addEventFilter(ActionEvent.ACTION, e -> {
            if (guardar.isDisabled() || !guardar(antes, ficha.get(), d, aviso)) e.consume();
        });
        d.setOnCloseRequest(e -> {
            if (resultado == null && (d.getResult() == null || d.getResult().getButtonData().isCancelButton())
                    && !inicio.equals(campos.stream().map(TextField::getText).toList())
                    && !confirmar(padre(nombre), "¿Descartar los cambios?",
                        "Los datos que escribiste todavía no se guardaron.", "Descartar", true)) e.consume();
        });
        revisar.run();
        d.setOnShown(e -> Platform.runLater(nombre::requestFocus));
        d.showAndWait();
        return resultado;
    }

    private boolean guardar(FichaCliente antes, FichaCliente despues, Dialog<?> d, Label aviso) {
        try {
            resultado = directorio.guardar(antes, despues);
            return true;
        } catch (IllegalArgumentException ex) {
            error(aviso, d, ex.getMessage());
        } catch (SQLException ex) {
            error(aviso, d, "No se pudo confirmar el cambio. Revisá la lista antes de repetirlo.");
        }
        ajustarAltura(d);
        if (d.getDialogPane().getContent() instanceof ScrollPane scroll) scroll.setVvalue(scroll.getVmax());
        return false;
    }

    private static String accion(Cambio cambio) {
        return cambio.antes() == null ? "Alta" : cambio.despues() == null ? "Eliminación" : "Edición";
    }

    private static String descripcion(Cambio cambio) {
        if (cambio.antes() == null) return "Se quitará el cliente que agregaste.";
        if (cambio.despues() == null) return "Se recuperará la ficha eliminada con su número original.";
        return "Se recuperarán los datos anteriores de la ficha.";
    }

    Cambio historial() {
        var d = crear(ventana, "Últimos cambios", 556);
        var cuerpo = new VBox(14, parrafo("Últimos cambios", "titulo-edicion"),
                parrafo("Hasta cinco cambios por sesión. Para cada cliente, deshacé primero el más reciente.", "ayuda"));
        var aviso = parrafo("", "error-cliente");
        aviso.setVisible(false);
        aviso.setManaged(false);
        if (directorio.cambios().isEmpty()) cuerpo.getChildren().add(parrafo("Todavía no hay cambios.", "proteccion"));
        for (var cambio : directorio.cambios()) {
            var datos = new VBox(3, parrafo(cambio.cliente().nombre(), "negrita"),
                    parrafo(accion(cambio) + " · #" + cambio.id(), "ayuda"));
            HBox.setHgrow(datos, Priority.ALWAYS);
            datos.setMinWidth(0);
            var deshacer = new Button("Deshacer");
            deshacer.getStyleClass().addAll("accion-venta", "deshacer");
            deshacer.setMinWidth(Region.USE_PREF_SIZE);
            boolean conVentas = cambio.antes() == null && lista.stream().anyMatch(c ->
                    c.id() == cambio.id() && !c.cuenta().ventas().isEmpty());
            deshacer.setDisable(!directorio.esUltimo(cambio) || conVentas);
            if (conVentas) datos.getChildren().add(parrafo("Tiene ventas asociadas.", "ayuda"));
            deshacer.setOnAction(e -> {
                if (!confirmar(padre(deshacer), "¿Deshacer el cambio en " + cambio.cliente().nombre() + "?",
                        descripcion(cambio), "Deshacer", false)) return;
                try {
                    directorio.deshacer(cambio);
                    resultado = cambio;
                    d.close();
                } catch (IllegalArgumentException ex) {
                    error(aviso, d, ex.getMessage());
                } catch (SQLException ex) {
                    error(aviso, d, "No se pudo confirmar el cambio. Revisá la lista antes de repetirlo.");
                }
            });
            var fila = new HBox(12, datos, deshacer);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("revision");
            cuerpo.getChildren().add(fila);
        }
        cuerpo.getChildren().add(aviso);
        d.getDialogPane().setContent(cuerpo);
        boton(d, "Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        d.showAndWait();
        return resultado;
    }
}
