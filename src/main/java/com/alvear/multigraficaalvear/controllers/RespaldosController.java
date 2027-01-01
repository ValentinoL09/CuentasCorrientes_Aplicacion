package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.respaldos.GestorRespaldos;
import com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import static com.alvear.multigraficaalvear.controllers.EstiloRespaldos.*;
import static com.alvear.multigraficaalvear.controllers.Dialogos.padre;

public class RespaldosController {
    @FXML private ScrollPane vista;
    @FXML private ComboBox<String> tipo;
    @FXML private ListView<Copia> listaCopias;
    @FXML private Button btnConfigurar, btnAbrir, btnRespaldar, btnVerificar, btnRevisar;
    @FXML private HBox aviso, metricas;
    @FXML private StackPane placa;
    @FXML private VBox ficha, ubicaciones;
    @FXML private Label vacio, agenda, fecha, origen, nombre, sello, mensaje, estado;
    private CoordinadorRespaldos coordinador;
    private Supplier<List<String>> pendientes;
    private Runnable recuperado;
    private Panel panel;

    @FXML private void initialize() {
        vista.heightProperty().addListener((o,a,h) -> {
            boolean compacta = h.doubleValue() < 655;
            vista.pseudoClassStateChanged(PseudoClass.getPseudoClass("compacta"), compacta);
            listaCopias.setFixedCellSize(compacta ? 59 : 69);
        });
        tipo.getItems().add("Todos los tipos");
        for (var t : Tipo.values()) tipo.getItems().add(t.toString());
        tipo.getSelectionModel().selectFirst();
        selector(tipo);
        tipo.setOnAction(e -> filtrar(seleccion()));
        listaCopias.setCellFactory(v -> celda(() -> panel));
        listaCopias.getSelectionModel().selectedItemProperty().addListener((o,a,c) -> detallar(c));
        btnAbrir.setGraphic(icono("abrir"));
        btnConfigurar.setGraphic(icono("ajustes"));
        btnRespaldar.setGraphic(icono("guardar"));
        btnVerificar.setGraphic(icono("escudo"));
        btnRevisar.setGraphic(EstiloVentas.trazo("historial"));
        placa.getChildren().add(icono("escudo"));
        agenda.setGraphic(icono("reloj"));
    }

    void abrir(CoordinadorRespaldos coordinador, Supplier<List<String>> pendientes, Runnable recuperado) {
        this.coordinador = coordinador;
        this.pendientes = pendientes;
        this.recuperado = recuperado;
        coordinador.observar(this::mostrar);
        ejecutar(GestorRespaldos::consultar, this::mostrar);
    }

    private <T> void ejecutar(CoordinadorRespaldos.Trabajo<T> accion, Consumer<T> exito) {
        cerrarAviso();
        vista.getContent().setDisable(true);
        coordinador.ejecutar(accion, r -> {
            vista.getContent().setDisable(false);
            exito.accept(r);
        }, ex -> {
            vista.getContent().setDisable(false);
            if (panel == null) vacio.setText("No se pudo abrir el historial.");
            String motivo = ex instanceof FileSystemException ? "Revisá el archivo, el espacio y los permisos de la carpeta." :
                    ex instanceof IOException || (ex instanceof java.sql.SQLException && ex.getMessage()!=null &&
                            !ex.getMessage().startsWith("[")) ? ex.getMessage() : "Revisá el formato y la integridad de la base.";
            avisar("No se pudo completar la operación. " + motivo, true);
        });
    }

    private Copia seleccion() { return listaCopias.getSelectionModel().getSelectedItem(); }

    void mostrar(Panel p) {
        panel = p;
        var op = p.opciones();
        String texto = op.frecuencia() + (op.frecuencia()==Frecuencia.MANUAL ? "" :
                " · " + op.conservar() + " automáticas");
        agenda.setText(p.pendientes() > 0 ? "En espera de envío · " + p.pendientes() : texto);
        agenda.setTooltip(new Tooltip(texto + "\n" + op.carpeta()));
        filtrar(seleccion());
        if (!p.aviso().isBlank()) avisar(p.aviso(), true);
    }

    private void filtrar(Copia preferida) {
        if (panel == null) return;
        var lista = panel.copias().stream().filter(c -> tipo.getSelectionModel().getSelectedIndex()==0 ||
                c.tipo().toString().equals(tipo.getValue())).toList();
        listaCopias.getItems().setAll(lista);
        listaCopias.refresh();
        Copia elegida = preferida == null ? null : lista.stream()
                .filter(c -> c.local().equals(preferida.local())).findFirst().orElse(null);
        if (elegida != null) listaCopias.getSelectionModel().select(elegida);
        else listaCopias.getSelectionModel().selectFirst();
        detallar(seleccion());
    }

    private void detallar(Copia c) {
        ficha.setVisible(c!=null);
        ficha.setManaged(c!=null);
        vacio.setVisible(c==null);
        vacio.setManaged(c==null);
        if (c==null) {
            vacio.setText("Elegí otro filtro o usá «Respaldar ahora».");
            return;
        }
        boolean ok = c.error().isBlank();
        fecha.setText(fecha(c.fecha()));
        origen.setText(switch(c.tipo()) {
            case AUTOMATICA -> "Copia automática";
            case MANUAL -> "Copia manual";
            case PREVIA -> "Antes de recuperar";
            case ACTUALIZACION -> "Antes de actualizar";
            case IMPORTADA -> "Copia importada";
        });
        boolean bloqueada = panel.bloqueada(c);
        String resultado = !ok ? "Revisar archivo" : bloqueada ? "Bloqueada" :
                panel.advertencia(c) ? "Con advertencias" : panel.protegida(c) ? "Protegida" : panel.revisada(c) ? "Apta" : "Sin revisar";
        sello(sello, ok && !bloqueada && !panel.advertencia(c) && panel.revisada(c), resultado);
        sello.setTooltip(new Tooltip(ok ? "Estado de la última verificación. Al recuperar, se vuelve a comprobar." : c.error()));
        nombre.setText(c.local().getFileName().toString());
        nombre.setTooltip(new Tooltip(c.local().toString()));
        var n = c.totales();
        metricas.getChildren().setAll(metrica("Clientes",n.clientes(),false),
                metrica("Ventas",n.ventas(),true),metrica("Pagos",n.pagos(),true));
        String ubicacion = c.tipo()==Tipo.IMPORTADA ? "Archivo original" :
                c.tipo()==Tipo.MANUAL ? "Carpeta elegida" : "Esta computadora";
        ubicaciones.getChildren().setAll(ubicacion("pc",ubicacion,c.local(),ok,ok ? "Archivo íntegro" : "Revisar"));
        String nota = c.error();
        if (c.usb()!=null) {
            boolean conectado = panel.conectado() && c.identidad().equals(panel.opciones().identidad());
            String situacion = c.pendiente() ? "Pendiente" : conectado ? "Verificada" : "Enviada";
            ubicaciones.getChildren().add(ubicacion("usb","Pendrive",c.usb(),c.enviada(),situacion));
            if (ok && c.pendiente()) nota = conectado ?
                    "Se reintentará el envío. Revisá el espacio disponible y si ya hay otro archivo con ese nombre." :
                    "Tu copia local está guardada. Conectá el pendrive configurado para completar el envío.";
            else if (ok && !conectado) nota = "El pendrive de esta copia está desconectado.";
        } else if (ok && panel.opciones().usb()==null) {
            nota = "Podés agregar un pendrive desde Configurar para las próximas copias.";
        }
        if (ok) {
            String detalle = bloqueada ? "Recuperación bloqueada. " + panel.motivo(c) :
                    panel.advertencia(c) ? panel.motivo(c) :
                    panel.protegida(c) ? "Última automática apta. La limpieza la conserva." :
                    panel.revisada(c) ? "Apta para recuperar. Se comprobará otra vez al confirmar." :
                    "Usá «Verificar copia» para revisar los datos.";
            nota = nota.isEmpty() ? detalle : detalle + "\n" + nota;
        }
        estado.setText(nota);
        estado.setManaged(!nota.isEmpty());
        btnRevisar.setDisable(!ok || bloqueada);
    }

    private void avisar(String texto, boolean problema) {
        mensaje.setText(texto);
        aviso.pseudoClassStateChanged(PseudoClass.getPseudoClass("problema"), problema);
        aviso.setManaged(true);
        aviso.setVisible(true);
    }

    @FXML private void cerrarAviso() { aviso.setVisible(false); aviso.setManaged(false); }

    private void seleccionar(Copia c, String texto) {
        tipo.getSelectionModel().selectFirst();
        filtrar(c);
        listaCopias.scrollTo(c);
        informar(c, texto);
    }

    private void informar(Copia c, String texto) {
        if (panel.bloqueada(c)) avisar("Recuperación bloqueada. " + panel.motivo(c), true);
        else if (panel.advertencia(c)) avisar(panel.motivo(c), true);
        else avisar(texto, false);
    }

    private FileChooser elegir(String titulo) {
        var d = new FileChooser();
        d.setTitle(titulo);
        d.getExtensionFilters().add(new FileChooser.ExtensionFilter("Respaldo de Multigráfica (*.db)", "*.db"));
        return d;
    }

    @FXML private void abrirCopia() {
        var archivo = elegir("Abrir un respaldo existente").showOpenDialog(padre(vista));
        if (archivo != null) ejecutar(g -> g.importar(archivo.toPath()),
                c -> seleccionar(c,"Copia verificada. Los datos actuales se mantienen sin cambios."));
    }

    @FXML private void respaldar() {
        ejecutar(GestorRespaldos::nombreManual, sugerido -> {
            var d = elegir("Guardar respaldo manual");
            d.setInitialFileName(sugerido);
            var archivo = d.showSaveDialog(padre(vista));
            if (archivo != null) ejecutar(g -> g.manual(archivo.toPath()), c ->
                    seleccionar(c, c.pendiente() ? "Copia guardada. Queda pendiente el envío al pendrive." :
                            "Respaldo guardado y verificado."));
        });
    }

    @FXML private void configurar() {
        if (panel == null) { ejecutar(GestorRespaldos::panel, this::mostrar); return; }
        DialogosRespaldos.configurar(padre(vista),panel).ifPresent(o -> ejecutar(g -> {
            g.configurar(o.frecuencia(),o.conservar(),o.carpeta(),o.usb());
            return g.panel();
        }, p -> {
            mostrar(p);
            if (p.aviso().isEmpty()) avisar("Configuración guardada. Se aplicará a las próximas copias.",false);
        }));
    }

    @FXML private void verificar() {
        var c = seleccion();
        if (c != null) ejecutar(g -> g.verificarCopia(c.local()), r -> {
            boolean externo = r.enviada() && panel.conectado() && r.identidad().equals(panel.opciones().identidad()) && r.usb().getParent().equals(panel.opciones().usb());
            informar(r, externo ? "Las dos copias pasaron la verificación." : "El archivo y sus datos pasaron la verificación.");
        });
    }

    @FXML private void revisar() {
        var copia = seleccion();
        if (copia == null) return;
        var cambios = pendientes.get();
        if (!cambios.isEmpty()) {
            avisar("Hay cambios sin guardar en " + String.join(", ",cambios) +
                    ". Guardalos o descartalos antes de recuperar.",true);
            return;
        }
        ejecutar(g -> g.revisar(copia.local()), r -> {
            var ventana = padre(vista);
            if (!DialogosRespaldos.confirmar(ventana,r,copia)) return;
            ejecutar(g -> g.recuperar(r), previa -> {
                recuperado.run();
                DialogosRespaldos.completada(ventana,previa.local());
            });
        });
    }
}
