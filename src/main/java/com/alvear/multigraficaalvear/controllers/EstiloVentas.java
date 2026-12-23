package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.*;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import java.util.Locale;
import java.util.function.Function;
import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;

final class EstiloVentas {
    private EstiloVentas() {}
    static String css() {
        return EstiloVentas.class.getResource("/com/alvear/multigraficaalvear/css/ventas.css").toExternalForm();
    }

    static SVGPath trazo(String tipo) {
        var svg = new SVGPath();
        svg.setContent(switch(tipo) {
            case "mas" -> "M2 8H14 M8 2V14";
            case "menos" -> "M2 8H14";
            case "abajo" -> "M2 5L8 11L14 5";
            case "buscar" -> "M12 7A5.5 5.5 0 1 1 1 7A5.5 5.5 0 1 1 12 7 M11 11L16 16";
            case "editar" -> "M1 15L2 11L12 1Q13 0 14 1L15 2Q16 3 15 4L5 14Z M10 3L13 6";
            case "quitar" -> "M1 4H15 M5 4V1H11V4 M3 4L4 15H12L13 4 M6.5 7V12 M9.5 7V12";
            case "limpiar" -> "M3 14L1 12L11 2L16 7L9 14H3 M5 8L10 13 M9 14H16";
            case "ok" -> "M1 8L6 13L15 3";
            case "historial" -> "M1 2V7H6 M1 7A7 7 0 1 1 2 12 M8 4V8L11 10";
            case "etiqueta" -> "M1 1H8L16 9L9 16L1 8Z M6 5A1 1 0 1 1 4 5A1 1 0 1 1 6 5";
            case "vinilo" -> "M16 8A7.5 7.5 0 1 0 8 16Q13 16 16 8L10 8Q8 8 8 10V16";
            case "vidrio" -> "M1 15V2H16V15H1 M8.5 2V15 M3 8L6 5 M11 10L14 7";
            case "cartel" -> "M1 2H17V12H1Z M6 16H12 M9 12V16 M5 5H13 M5 8H10";
            default -> "M1 2H17V15H1Z M1 13L6 8L10 12L13 9L17 13 M12 6H13";
        });
        svg.getStyleClass().add("trazo");
        return svg;
    }

    static Button botonIcono(String texto, String icono) {
        Button b = new Button("", trazo(icono));
        b.getStyleClass().add("boton-icono");
        b.setAccessibleText(texto);
        b.setTooltip(new Tooltip(texto));
        return b;
    }

    static Label texto(String s, String estilo) {
        Label l = new Label(s);
        l.getStyleClass().add(estilo);
        if (estilo.equals("precio-lista")) l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    static Node iniciales(Cliente c) {
        String[] partes = c.getNombreEmpresa().strip().split("\\s+");
        String a = partes[0];
        String b = partes.length>1 ? partes[partes.length-1] : "";
        String letras = a.substring(0, Math.min(1, a.length())) + b.substring(0, Math.min(1, b.length()));
        var icono = texto(letras.toUpperCase(Locale.ROOT), "iniciales");
        icono.getStyleClass().add("tono" + Math.floorMod(c.getId()+3,6));
        return icono;
    }

    static Node dibujo(String nombre, String categoria) {
        String s = SelectorVenta.normal(nombre + " " + categoria);
        int tipo = s.contains("vidriera") ? 1 : s.contains("etiqueta") ? 2 :
                s.contains("cartel ") && !s.contains("lona") ? 3 :
                s.contains("calcoman") || s.contains("vinilo") ? 4 : 0;
        String[] iconos = {"imagen","vidrio","etiqueta","cartel","vinilo"};
        var caja = new StackPane(trazo(iconos[tipo]));
        caja.getStyleClass().addAll("dibujo","tono" + tipo);
        return caja;
    }

    static HBox descripcion(Node icono, String nombre, String categoria) {
        var titulo = texto(nombre,"negrita");
        var detalle = texto(categoria,"secundario");
        detalle.setManaged(categoria!=null && !categoria.isBlank());
        detalle.setVisible(detalle.isManaged());
        var datos = new VBox(2,titulo,detalle);
        datos.setMinWidth(36);
        datos.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(datos,Priority.ALWAYS);
        var fila = new HBox(11,icono,datos);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setMaxWidth(Double.MAX_VALUE);
        return fila;
    }

    static Node servicio(Servicio s) {
        var fila = descripcion(dibujo(s.getNombre(), s.getCategoria()),s.getNombre(),s.getCategoria());
        fila.getChildren().add(texto(dinero(Importes.centavos(s.getPrecioSugerido())),"precio-lista"));
        return fila;
    }

    static Node cliente(Cliente c, Long saldo) {
        var fila = descripcion(iniciales(c),c.getNombreEmpresa(),"Cliente #" + String.format("%03d",c.getId()));
        var estado = texto(saldo==null?"Sin datos":saldo==0?"Al día":dinero(saldo),"precio-lista");
        if (saldo!=null) estado.getStyleClass().add(saldo==0?"verde":"naranja");
        fila.getChildren().add(estado);
        return fila;
    }

    static void estado(Label l, long total, long pago) {
        l.setMinWidth(Region.USE_PREF_SIZE);
        boolean invalido = pago<0 || pago>total;
        boolean saldada = total>0 && pago==total;
        l.setText(invalido?"Revisar monto":total==0?"Sin artículos":saldada?"Saldada":pago>0?"Pago parcial":"Sin pagos");
        l.getStyleClass().setAll("label","insignia",invalido?"invalido":saldada?"saldada":pago>0?"parcial":"sin-pagos");
    }

    static <T> TableColumn<T,T> columna(TableView<T> tabla, String titulo, double ancho, String clase,
                                        Function<T,Node> contenido) {
        var c = new TableColumn<T,T>(titulo);
        c.setSortable(false);
        c.setReorderable(false);
        c.setPrefWidth(ancho);
        c.getStyleClass().add(clase);
        c.setCellValueFactory(v -> new ReadOnlyObjectWrapper<>(v.getValue()));
        c.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(T fila, boolean vacia) {
                super.updateItem(fila,vacia);
                setGraphic(vacia||fila==null ? null : contenido.apply(fila));
            }
        });
        tabla.getColumns().add(c);
        return c;
    }

    static <T> void ajustar(TableView<T> t, double... pesos) {
        // Dejar margen para la barra vertical cuando el carrito crezca.
        for(int i=0; i<pesos.length; i++) {
            var c=t.getColumns().get(i);
            c.setResizable(false);
            c.prefWidthProperty().bind(t.widthProperty().subtract(17).multiply(pesos[i]));
        }
    }
}
