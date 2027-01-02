package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.css.PseudoClass;
import javafx.scene.shape.Rectangle;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;

import java.awt.Desktop;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.alvear.multigraficaalvear.actualizacion.Actualizador.*;

final class PanelActualizaciones {
    private static final String FLECHAS = "M19 9 A8 8 0 0 0 5 6 L3 9 M3 4 V9 H8 M3 13 A8 8 0 0 0 17 16 L19 13 M19 18 V13 H14";
    private static final String BAJAR = "M10 2 V13 M5 8 L10 13 L15 8 M2 12 V18 H18 V12";
    private static final String ESCUDO = "M11 1 L3 4 V10 Q3 17 11 21 Q19 17 19 10 V4 Z M7 10 L10 13 L15 8";
    private static final String BIEN = "M11 2 A9 9 0 1 0 11.01 2 M7 11 L10 14 L15 8";
    private static final String INFO = "M11 2 A9 9 0 1 0 11.01 2 M11 7 V7.4 M11 11 V15";
    private static final String[] DIBUJOS = {FLECHAS, ESCUDO, "M3 10 H19 M3 4 H19 M3 16 H13"};
    private final Actualizador servicio;
    private final Supplier<List<String>> pendientes;
    private final BorderPane marco;
    private final Button acceso;
    private final StackPane fondo = new StackPane();
    private final VBox cuerpo = new VBox(16);
    private final VBox pie = new VBox(5);
    private final ScrollPane scroll = new ScrollPane(cuerpo);
    private final Button cruz;
    private Oferta oferta;
    private boolean comprobando, instalando;
    private Exception fallo;
    private boolean revisado;

    PanelActualizaciones(BorderPane marco, Button acceso, Actualizador servicio, Supplier<List<String>> pendientes) {
        this.marco = marco;
        this.servicio = servicio;
        this.pendientes = pendientes;
        this.acceso = acceso;
        acceso.setOnAction(e -> abrir());
        insignia();
        fondo.setId("panelActualizaciones");
        fondo.setManaged(false);
        var recorte = new Rectangle();
        recorte.widthProperty().bind(marco.widthProperty());
        recorte.heightProperty().bind(marco.heightProperty());
        fondo.setClip(recorte);
        fondo.getStyleClass().add("act-fondo");
        fondo.setOnMouseClicked(e -> { if (e.getTarget() == fondo) cerrar(); });
        fondo.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) { cerrar(); e.consume(); }
        });
        cruz = boton("cerrarPanel", "", "act-cerrar", this::cerrar);
        cruz.setGraphic(trazo("M3 3 L15 15 M3 15 L15 3"));
        cruz.setAccessibleText("Cerrar actualizaciones");
        var titulo = texto("Actualizaciones", "act-titulo");
        HBox.setHgrow(titulo, Priority.ALWAYS);
        var barra = fila(12, trazo(FLECHAS), titulo, cruz);
        barra.getStyleClass().add("act-barra");
        cuerpo.getStyleClass().add("act-cuerpo");
        cuerpo.setFillWidth(true);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        scroll.getStyleClass().add("act-scroll");
        pie.getStyleClass().add("act-pie");
        var panel = new BorderPane(scroll, barra, null, pie, null);
        panel.setMaxWidth(450);
        panel.getStyleClass().add("act-panel");
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        fondo.getChildren().add(panel);
        marco.widthProperty().addListener(o -> dimensionar());
        marco.heightProperty().addListener(o -> dimensionar());
    }

    void iniciar() {
        if (servicio == null) return;
        if (enPrueba() || recuperada()) {
            mostrar();
            if (recuperada()) {
                estado("Se mantuvo la versión " + servicio.version(),
                        "La nueva versión no pudo iniciarse. Podés seguir trabajando con la anterior.", INFO);
            } else {
                estado("Actualización completada", "Multigráfica se reinició con la versión " + servicio.version()
                        + ". Tus datos se conservaron.", BIEN);
            }
            enlaceRespaldo();
        } else consultar();
    }

    private void dimensionar() {
        boolean compacto = marco.getHeight() < 686;
        fondo.pseudoClassStateChanged(PseudoClass.getPseudoClass("compacto"), compacto);
        cuerpo.setSpacing(compacto ? 10 : 16);
        fondo.resize(marco.getWidth(), marco.getHeight());
    }
    boolean ocupado() { return instalando; }

    private void insignia() {
        acceso.setText(oferta != null ? "Nueva versión" : "Actualizaciones");
        acceso.setGraphic(oferta != null ? punto() : trazo(BAJAR));
    }

    private void mostrar() {
        marco.getTop().setDisable(true);
        marco.getCenter().setDisable(true);
        if (fondo.getParent() == null) marco.getChildren().add(fondo);
        dimensionar();
        cruz.requestFocus();
    }

    private void abrir() {
        mostrar();
        if (servicio == null) {
            estado("Modo de desarrollo", "Para buscar actualizaciones, abrí el programa con Iniciar.cmd desde una instalación empaquetada.", INFO);
        } else if (oferta != null) disponible();
        else if (comprobando) buscando();
        else if (revisado) resultado();
        else consultar();
    }

    private void cerrar() {
        if (instalando) return;
        marco.getChildren().remove(fondo);
        marco.getTop().setDisable(false);
        marco.getCenter().setDisable(false);
        acceso.requestFocus();
    }

    private void consultar() {
        if (comprobando || instalando) return;
        comprobando = true;
        fallo = null;
        oferta = null;
        insignia();
        if (fondo.getParent() != null) buscando();
        tarea(() -> servicio.buscar().orElse(null), dato -> {
            oferta = dato;
            terminarConsulta();
        }, e -> {
            fallo = e;
            terminarConsulta();
        });
    }

    private void terminarConsulta() {
        comprobando = false;
        revisado = true;
        insignia();
        if (fondo.getParent() != null) resultado();
    }

    private void resultado() {
        if (oferta != null) { disponible(); return; }
        if (fallo != null) {
            if (fallo instanceof FileNotFoundException) {
                estado("Sin publicación disponible", servicio.local()
                        ? "No se encontró la ficha de prueba. Revisá la carpeta «prueba»."
                        : "Todavía no encontramos una actualización para esta instalación. Podés seguir trabajando.", INFO);
            } else if (fallo instanceof IOException) {
                estado("No se pudo consultar", servicio.local()
                        ? "Revisá que la carpeta «prueba» y su contenido estén disponibles."
                        : "Revisá tu conexión a Internet o volvé a intentarlo más tarde. Podés seguir trabajando.", INFO);
            } else {
                estado("Actualización no verificada", "La firma o el formato de la publicación no son válidos. No se instaló nada.", INFO);
            }
        } else {
            estado("El sistema está al día", "Ya tenés la última versión disponible en este canal.", BIEN);
        }
        cuerpo.getChildren().add(texto("Versión instalada " + servicio.version() + canal(), "act-sub"));
        enlaceRespaldo();
        pie.getChildren().add(boton("revisarVersion", fallo == null ? "Buscar de nuevo" : "Reintentar", "act-sec", this::consultar));
    }

    private void enlaceRespaldo() {
        if (!Files.isDirectory(servicio.respaldos())) return;
        cuerpo.getChildren().add(boton("verRespaldos", "Abrir carpeta de respaldos", "act-sec", () -> {
            try { Desktop.getDesktop().open(servicio.respaldos().toFile()); }
            catch (Exception e) {
                var aviso = new Alert(Alert.AlertType.INFORMATION, "Tus copias están en " + servicio.respaldos());
                aviso.initOwner(marco.getScene().getWindow());
                aviso.showAndWait();
            }
        }));
    }

    private void buscando() {
        estado("Buscando actualizaciones…", "Versión instalada " + servicio.version() + canal(), FLECHAS);
    }

    private String canal() { return servicio.local() ? "  ·  Prueba local" : servicio.pruebaWeb() ? "  ·  Prueba por Internet" : ""; }

    private void limpiar() {
        cuerpo.getChildren().clear();
        pie.getChildren().clear();
        scroll.setVvalue(0);
        cruz.setDisable(instalando);
    }

    private void estado(String titulo, String descripcion, String icono) {
        limpiar();
        Label encabezado = texto(titulo,"act-encabezado");
        encabezado.setId("estadoActualizacion");
        cuerpo.getChildren().addAll(glifo(icono), encabezado, texto(descripcion, "act-descripcion"));
        if (!instalando) pie.getChildren().add(boton("volverActualizaciones", "Volver al menú", "act-prim", this::cerrar));
    }

    private void disponible() {
        limpiar();
        var ficha = oferta.datos();
        var version = texto(ficha.version(),"act-version");
        version.setId("versionDisponible");
        var portada = new VBox(7, fila(9,punto(),texto("Nueva versión","act-nueva")),version,
                texto("Tenés la versión " + servicio.version(),"act-previa"));
        portada.getStyleClass().add("act-portada");
        portada.setAlignment(Pos.CENTER_LEFT);
        cuerpo.getChildren().addAll(portada, texto("¿Qué cambia?" + canal(), "act-cambio"));
        int index = 0;
        for (var novedad : ficha.cambios()) {
            cuerpo.getChildren().add(detalle(DIBUJOS[index++],novedad.titulo(),novedad.detalle(),false));
        }
        Region espacio = new Region();
        VBox.setVgrow(espacio, Priority.ALWAYS);
        cuerpo.getChildren().addAll(espacio, detalle(ESCUDO, "Respaldo automático",
                "Antes de reiniciar el programa, se guardará una copia de tus datos en esta PC.", true));
        var instalar = boton("instalarVersion","Actualizar y reiniciar","act-prim",this::instalar);
        instalar.setGraphic(trazo(BAJAR));
        pie.getChildren().addAll(instalar,boton("posponerVersion","Ahora no","act-sec",this::cerrar));
    }

    private void instalar() {
        if (instalando || oferta == null) return;
        var sinGuardar = pendientes.get();
        if (!sinGuardar.isEmpty()) {
            estado("Hay cambios sin guardar", "Revisá " + String.join(", ",sinGuardar)
                    + " y guardá o limpiá el formulario antes de actualizar. El borrador sigue disponible.", INFO);
            return;
        }
        instalando = true;
        estado("Actualizando el sistema","El programa volverá a abrirse al terminar.",FLECHAS);
        var barra = new ProgressBar(0);
        barra.getStyleClass().add("act-progreso");
        barra.setMaxWidth(Double.MAX_VALUE);
        var etapa = texto("Preparando la descarga…","act-cambio");
        etapa.setId("pasoActualizacion");
        cuerpo.getChildren().addAll(etapa,barra,texto("Dejá el programa abierto y la PC encendida.", "act-sub"));
        var seleccion = oferta;
        tarea(() -> servicio.preparar(seleccion, p -> Platform.runLater(() -> {
            barra.setProgress(p / 100.0);
            etapa.setText(p < 74 ? (servicio.local() ? "Copiando el paquete de prueba" : "Descargando") + "  ·  " + p + " %"
                    : p < 82 ? "Verificando el programa…" : p < 94 ? "Respaldando los datos…" : "Reiniciando…");
        })), copia -> {
            solicitarReinicio();
            Platform.exit();
        }, e -> {
            instalando = false;
            if (e instanceof FalloRespaldo) {
                estado("No se pudo verificar el respaldo",
                        "Se detuvo la actualización. Podés seguir usando la versión actual.", INFO);
                var detalle = texto(Actualizador.detalleRespaldo(e), "act-descripcion");
                detalle.setId("motivoRespaldo");
                var ver = boton("detalleRespaldo", "Ver detalles", "act-sec", () -> {
                    cuerpo.getChildren().removeIf(n -> "detalleRespaldo".equals(n.getId()));
                    cuerpo.getChildren().add(detalle);
                });
                cuerpo.getChildren().add(ver);
            } else if (e instanceof GeneralSecurityException || e instanceof IllegalArgumentException)
                estado("Archivo no verificado", "El paquete no coincide con la publicación firmada. Se conserva la versión actual.", INFO);
            else
                estado("No se pudo actualizar", "La versión actual sigue disponible. Revisá " +
                        (servicio.local() ? "la carpeta «prueba»" : "tu conexión") + " y el espacio en disco.", INFO);
            oferta = null;
            revisado = false;
            insignia();
            pie.getChildren().add(boton("revisarVersion","Volver a buscar","act-sec",this::consultar));
        });
    }

    private static <T> void tarea(Callable<T> trabajo, Consumer<T> listo, Consumer<Exception> error) {
        Thread hilo = new Thread(() -> {
            try {
                T resultado = trabajo.call();
                Platform.runLater(() -> listo.accept(resultado));
            } catch (Exception e) { Platform.runLater(() -> error.accept(e)); }
        }, "Multigrafica-actualizacion");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static HBox detalle(String icono, String titulo, String descripcion, boolean nota) {
        var descripcionBox = new VBox(3,texto(titulo,"act-cambio"),texto(descripcion,"act-sub"));
        HBox.setHgrow(descripcionBox, Priority.ALWAYS);
        descripcionBox.setMinWidth(0);
        var h = fila(12, nota ? trazo(icono) : glifo(icono), descripcionBox);
        if (nota) h.getStyleClass().add("act-nota");
        else h.setAlignment(Pos.TOP_LEFT);
        return h;
    }

    private static StackPane glifo(String d) {
        var contenedor = new StackPane(trazo(d));
        contenedor.getStyleClass().add("act-glifo");
        contenedor.setMaxSize(38,38);
        contenedor.setMinSize(38,38);
        return contenedor;
    }

    private static Label texto(String texto, String estilo) {
        var etiqueta = new Label(texto);
        etiqueta.setWrapText(true);
        etiqueta.setMinHeight(Region.USE_PREF_SIZE);
        etiqueta.setMaxWidth(Double.MAX_VALUE);
        etiqueta.getStyleClass().add(estilo);
        return etiqueta;
    }

    private static Button boton(String id, String texto, String estilo, Runnable accion) {
        var b = new Button(texto);
        b.setId(id);
        b.getStyleClass().add(estilo);
        b.setOnAction(e -> accion.run());
        if (!estilo.equals("act-cerrar")) b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    private static HBox fila(double gap, Node... nodos) {
        var fila = new HBox(gap,nodos);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private static SVGPath trazo(String contenido) {
        var forma = new SVGPath();
        forma.setContent(contenido);
        forma.getStyleClass().add("act-trazo");
        return forma;
    }

    private static Circle punto() {
        var circulo = new Circle(4);
        circulo.getStyleClass().add("act-punto");
        return circulo;
    }
}
