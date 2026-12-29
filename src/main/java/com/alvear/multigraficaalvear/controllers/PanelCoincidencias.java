package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.clientes.DetectorDuplicados.Coincidencia;
import com.alvear.multigraficaalvear.clientes.DetectorDuplicados.Motivo;
import com.alvear.multigraficaalvear.models.FichaCliente;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.stream.Collectors;

import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;

/** Vista previa de solo lectura. El formulario original permanece abierto detrás. */
final class PanelCoincidencias extends VBox {
    private static final int ALTO_FILA = 54;
    private final Label titulo = texto("", "negrita");
    private final Label ayuda = texto("", "ayuda");
    private final ListView<Coincidencia> filas = new ListView<>();
    private List<Coincidencia> actuales = List.of();

    PanelCoincidencias() {
        setId("coincidenciasCliente");
        getStyleClass().add("coincidencias");
        var cabecera = new VBox(2, titulo, ayuda);
        cabecera.getStyleClass().add("cabecera");
        filas.setFixedCellSize(ALTO_FILA);
        filas.setCellFactory(v -> new ListCell<>() {
            { setPrefWidth(0); }
            @Override protected void updateItem(Coincidencia c, boolean vacia) {
                super.updateItem(c, vacia);
                setGraphic(vacia || c == null ? null : fila(c));
            }
        });
        getChildren().addAll(cabecera, filas);
        setManaged(false);
        setVisible(false);
    }

    boolean actualizar(List<Coincidencia> resultado) {
        if (resultado.equals(actuales)) return false;
        actuales = resultado;
        setManaged(!resultado.isEmpty());
        setVisible(isManaged());
        if (resultado.isEmpty()) {
            filas.getItems().clear();
            return true;
        }
        boolean bloqueo = resultado.get(0).bloquea();
        pseudoClassStateChanged(PseudoClass.getPseudoClass("bloqueo"), bloqueo);
        var visibles = bloqueo ? resultado.stream().filter(Coincidencia::bloquea).toList() : resultado;
        titulo.setText(bloqueo ? "Este CUIT ya está registrado" : visibles.size() == 1
                ? "Hay una ficha que coincide" : "Hay " + visibles.size() + " fichas que coinciden");
        ayuda.setText(bloqueo ? "Revisá la ficha existente o corregí el CUIT para continuar."
                : "Compará los datos antes de guardar.");
        filas.getItems().setAll(visibles);
        filas.setPrefHeight(ALTO_FILA * Math.min(2, visibles.size()));
        filas.scrollTo(0);
        return true;
    }

    private static String motivo(Motivo motivo) {
        return switch (motivo) {
            case CUIT -> "CUIT";
            case NOMBRE -> "nombre";
            case TELEFONO -> "teléfono";
            case CORREO -> "correo";
        };
    }

    private HBox fila(Coincidencia coincidencia) {
        var ficha = coincidencia.ficha();
        String motivos = coincidencia.motivos().stream().sorted().map(PanelCoincidencias::motivo)
                .collect(Collectors.joining(", "));
        String numero = "#" + String.format("%03d", ficha.id());
        String telefono = dato(ficha.telefono(), dato(ficha.alternativo(), "Sin teléfono"));
        if (!dato(ficha.telefono(), "").isEmpty() && !dato(ficha.alternativo(), "").isEmpty())
            telefono += "  /  " + ficha.alternativo();
        var iniciales = EstiloVentas.avatarCliente(ficha.nombre(), ficha.id());
        var nombre = texto(ficha.nombre(), "negrita");
        nombre.setMinWidth(0);
        nombre.setTooltip(new Tooltip(ficha.nombre()));
        var referencia = texto(numero + "  ·  " + motivos, "ayuda");
        referencia.setMinWidth(Region.USE_PREF_SIZE);
        var linea = new HBox(8, nombre, referencia);
        linea.setAlignment(Pos.CENTER_LEFT);
        var contacto = texto(dato(ficha.encargado(), "Sin encargado") + "  ·  " + telefono, "ayuda");
        var datos = new VBox(2, linea, contacto);
        datos.setAlignment(Pos.CENTER_LEFT);
        datos.setMinWidth(0);
        HBox.setHgrow(datos, Priority.ALWAYS);
        var ver = new Button("Ver ficha", EstiloClientes.icono("flecha"));
        ver.setContentDisplay(ContentDisplay.RIGHT);
        ver.setMinWidth(Region.USE_PREF_SIZE);
        ver.getStyleClass().add("ver-coincidencia");
        ver.setAccessibleText("Ver ficha " + numero + " de " + ficha.nombre());
        ver.setOnAction(e -> mostrar(ficha, numero));
        var fila = new HBox(10, iniciales, datos, ver);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private static String dato(String valor, String sustituto) {
        return valor == null || valor.isBlank() ? sustituto : valor;
    }

    private void mostrar(FichaCliente ficha, String numero) {
        var d = crear(padre(this), "Ficha de cliente " + numero, 524);
        var cuerpo = new VBox(12, parrafo(ficha.nombre() + " · " + numero, "titulo-edicion"),
                parrafo("Ficha existente · Solo lectura", "ayuda"));
        var datos = new GridPane();
        datos.setHgap(16);
        datos.setVgap(12);
        for (int i = 0; i < 2; i++) {
            var col = new ColumnConstraints();
            col.setPercentWidth(50);
            datos.getColumnConstraints().add(col);
        }
        datos.add(detalle("Encargado", ficha.encargado()), 0, 0);
        datos.add(detalle("Teléfono", ficha.telefono()), 1, 0);
        datos.add(detalle("CUIT", ficha.cuit()), 0, 1);
        datos.add(detalle("Teléfono alternativo", ficha.alternativo()), 1, 1);
        datos.add(detalle("Correo electrónico", ficha.correo()), 0, 2, 2, 1);
        datos.getStyleClass().add("datos-coincidencia");
        cuerpo.getChildren().add(datos);
        d.getDialogPane().setContent(conDesplazamiento(cuerpo, padre(this)));
        boton(d, "Volver al formulario", ButtonBar.ButtonData.CANCEL_CLOSE, "confirmar");
        d.showAndWait();
    }

    private static VBox detalle(String titulo, String valor) {
        return new VBox(3, texto(titulo, "ayuda"), parrafo(dato(valor, "Sin cargar"), "negrita"));
    }
}
