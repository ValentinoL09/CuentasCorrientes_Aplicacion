package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import java.nio.file.Path;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;

final class EstiloRespaldos {
    private EstiloRespaldos() {}

    static String fecha(Instant instante) {
        var f = instante.atZone(ZoneId.systemDefault());
        var hoy = LocalDate.now();
        var dia = f.toLocalDate();
        String s = dia.equals(hoy) ? "Hoy" : dia.equals(hoy.minusDays(1)) ? "Ayer" :
                f.format(DateTimeFormatter.ofPattern(dia.getYear() == hoy.getYear() ? "d MMM" : "dd/MM/yy",
                        Locale.forLanguageTag("es-AR")));
        return s + " · " + f.format(DateTimeFormatter.ofPattern("HH:mm")) + " h";
    }

    static SVGPath icono(String nombre) {
        SVGPath svg = new SVGPath();
        svg.setContent(switch (nombre) {
            case "abrir" -> "M1 5V2H7L9 4H16V7 M1 6H18L15 15H1Z";
            case "ajustes" -> "M1 4H4 M8 4H17 M1 13H10 M14 13H17 M4 4A2 2 0 1 0 8 4A2 2 0 1 0 4 4 M10 13A2 2 0 1 0 14 13A2 2 0 1 0 10 13";
            case "guardar" -> "M2 10V16H16V10 M9 12V1 M4 6L9 1L14 6";
            case "escudo" -> "M9 1Q5 4 1 4V8Q1 15 9 18Q17 15 17 8V4Q13 4 9 1Z M5 9L8 12L13 7";
            case "pc" -> "M1 2H18V13H1Z M9.5 13V16 M5 16H14";
            case "usb" -> "M5 7V1H13V7 M3 7H15V14Q15 18 9 18Q3 18 3 14Z M8 4H10 M8 14H10";
            case "ok" -> "M1 8A7 7 0 1 0 15 8A7 7 0 1 0 1 8 M5 8L7 10L11 6";
            case "aviso" -> "M1 8A7 7 0 1 0 15 8A7 7 0 1 0 1 8 M8 4V8M8 11V11.3";
            case "siguiente" -> "M1 1L6 6L1 11";
            case "manual" -> "M2 10V16H16V10 M9 1V12 M4 7L9 12L14 7";
            default -> "M1 9A8 8 0 1 0 17 9A8 8 0 1 0 1 9 M9 4V9L12 11";
        });
        svg.getStyleClass().addAll("trazo", "svg-" + nombre);
        return svg;
    }

    static <T> void selector(ComboBox<T> combo) {
        EstiloServicios.selector(combo, true);
        combo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(T dato, boolean vacia) {
                super.updateItem(dato, vacia);
                setText(vacia || dato == null ? "" : dato.toString());
            }
        });
        var skin = (ComboBoxListViewSkin<?>) combo.getSkin();
        var popup = (ListView<?>) skin.getPopupContent();
        popup.setMinWidth(190);
    }

    static Node baldosa(String nombre, String color) {
        var n = new StackPane(icono(nombre));
        n.getStyleClass().addAll("baldosa", color);
        return n;
    }

    static VBox doble(String titulo, String detalle) {
        var texto = new VBox(4, texto(titulo, "negrita"), texto(detalle, "secundario"));
        texto.setMinWidth(0);
        texto.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texto, Priority.ALWAYS);
        return texto;
    }

    static ListCell<Copia> celda(java.util.function.Supplier<Panel> historial) {
        return new ListCell<>() {
            @Override protected void updateItem(Copia c, boolean vacia) {
                super.updateItem(c, vacia);
                setGraphic(null);
                setAccessibleText(null);
                if (vacia || c == null) return;
                var dibujo = switch (c.tipo()) {
                    case AUTOMATICA -> baldosa("reloj", "lila");
                    case MANUAL -> baldosa("manual", "azul");
                    case ACTUALIZACION -> baldosa("manual", "verde");
                    case PREVIA -> baldosa("escudo", "azul");
                    case IMPORTADA -> baldosa("abrir", "lila");
                };
                var panel = historial.get();
                boolean sana = c.error().isEmpty() && !panel.bloqueada(c) && !panel.advertencia(c);
                String detalle = c.tipo() + (panel.advertencia(c) ? " · Advertencia" : !sana ? " · Revisar" : panel.protegida(c) ? " · Protegida" : c.tipo()==Tipo.IMPORTADA ? "" :
                        c.pendiente() ? " · Pendiente" : c.enviada() ? " · PC y pendrive" : c.tipo()==Tipo.MANUAL ? " · Un archivo" : " · Solo PC");
                var fila = new HBox(12, dibujo, doble(fecha(c.fecha()), detalle),
                        icono(sana && !c.pendiente() ? "ok" : "aviso"), icono("siguiente"));
                fila.setAlignment(Pos.CENTER_LEFT);
                fila.prefWidthProperty().bind(widthProperty().subtract(34));
                setGraphic(fila);
                setAccessibleText(fecha(c.fecha()) + " " + detalle);
            }
        };
    }

    static void sello(Label etiqueta, boolean ok, String texto) {
        etiqueta.setText(texto);
        etiqueta.setGraphic(icono(ok ? "ok" : "aviso"));
        etiqueta.getStyleClass().removeAll("correcta", "pendiente");
        etiqueta.getStyleClass().add(ok ? "correcta" : "pendiente");
    }

    static HBox ubicacion(String tipo, String titulo, Path archivo, boolean ok, String detalle) {
        var etiqueta = texto("", "sello");
        sello(etiqueta, ok, detalle);
        etiqueta.setMinWidth(Region.USE_PREF_SIZE);
        var dir = archivo.getParent();
        var raiz = Path.of("").toAbsolutePath().normalize();
        String ruta = dir.equals(raiz) ? "Carpeta de Multigráfica" :
                dir.startsWith(raiz) ? "Multigráfica · " + raiz.relativize(dir) : dir.toString();
        var info = doble(titulo, ruta);
        Tooltip.install(info, new Tooltip(archivo.toString()));
        var fila = new HBox(12, baldosa(tipo, ok ? "verde" : "ambar"), info, etiqueta);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().add("ubicacion");
        return fila;
    }

    static VBox metrica(String etiqueta, int cantidad, boolean borde) {
        var v = new VBox(4, texto(etiqueta, "secundario"), texto(String.valueOf(cantidad), "valor"));
        v.getStyleClass().add(borde ? "metrica-borde" : "metrica");
        v.setPrefWidth(0);
        v.setMinWidth(0);
        HBox.setHgrow(v, Priority.ALWAYS);
        return v;
    }
}
