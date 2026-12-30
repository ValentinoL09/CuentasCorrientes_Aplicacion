package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import com.alvear.multigraficaalvear.servicios.RevisionPrecios;
import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

import static com.alvear.multigraficaalvear.servicios.ConsultaServicios.*;
import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
import static com.alvear.multigraficaalvear.controllers.TablaPrecios.*;
import static com.alvear.multigraficaalvear.controllers.EstiloServicios.importe;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

final class DialogoServicio {
    private final Window ventana;
    private final CatalogoServicios catalogo;
    private final List<Entrada> lista;
    private final Label aviso = parrafo("", "error-cliente");
    private Cambio resultado;

    DialogoServicio(Window ventana, CatalogoServicios catalogo, List<Entrada> lista) {
        this.ventana = ventana;
        this.catalogo = catalogo;
        this.lista = lista;
        aviso.setId("errorServicio");
        aviso.setManaged(false);
        aviso.setVisible(false);
    }

    private Dialog<ButtonType> dialogo(String titulo, double ancho) {
        return dialogo(ventana, titulo, ancho);
    }

    private Dialog<ButtonType> dialogo(Window padre, String titulo, double ancho) {
        var d = crear(padre, titulo, ancho);
        d.getDialogPane().getStylesheets().add(getClass().getResource(
                "/com/alvear/multigraficaalvear/css/servicios.css").toExternalForm());
        return d;
    }

    private interface Operacion { Cambio ejecutar() throws SQLException; }

    private boolean intentar(Dialog<ButtonType> d, Operacion tarea) {
        try {
            resultado = tarea.ejecutar();
            return true;
        } catch (IllegalArgumentException ex) {
            error(aviso, d, ex.getMessage());
        } catch (SQLException ex) {
            error(aviso, d, "No se pudo confirmar el cambio. Revisá la lista antes de repetirlo.");
        }
        ajustarAltura(d);
        return false;
    }

    Cambio editar(Entrada origen) {
        var f = origen == null ? new FichaServicio(0, "", "", null, null, null) : origen.ficha();
        FichaServicio antes = origen == null ? null : f;
        String titulo = antes == null ? "Nuevo servicio" : "Editar servicio #" + f.id();
        var d = dialogo(titulo, 666);
        var datos = new GridPane();
        datos.setHgap(18);
        datos.setVgap(15);
        for (int i = 0; i < 2; i++) {
            var col = new ColumnConstraints();
            col.setPercentWidth(50);
            datos.getColumnConstraints().add(col);
        }
        var nombre = campo(datos, 0, 0, "txtNombre", "Nombre del servicio", f.nombre(), "Ej. Lona publicitaria");
        GridPane.setColumnSpan(nombre.getParent(), 2);
        var categoria = new ComboBox<String>();
        categoria.setId("txtCategoria");
        categoria.setEditable(true);
        categoria.setMaxWidth(Double.MAX_VALUE);
        categoria.getStyleClass().add("entrada");
        categoria.getItems().setAll(categorias(lista).stream().filter(s -> !s.equals("Sin categoría")).toList());
        categoria.getEditor().setPromptText("Elegí o escribí una categoría");
        categoria.setValue(Objects.toString(f.categoria(), ""));
        categoria.getEditor().setText(categoria.getValue());
        var cat = texto("Categoría", "etiqueta");
        cat.setLabelFor(categoria);
        datos.add(new VBox(7, cat, categoria), 0, 1);
        var precio = campo(datos, 1, 1, "txtPrecioSugerido", "Precio sugerido ($)",
                f.cotizar() ? "" : Importes.formato(f.precio()), "0,00");
        FormatoUtil.aplicarFormatoImporte(precio);
        var cotizar = new CheckBox("A cotizar en cada venta");
        cotizar.setId("aCotizar");
        cotizar.setSelected(origen != null && f.cotizar());
        precio.disableProperty().bind(cotizar.selectedProperty());
        datos.add(cotizar, 1, 2);
        boolean usado = antes != null && origen.ventas() > 0;
        var selector = new SelectorIconoServicio(f.icono(), nombre, categoria.getEditor());
        var cuerpo = new VBox(14, parrafo(titulo, "titulo-edicion"), datos, selector, parrafo(usado
                ? "Ya tiene ventas. Podés editarlo, pero no eliminarlo. Las ventas conservan su nombre y precio."
                : "El precio sugerido se puede modificar al vender. Si depende del trabajo, marcá «A cotizar».", "proteccion"), aviso);
        d.getDialogPane().setContent(cuerpo);
        if (antes != null) {
            var eliminar = boton(d, "Eliminar", ButtonBar.ButtonData.LEFT, "eliminar");
            eliminar.setGraphic(trazo("quitar"));
            eliminar.setId("btnEliminar");
            eliminar.setDisable(usado);
            eliminar.addEventFilter(ActionEvent.ACTION, e -> {
                if (!confirmar(padre(eliminar), "¿Eliminar este servicio?",
                        "«" + antes.nombre() + "» se quitará del catálogo.", "Eliminar", true)
                        || !intentar(d, () -> catalogo.editar(antes, null))) e.consume();
            });
        }
        boton(d, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var guardar = boton(d, antes == null ? "Guardar servicio" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE, "confirmar");
        guardar.setId("btnGuardar");
        guardar.setGraphic(trazo("ok"));
        guardar.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                var ficha = FichaServicio.editar(antes, nombre.getText(), categoria.getEditor().getText(),
                        cotizar.isSelected(), precio.getText()).conIcono(selector.manual());
                if ((antes == null || !clave(antes.nombre()).equals(clave(ficha.nombre())))
                        && lista.stream().anyMatch(x -> clave(x.ficha().nombre()).equals(clave(ficha.nombre())))
                        && !confirmar(padre(guardar), "Ya existe un servicio con ese nombre",
                        "Podés cambiar el nombre para distinguirlo en Ventas.", "Guardar igual", false)) {
                    e.consume();
                    return;
                }
                if (!intentar(d, () -> catalogo.editar(antes, ficha))) e.consume();
            } catch (IllegalArgumentException ex) {
                e.consume();
                error(aviso, d, ex.getMessage());
            }
        });
        String n = nombre.getText(), c = categoria.getValue(), p = precio.getText();
        boolean sinPrecio = cotizar.isSelected();
        d.setOnCloseRequest(e -> {
            if (resultado == null && (d.getResult() == null || d.getResult().getButtonData().isCancelButton())
                    && (!n.equals(nombre.getText()) || !c.equals(categoria.getEditor().getText())
                    || !p.equals(precio.getText()) || sinPrecio != cotizar.isSelected()
                    || !Objects.equals(f.icono(), selector.manual()))
                    && !confirmar(padre(nombre), "¿Descartar los cambios?", "Los datos todavía no se guardaron.",
                    "Descartar", true)) e.consume();
        });
        d.setOnShown(e -> Platform.runLater(nombre::requestFocus));
        d.showAndWait();
        return resultado;
    }

    private static String total(int n) { return n + (n == 1 ? " servicio" : " servicios"); }

    Cambio revisar(RevisionPrecios revision) {
        var d = dialogo("Revisar cambios", 750);
        var volver = boton(d, "Volver", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var aplicar = boton(d, "Aplicar a " + total(revision.cantidad()), ButtonBar.ButtonData.OK_DONE, "confirmar");
        aplicar.setId("btnAplicar");
        // La cantidad puede cambiar sin que JavaFX recalcule el ancho del botón.
        ButtonBar.setButtonUniformSize(aplicar, false);
        aplicar.setPrefWidth(214);
        volver.setPrefWidth(124);
        aplicar.setDefaultButton(false);
        volver.setDefaultButton(true);
        var panel = new PanelRevisionPrecios(revision, aplicar, aviso, ventana);
        d.getDialogPane().setContent(panel);
        aplicar.addEventFilter(ActionEvent.ACTION, e -> {
            if (!intentar(d, () -> catalogo.aplicar(revision.confirmar()))) e.consume();
        });
        d.setOnShown(e -> ajustarAltura(d));
        d.showAndWait();
        return resultado;
    }

    private boolean confirmarDeshacer(Window padre, Cambio cambio) {
        var d = dialogo(padre, "Deshacer cambio", 750);
        var x = cambio.ediciones().get(0);
        var n = cambio.ediciones().size();
        String mensaje = x.antes() == null ? "Se quitará del catálogo el servicio agregado."
                : x.despues() == null ? "Se recuperará el servicio eliminado."
                : n == 1 ? "Se restaurará la ficha anterior." : "Se restaurarán juntos los " + n + " precios.";
        d.getDialogPane().setContent(new VBox(12, parrafo("¿Deshacer este cambio?", "titulo-edicion"),
                parrafo(cambio.titulo() + " · " + total(n), "ayuda"),
                desplazar(detalle(cambio, true), n == 1 ? 145 : 42 + 66.0 * n), parrafo(mensaje, "proteccion")));
        var cancelar = boton(d, "Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var aceptar = boton(d, "Deshacer", ButtonBar.ButtonData.OK_DONE, "confirmar");
        aceptar.setDefaultButton(false);
        cancelar.setDefaultButton(true);
        d.setOnShown(e -> ajustarAltura(d));
        return d.showAndWait().map(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE).orElse(false);
    }

    Cambio historial() {
        var d = dialogo("Últimos cambios", 750);
        var filas = new VBox(8);
        var scroll = desplazar(filas, catalogo.historial().size() * 81.0);
        var cuerpo = new VBox(14, parrafo("Últimos cambios", "titulo-edicion"),
                parrafo("Hasta cinco cambios por sesión. Para cada servicio, deshacé primero el más reciente.", "ayuda"));
        if (catalogo.historial().isEmpty()) cuerpo.getChildren().add(parrafo("Todavía no hay cambios.", "proteccion"));
        for (var cambio : catalogo.historial()) {
            filas.getChildren().add(filaHistorial(d, cambio, filas, scroll));
        }
        if (!filas.getChildren().isEmpty()) cuerpo.getChildren().add(scroll);
        cuerpo.getChildren().add(aviso);
        d.getDialogPane().setContent(cuerpo);
        boton(d, "Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        d.showAndWait();
        return resultado;
    }

    private VBox filaHistorial(Dialog<ButtonType> d, Cambio cambio, VBox filas, ScrollPane scroll) {
        var x = cambio.ediciones().get(0);
        boolean lote = cambio.ediciones().size() > 1;
        String nombre = lote ? total(cambio.ediciones().size()) :
                codigo(x.id()) + " · " + (x.antes() == null ? x.despues() : x.antes()).nombre();
        String detalle = cambio.titulo();
        if (!lote && x.antes() != null && x.despues() != null) {
            if (!Objects.equals(x.antes().precio(), x.despues().precio()))
                detalle += " · " + importe(x.antes()) + " → " + importe(x.despues());
            else if (!Objects.equals(x.antes().nombre(), x.despues().nombre()))
                detalle += " · " + x.despues().nombre();
            else if (!Objects.equals(x.antes().icono(), x.despues().icono()))
                detalle += " · Ícono " + IconoServicio.descripcion(x.despues().icono());
            else detalle += " · " + x.despues().grupo();
        }
        var tituloFila = texto(nombre, "negrita");
        tituloFila.setTooltip(new Tooltip(nombre));
        var subtitulo = texto(detalle, "ayuda");
        subtitulo.setTooltip(new Tooltip(detalle));
        var datos = new VBox(3, tituloFila, subtitulo);
        datos.setMinWidth(0);
        HBox.setHgrow(datos, Priority.ALWAYS);
        var deshacer = new Button("Deshacer");
        deshacer.getStyleClass().addAll("accion-venta", "accion-historial", "deshacer");
        boolean usado = x.antes() == null && lista.stream().anyMatch(s -> s.id() == x.id() && s.ventas() > 0);
        deshacer.setDisable(!catalogo.reversible(cambio) || usado);
        if (usado) datos.getChildren().add(texto("Tiene ventas asociadas.", "ayuda"));
        else if (deshacer.isDisabled()) datos.getChildren().add(texto("Hay un cambio posterior en ese servicio.", "ayuda"));
        deshacer.setOnAction(e -> {
            if (!confirmarDeshacer(padre(deshacer), cambio)) return;
            if (intentar(d, () -> { catalogo.deshacer(cambio); return cambio; })) d.close();
        });
        var ver = new Button("Ver detalle");
        ver.getStyleClass().addAll("accion-venta", "accion-historial", "ver-detalle");
        ver.setAccessibleText("Ver detalle de " + nombre + " · " + cambio.titulo());
        var fila = new HBox(12, datos, ver, deshacer);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().add("revision");
        var bloque = new VBox(9, fila);
        bloque.setMinWidth(0);
        ver.setOnAction(e -> {
            if (bloque.getChildren().size() == 1) {
                bloque.getChildren().add(TablaPrecios.detalle(cambio, false));
                ver.setText("Ocultar detalle");
                scroll.setPrefViewportHeight(245);
                ajustarAltura(d);
                Platform.runLater(() -> {
                    double rango = filas.getHeight() - scroll.getViewportBounds().getHeight();
                    if (rango > 0) scroll.setVvalue(Math.min(1, bloque.getLayoutY() / rango));
                });
            } else {
                bloque.getChildren().remove(1);
                ver.setText("Ver detalle");
            }
            ver.setAccessibleText(ver.getText() + " de " + nombre + " · " + cambio.titulo());
        });
        return bloque;
    }
}
