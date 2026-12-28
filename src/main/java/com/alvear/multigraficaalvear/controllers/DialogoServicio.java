package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ServicioDAO.*;
import com.alvear.multigraficaalvear.models.FichaServicio;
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

import static com.alvear.multigraficaalvear.controllers.CatalogoServicios.*;
import static com.alvear.multigraficaalvear.controllers.Dialogos.*;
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
        var d = crear(ventana, titulo, ancho);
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
            error(aviso, d, "No se guardó el cambio. Revisá el acceso a la base de datos.");
        }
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

    private static ScrollPane desplazar(VBox filas, double altura) {
        var scroll = new ScrollPane(filas);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(Math.min(altura, 250));
        scroll.getStyleClass().add("filas-servicios");
        return scroll;
    }

    private static HBox precios(String nombre, String anterior, String nuevo) {
        var titulo = texto(nombre, "negrita");
        titulo.setMinWidth(0);
        titulo.setTooltip(new Tooltip(nombre));
        titulo.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        var valor = texto(anterior, "ayuda");
        var finalizado = texto(nuevo, "resaltado");
        for (var l : List.of(valor, finalizado)) {
            l.setAlignment(Pos.CENTER_RIGHT);
            l.setMinWidth(155);
            l.setTooltip(new Tooltip(l.getText()));
        }
        var fila = new HBox(10, titulo, valor, finalizado);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setMinHeight(39);
        fila.getStyleClass().add("fila-precio");
        return fila;
    }

    Cambio revisar(Cambio cambio) {
        int n = cambio.ediciones().size();
        var d = dialogo("Revisar cambios", 680);
        var filas = new VBox(precios("Servicio", "Precio actual", "Precio nuevo"));
        filas.setId("revisionPrecios");
        for (var x : cambio.ediciones()) filas.getChildren().add(
                precios(x.antes().nombre(), importe(x.antes()), importe(x.despues())));
        d.getDialogPane().setContent(new VBox(13, parrafo("Revisar cambios", "titulo-edicion"),
                parrafo(cambio.titulo() + " · " + total(n), "ayuda"), desplazar(filas, 40 * (n + 1)),
                parrafo("Se ajustan solo los servicios de esta lista, incluidos los que ocultaste con el filtro. " +
                        "Podés deshacer el lote desde Últimos cambios.", "proteccion"), aviso));
        var volver = boton(d, "Volver", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        var aplicar = boton(d, "Aplicar a " + total(n), ButtonBar.ButtonData.OK_DONE, "confirmar");
        aplicar.setId("btnAplicar");
        aplicar.setDefaultButton(false);
        volver.setDefaultButton(true);
        aplicar.addEventFilter(ActionEvent.ACTION, e -> {
            if (!intentar(d, () -> catalogo.aplicar(cambio))) e.consume();
        });
        d.showAndWait();
        return resultado;
    }

    Cambio historial() {
        var d = dialogo("Últimos cambios", 590);
        var filas = new VBox(8);
        var cuerpo = new VBox(14, parrafo("Últimos cambios", "titulo-edicion"),
                parrafo("Hasta cinco cambios por sesión. Para cada servicio, deshacé primero el más reciente.", "ayuda"));
        if (catalogo.historial().isEmpty()) cuerpo.getChildren().add(parrafo("Todavía no hay cambios.", "proteccion"));
        for (var cambio : catalogo.historial()) {
            var x = cambio.ediciones().get(0);
            boolean lote = cambio.ediciones().size() > 1;
            String nombre = lote ? total(cambio.ediciones().size()) :
                    (x.antes() == null ? x.despues() : x.antes()).nombre();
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
            var datos = new VBox(3, texto(nombre, "negrita"), texto(detalle, "ayuda"));
            datos.setMinWidth(0);
            HBox.setHgrow(datos, Priority.ALWAYS);
            var b = new Button("Deshacer");
            b.getStyleClass().addAll("accion-venta", "deshacer");
            b.setMinWidth(Region.USE_PREF_SIZE);
            boolean usado = x.antes() == null && lista.stream().anyMatch(s -> s.id() == x.id() && s.ventas() > 0);
            b.setDisable(!catalogo.reversible(cambio) || usado);
            if (usado) datos.getChildren().add(texto("Tiene ventas asociadas.", "ayuda"));
            b.setOnAction(e -> {
                if (!confirmar(padre(b), "¿Deshacer este cambio?", cambio.titulo() + " · " + nombre +
                        (x.antes() == null ? ". Se quitará el servicio agregado." : ". Se recuperarán los datos anteriores."),
                        "Deshacer", false)) return;
                if (intentar(d, () -> { catalogo.deshacer(cambio); return cambio; })) d.close();
            });
            var fila = new HBox(12, datos, b);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("revision");
            filas.getChildren().add(fila);
        }
        if (!filas.getChildren().isEmpty()) cuerpo.getChildren().add(desplazar(filas, filas.getChildren().size() * 72));
        cuerpo.getChildren().add(aviso);
        d.getDialogPane().setContent(cuerpo);
        boton(d, "Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE, "limpiar");
        d.showAndWait();
        return resultado;
    }
}
