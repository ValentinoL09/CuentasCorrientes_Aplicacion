package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.FichaCliente;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

import static com.alvear.multigraficaalvear.controllers.DirectorioClientes.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;
import static com.alvear.multigraficaalvear.controllers.SelectorVenta.normal;

final class DialogoCliente {
    private final DirectorioClientes directorio;
    private final List<Entrada> lista;
    private final Window ventana;
    private Cambio resultado;

    DialogoCliente(Window ventana, DirectorioClientes directorio, List<Entrada> lista) {
        this.ventana = ventana;
        this.directorio = directorio;
        this.lista = lista;
    }

    private static Dialog<ButtonType> crear(Window ventana, String titulo, double ancho) {
        var d = new Dialog<ButtonType>();
        d.initOwner(ventana);
        d.setTitle(titulo);
        var panel = d.getDialogPane();
        panel.getStylesheets().addAll(css(), EstiloClientes.cssClientes());
        panel.getStyleClass().addAll("dialogo-venta", "dialogo-cliente");
        panel.setPrefWidth(ancho);
        return d;
    }

    private static Button boton(Dialog<ButtonType> d, String texto, ButtonBar.ButtonData rol, String estilo) {
        var tipo = new ButtonType(texto, rol);
        var panel = d.getDialogPane();
        panel.getButtonTypes().add(tipo);
        var b = (Button) panel.lookupButton(tipo);
        b.getStyleClass().addAll("accion-venta", estilo);
        return b;
    }

    private static Label parrafo(String contenido, String estilo) {
        var l = EstiloVentas.texto(contenido, estilo);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    private static boolean confirmar(Window padre, String titulo, String mensaje, String accion, boolean riesgo) {
        var dialogo = crear(padre, titulo, 456);
        dialogo.getDialogPane().setContent(new VBox(11, parrafo(titulo, "subtitulo"), parrafo(mensaje, "ayuda")));
        var cancelar = boton(dialogo, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var aceptar = boton(dialogo, accion, ButtonBar.ButtonData.OK_DONE, riesgo ? "peligro" : "confirmar");
        aceptar.setDefaultButton(false);
        cancelar.setDefaultButton(true);
        return dialogo.showAndWait().map(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).orElse(false);
    }

    private static TextField campo(GridPane rejilla, int x, int y, String id, String nombre, String valor, String ejemplo) {
        var campo = new TextField(Objects.toString(valor, ""));
        campo.setId(id);
        campo.setPromptText(ejemplo);
        campo.setAccessibleText(nombre);
        campo.getStyleClass().add("entrada");
        var etiqueta = EstiloVentas.texto(nombre, "etiqueta");
        etiqueta.setLabelFor(campo);
        rejilla.add(new VBox(7, etiqueta, campo), x, y);
        return campo;
    }

    private static void error(Label aviso, Dialog<?> d, String mensaje) {
        aviso.setText(mensaje);
        aviso.setVisible(true);
        aviso.setManaged(true);
        d.getDialogPane().getScene().getWindow().sizeToScene();
    }

    private static Window padre(Node n) { return n.getScene().getWindow(); }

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
        cuerpo.getChildren().add(aviso);
        d.getDialogPane().setContent(cuerpo);
        boton(d, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var guardar = boton(d, alta ? "Guardar cliente" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE, "confirmar");
        guardar.setId("btnGuardar");
        guardar.setGraphic(trazo("ok"));
        guardar.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                var nueva = new FichaCliente(f.id(), nombre.getText(), encargado.getText(), telefono.getText(),
                        otro.getText(), cuit.getText(), correo.getText()).validar(antes);
                var duplicado = lista.stream().filter(c -> c.id() != f.id() &&
                        normal(c.ficha().nombre()).equals(normal(nueva.nombre()))).findFirst();
                if (duplicado.isPresent() && !normal(f.nombre()).equals(normal(nueva.nombre())) &&
                        !confirmar(padre(guardar), "Ya hay un cliente con ese nombre",
                                nueva.nombre() + " (#" + duplicado.get().id() + ") ya figura en la lista. Si es otro cliente, podés continuar.",
                                "Continuar", false)) {
                    e.consume();
                    return;
                }
                if (!guardar(antes, nueva, d, aviso)) e.consume();
            } catch (IllegalArgumentException ex) {
                e.consume();
                error(aviso, d, ex.getMessage());
            }
        });
        d.setOnCloseRequest(e -> {
            if (resultado == null && (d.getResult() == null || d.getResult().getButtonData().isCancelButton())
                    && !inicio.equals(campos.stream().map(TextField::getText).toList())
                    && !confirmar(padre(nombre), "¿Descartar los cambios?",
                        "Los datos que escribiste todavía no se guardaron.", "Descartar", true)) e.consume();
        });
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
            error(aviso, d, "No se pudo guardar. Revisá el acceso a la base de datos.");
        }
        return false;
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
                    parrafo(cambio.accion() + " · #" + cambio.id(), "ayuda"));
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
                        cambio.descripcion(), "Deshacer", false)) return;
                try {
                    directorio.deshacer(cambio);
                    resultado = cambio;
                    d.close();
                } catch (IllegalArgumentException ex) {
                    error(aviso, d, ex.getMessage());
                } catch (SQLException ex) {
                    error(aviso, d, "No se pudo deshacer el cambio. Revisá el acceso a la base.");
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
