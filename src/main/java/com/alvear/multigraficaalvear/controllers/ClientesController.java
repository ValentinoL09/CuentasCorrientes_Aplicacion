package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.clientes.HistorialClientes.Cambio;
import com.alvear.multigraficaalvear.clientes.ServicioClientes;
import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.models.FichaCliente;
import javafx.animation.PauseTransition;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.sql.SQLException;
import java.util.List;
import java.util.function.BiConsumer;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.clientes.ConsultaClientes.*;
import static com.alvear.multigraficaalvear.controllers.EstiloClientes.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

public class ClientesController {
    @FXML private ScrollPane vista;
    @FXML private Button btnNuevo, btnHistorialClientes, btnLimpiar, btnEditar, btnVerCuenta, btnRestablecer;
    @FXML private HBox aviso, buscador, filtrosEstado;
    @FXML private TextField txtBuscar;
    @FXML private ComboBox<Orden> orden;
    @FXML private ListView<Entrada> listaClientes;
    @FXML private Label lblAviso, sinClientes, cantidad, conDeuda, nombreCliente, numeroCliente, deudaCliente,
            pendientes, ultimaVenta, leyenda, sinSeleccion;
    @FXML private VBox ficha, vacio, recientes;
    @FXML private StackPane avatar;
    @FXML private GridPane datos;

    private final ServicioClientes directorio;
    private final PauseTransition temporizador = new PauseTransition(Duration.seconds(3));
    private List<Entrada> lista = List.of();
    private Entrada seleccion;
    private Estado estado = Estado.TODOS;
    private BiConsumer<Integer, String> abrirCuenta;
    private boolean actualizando;

    public ClientesController() {
        this(new ServicioClientes(new ClienteDAO()));
    }

    ClientesController(ServicioClientes directorio) {
        this.directorio = directorio;
    }

    @FXML private void initialize() {
        btnNuevo.setGraphic(trazo("mas"));
        btnHistorialClientes.setGraphic(trazo("historial"));
        btnEditar.setGraphic(trazo("editar"));
        btnVerCuenta.setGraphic(icono("flecha"));
        buscador.getChildren().add(0, trazo("buscar"));
        txtBuscar.setTooltip(new Tooltip("Empresa, encargado, CUIT, teléfono, correo o número de cliente con #"));
        lista(listaClientes);
        ordenar(orden);
        for (var filtro : Estado.values()) {
            var boton = new Button(filtro.titulo);
            boton.setId("filtro-" + filtro.name());
            boton.setOnAction(e -> { estado = filtro; filtrar(numero()); });
            boton.setMinWidth(0);
            boton.setPrefWidth(0);
            boton.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(boton, Priority.ALWAYS);
            filtrosEstado.getChildren().add(boton);
        }
        temporizador.setOnFinished(e -> cerrarAviso());
        mostrar(btnLimpiar, false);
        txtBuscar.textProperty().addListener((o, a, b) -> {
            mostrar(btnLimpiar, !b.isEmpty());
            if (!actualizando) filtrar(numero());
        });
        txtBuscar.focusedProperty().addListener((o, a, b) -> marcar(buscador, "activo", b));
        txtBuscar.setOnAction(e -> {
            if (!listaClientes.getItems().isEmpty()) {
                listaClientes.getSelectionModel().selectFirst();
                listaClientes.requestFocus();
            }
        });
        orden.valueProperty().addListener((o, a, b) -> filtrar(numero()));
        listaClientes.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (!actualizando) presentar(b);
        });
        vista.widthProperty().addListener((o, a, b) -> {
            boolean estrecha = b.doubleValue() < 1150;
            marcar(vista, "estrecha", estrecha);
            txtBuscar.setPromptText(estrecha ? "Buscar cliente o CUIT" : "Empresa, encargado, CUIT o teléfono");
        });
        vista.heightProperty().addListener((o, a, b) -> marcar(vista, "compacta", b.doubleValue() < 669));
    }

    void abrir(BiConsumer<Integer, String> destino) {
        abrirCuenta = destino;
        cerrarAviso();
        recargar(numero(), true);
    }

    private Integer numero() { return seleccion == null ? null : seleccion.id(); }

    private static void marcar(Node nodo, String clase, boolean activo) {
        nodo.pseudoClassStateChanged(PseudoClass.getPseudoClass(clase), activo);
    }

    private static void mostrar(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private boolean recargar(Integer preferido, boolean revelar) {
        btnHistorialClientes.setText("Últimos cambios" +
                (directorio.cambios().isEmpty() ? "" : "  ·  " + directorio.cambios().size()));
        try {
            lista = directorio.consultar();
            btnNuevo.setDisable(false);
            btnHistorialClientes.setDisable(false);
            filtrar(preferido, revelar);
            return true;
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            lista = List.of();
            btnNuevo.setDisable(true);
            btnHistorialClientes.setDisable(true);
            filtrar(null);
            mensaje("No se pudo consultar el directorio. Volvé a abrir Clientes antes de continuar.", true);
            return false;
        }
    }

    private void filtrar(Integer preferido) { filtrar(preferido, false); }

    private void filtrar(Integer preferido, boolean revelar) {
        var vista = seleccionar(lista, txtBuscar.getText(), estado, orden.getValue(), preferido, revelar);
        var resultado = vista.visibles();
        var elegida = vista.elegida();
        estado = vista.estado();
        for (var filtro : Estado.values())
            marcar(filtrosEstado.getChildren().get(filtro.ordinal()), "activa", estado == filtro);
        cantidad.setText(resultado.size() + (resultado.size() == 1 ? " cliente" : " clientes"));
        conDeuda.setText(vista.conDeuda() + " con deuda");
        actualizando = true;
        try {
            if (!vista.busqueda().equals(txtBuscar.getText())) txtBuscar.setText(vista.busqueda());
            listaClientes.getSelectionModel().clearSelection();
            listaClientes.getItems().setAll(resultado);
            if (elegida != null) {
                listaClientes.getSelectionModel().select(elegida);
                listaClientes.scrollTo(elegida);
            }
        } finally { actualizando = false; }
        presentar(elegida);
    }

    private void presentar(Entrada entrada) {
        seleccion = entrada;
        mostrar(ficha, entrada != null);
        mostrar(vacio, entrada == null);
        avatar.getChildren().clear();
        datos.getChildren().clear();
        recientes.getChildren().clear();
        if (entrada == null) {
            sinClientes.setText(btnNuevo.isDisabled() ? "Directorio no disponible." :
                    lista.isEmpty() ? "Todavía no hay clientes." : "No hay coincidencias.");
            sinSeleccion.setText(btnNuevo.isDisabled() ? "Sin conexión al directorio" :
                    lista.isEmpty() ? "Agregá tu primer cliente" : "No encontramos clientes");
            mostrar(btnRestablecer, !lista.isEmpty());
            return;
        }
        var c = entrada.cuenta();
        var f = entrada.ficha();
        avatar.getChildren().add(EstiloCuentas.avatar(c));
        nombreCliente.setText(f.nombre());
        nombreCliente.setTooltip(new Tooltip(f.nombre()));
        numeroCliente.setText("Cliente #" + String.format("%03d", f.id()));
        datos.add(dato("encargado", "Encargado", f.encargado(), null), 0, 0);
        datos.add(dato("cuit", "CUIT", f.cuit(), this::copiar), 1, 0);
        datos.add(dato("telefono", "Teléfono", f.telefono(), this::copiar), 0, 1);
        datos.add(dato("alternativo", "Teléfono alternativo", f.alternativo(), this::copiar), 1, 1);
        datos.add(dato("correo", "Correo electrónico", f.correo(), this::copiar), 0, 2, 2, 1);
        deudaCliente.setText(dinero(c.deuda()));
        pendientes.setText(c.deuda() == 0 ? entrada.estado().titulo : c.resumen());
        ultimaVenta.setText(entrada.ultima() == null ? "Todavía sin movimientos" :
                "Última venta el " + EstiloCuentas.FECHA.format(entrada.fecha()));
        mostrar(leyenda, entrada.ultima() != null);
        if (entrada.ultima() == null) {
            recientes.getChildren().add(texto("Este cliente todavía no tiene ventas.", "secundario"));
        } else c.ventas().stream().limit(2).forEach(v -> recientes.getChildren().add(venta(v)));
    }

    private void copiar(String valor) {
        try {
            var contenido = new ClipboardContent();
            contenido.putString(valor);
            if (Clipboard.getSystemClipboard().setContent(contenido)) {
                mensaje("Copiado al portapapeles.", false);
                return;
            }
        } catch (IllegalStateException e) {
            // Otra aplicación puede estar usando el portapapeles de Windows.
        }
        mensaje("No se pudo copiar. Volvé a intentarlo.", true);
    }

    private void cambiar(Cambio cambio, boolean deshacer) {
        if (cambio == null) return;
        FichaCliente destino = deshacer ? cambio.antes() : cambio.despues();
        if (recargar(destino == null ? numero() : destino.id(), destino != null)) {
            String resultado = deshacer ? "Cambio deshecho" : destino == null ? "Cliente eliminado" :
                    cambio.antes() == null ? "Cliente agregado" : "Ficha actualizada";
            mensaje(resultado + " · " + (destino == null ? cambio.cliente() : destino).nombre(), false);
        }
    }

    private DialogoCliente dialogo() { return new DialogoCliente(vista.getScene().getWindow(), directorio, lista); }
    @FXML private void nuevo() { cambiar(dialogo().editar(null), false); }
    @FXML private void editar() { if (seleccion != null) cambiar(dialogo().editar(seleccion), false); }
    @FXML private void historial() { cambiar(dialogo().historial(), true); }
    @FXML private void verCuenta() {
        if (seleccion != null) abrirCuenta.accept(seleccion.id(), seleccion.ficha().nombre());
    }
    @FXML private void limpiar() { txtBuscar.clear(); txtBuscar.requestFocus(); }
    @FXML private void restablecer() { estado = Estado.TODOS; limpiar(); filtrar(numero()); }
    @FXML private void cerrarAviso() { temporizador.stop(); mostrar(aviso, false); }

    private void mensaje(String texto, boolean problema) {
        temporizador.stop();
        lblAviso.setText(texto);
        marcar(aviso, "problema", problema);
        mostrar(aviso, true);
        if (!problema) temporizador.playFromStart();
    }
}
