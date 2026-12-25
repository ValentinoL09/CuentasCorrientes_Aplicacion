package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.*;

public class MainDashboardController {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern(
            "EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-AR"));

    @FXML private BorderPane marco;
    @FXML private Button btnActualizaciones;
    private PanelActualizaciones panel;

    public void configurarActualizaciones(Actualizador servicio) {
        panel = new PanelActualizaciones(marco, btnActualizaciones, servicio, this::cambiosPendientes);
    }

    public void iniciarActualizaciones() { panel.iniciar(); }
    public boolean resumenDisponible() { return resumen.isVisible(); }
    @FXML private ScrollPane inicio;
    @FXML private Button btnInicio, btnSalir, btnVentas, btnCuentas, btnCaja, btnServicios, btnClientes, btnRespaldo;
    @FXML private Label lblFecha, lblPendiente, lblCantidad, avisoResumen;
    @FXML private VBox listaDeudas, listaVentas;
    @FXML private GridPane resumen;

    private record Vista(Parent nodo, Object controlador) {}
    private final Map<String, Vista> borradores = new HashMap<>();
    private final VentaDAO ventas = new VentaDAO();
    private Vista activa;

    @FXML
    private void initialize() {
        var compacto = PseudoClass.getPseudoClass("compacto");
        inicio.heightProperty().addListener((obs, anterior, alto) ->
                inicio.pseudoClassStateChanged(compacto, alto.doubleValue() < 652));
        btnActualizaciones.visibleProperty().bind(btnInicio.visibleProperty().not());
        btnActualizaciones.managedProperty().bind(btnActualizaciones.visibleProperty());
        btnInicio.managedProperty().bind(btnInicio.visibleProperty());
        btnInicio.setGraphic(icono("inicio", 18));
        btnSalir.setGraphic(icono("salir", 18));
        tarjeta(btnVentas, "ventas", "Nueva venta");
        tarjeta(btnCuentas, "cuenta_corriente", "Registrá pagos y revisá saldos.");
        tarjeta(btnCaja, "caja", "Consultá lo vendido y lo cobrado.");
        tarjeta(btnClientes, "clientes", "Buscá o agregá un cliente.");
        tarjeta(btnServicios, "servicios", "Consultá el catálogo y los precios.");
        tarjeta(btnRespaldo, "respaldo", "Guardá una copia de tus datos.");
        avisoResumen.managedProperty().bind(avisoResumen.visibleProperty());
        resumen.managedProperty().bind(resumen.visibleProperty());
        actualizarSiVisible();
    }

    @FXML
    public void actualizarSiVisible() {
        String fecha = FECHA.format(LocalDate.now());
        lblFecha.setText(Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1));
        if (activa != null) return;
        listaDeudas.getChildren().clear();
        listaVentas.getChildren().clear();
        try {
            var datos = ventas.resumenInicio();
            lblPendiente.setText(dinero(datos.pendiente()));
            lblCantidad.setText(datos.cantidadClientes() + (datos.cantidadClientes() == 1 ? " cliente" : " clientes")
                    + "  ·  " + datos.cantidadVentas() + (datos.cantidadVentas() == 1 ? " venta pendiente" : " ventas pendientes"));
            for (var saldo : datos.deudas()) {
                listaDeudas.getChildren().add(deuda(saldo, () -> abrirCuentas(saldo.clienteId(), saldo.nombre())));
            }
            if (datos.deudas().isEmpty()) listaDeudas.getChildren().add(etiqueta("No hay saldos pendientes.", "vacio"));
            for (var reciente : datos.ultimas()) {
                listaVentas.getChildren().add(venta(reciente, () -> abrirHistorial(reciente.id())));
            }
            if (datos.ultimas().isEmpty()) listaVentas.getChildren().add(etiqueta("Todavía no hay ventas registradas.", "vacio"));
            avisoResumen.setVisible(false);
            resumen.setVisible(true);
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            resumen.setVisible(false);
            avisoResumen.setText("No se pudieron consultar las deudas y ventas. Revisá la base de datos y pulsá Actualizar resumen.");
            avisoResumen.setVisible(true);
        }
    }

    // Los formularios conservan el estado durante la sesión. Caja y cuentas se vuelven a consultar.
    private void abrir(String nombre, boolean conservar, Consumer<Object> preparar) {
        if (activa == null) cargar(nombre, conservar, preparar);
    }

    private void cargar(String nombre, boolean conservar, Consumer<Object> preparar) {
        try {
            Vista vista = borradores.get(nombre);
            if (vista == null) {
                var url = getClass().getResource("/com/alvear/multigraficaalvear/views/" + nombre + "View.fxml");
                if (url == null) throw new IOException("No se encontró la vista " + nombre);
                var loader = new FXMLLoader(url);
                Parent nodo = loader.load();
                vista = new Vista(nodo, loader.getController());
            } else if (vista.controlador() instanceof VentasController v) {
                v.actualizarCatalogos();
            }
            preparar.accept(vista.controlador());
            if (conservar) borradores.put(nombre, vista);
            marco.setCenter(vista.nodo());
            activa = vista;
            btnInicio.setVisible(true);
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            avisar(Alert.AlertType.ERROR, "No se pudo abrir la sección",
                    "Revisá la instalación y la base de datos. Podés volver a intentarlo desde el menú.");
        }
    }

    @FXML private void mostrarClientes() { abrir("Clientes", true, this::prepararClientes); }

    private void prepararClientes(Object controlador) {
        ((ClientesController) controlador).abrir((id, nombre) ->
                cargar("CuentasCorrientes", false, c -> {
                    var cuentas = (CuentasCorrientesController) c;
                    cuentas.filtrarCliente(id, nombre);
                    cuentas.alVolverAFicha(this::volverAFicha);
                }));
    }

    private void volverAFicha() {
        if (pagoEnCurso() && !confirmarDescarte("Hay un pago sin registrar.", "Volver y descartar")) return;
        cargar("Clientes", true, this::prepararClientes);
    }
    @FXML private void mostrarServicios() { abrir("Servicios", true, c -> ((ServiciosController) c).abrir()); }
    @FXML private void mostrarCaja() { abrir("CajaDiaria", false, c -> {}); }
    @FXML private void mostrarVentas() { abrir("Ventas", true, c -> ((VentasController) c).mostrarNuevaVenta()); }
    @FXML private void mostrarCuentas() { abrir("CuentasCorrientes", false, c -> {}); }
    @FXML private void mostrarHistorial() { abrirHistorial(null); }

    private void abrirHistorial(Integer id) {
        abrir("Ventas", true, c -> ((VentasController) c).abrirHistorial(id));
    }

    private void abrirCuentas(int id, String nombre) {
        abrir("CuentasCorrientes", false, c -> ((CuentasCorrientesController) c).filtrarCliente(id, nombre));
    }

    @FXML private void volverAlMenu() {
        if (pagoEnCurso() && !confirmarDescarte("Hay un pago sin registrar.", "Volver y descartar")) return;
        marco.setCenter(inicio);
        activa = null;
        btnInicio.setVisible(false);
        actualizarSiVisible();
    }

    private boolean pagoEnCurso() {
        return activa != null && activa.controlador() instanceof CuentasCorrientesController c && c.hayPagoEnCurso();
    }

    private boolean confirmarDescarte(String mensaje, String accion) {
        var descartar = new ButtonType(accion, ButtonBar.ButtonData.OTHER);
        var cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, mensaje, cancelar, descartar);
        alerta.initOwner(ventana());
        alerta.setTitle("Cambios sin guardar");
        alerta.setHeaderText("Se perderán los datos sin guardar");
        return alerta.showAndWait().orElse(cancelar) == descartar;
    }

    private java.util.List<String> cambiosPendientes() {
        var pendientes = new ArrayList<String>();
        if (pagoEnCurso()) pendientes.add("Cuentas corrientes");
        borradores.forEach((nombre, vista) -> {
            if (vista.controlador() instanceof Formulario formulario && formulario.hayCambios()) pendientes.add(nombre);
        });
        return pendientes;
    }

    public boolean confirmarSalida() {
        if (panel != null && panel.ocupado()) return false;
        var pendientes = cambiosPendientes();
        return pendientes.isEmpty() || confirmarDescarte(
                "Hay cambios en " + String.join(", ", pendientes) + ". Cancelá para revisarlos.", "Salir y descartar");
    }

    private Window ventana() { return marco.getScene().getWindow(); }

    @FXML private void salir() {
        ventana().fireEvent(new WindowEvent(ventana(), WindowEvent.WINDOW_CLOSE_REQUEST));
    }

    private void avisar(Alert.AlertType tipo, String titulo, String texto) {
        var alerta = new Alert(tipo, texto);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.initOwner(ventana());
        alerta.showAndWait();
    }

    @FXML private void respaldarBaseDeDatos() {
        var selector = new FileChooser();
        selector.setTitle("Guardar copia de seguridad");
        selector.setInitialFileName("Multigrafica_Backup_" + LocalDate.now() + ".db");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Base de datos (*.db)", "*.db"));
        try {
            File archivo = selector.showSaveDialog(ventana());
            if (archivo == null) return;
            Path origen = Path.of("multigrafica.db");
            if (archivo.exists() && Files.isSameFile(origen, archivo.toPath())) {
                avisar(Alert.AlertType.WARNING, "Respaldo", "Elegí un archivo distinto de la base en uso.");
                return;
            }
            Files.copy(origen, archivo.toPath(), StandardCopyOption.REPLACE_EXISTING);
            avisar(Alert.AlertType.INFORMATION, "Respaldo guardado", "Se guardó la copia en:\n" + archivo.getAbsolutePath());
        } catch (IOException | RuntimeException e) {
            avisar(Alert.AlertType.ERROR, "Error al respaldar", "No se pudo guardar la copia.\n" + e.getMessage());
        }
    }
}
