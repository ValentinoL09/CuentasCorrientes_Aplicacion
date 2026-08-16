package com.alvear.multigraficaalvear.controllers;

import javafx.collections.ObservableList;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.time.LocalDate;
import java.util.ResourceBundle;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.function.BiPredicate;

import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.daos.*;
import com.alvear.multigraficaalvear.models.*;

public class VentasController implements Initializable {

    // --- CONTENEDORES DE PANTALLA ---
    @FXML private VBox panelNuevaVenta;
    @FXML private VBox panelHistorial;
    @FXML private Button btnNavNuevaVenta;
    @FXML private Button btnNavHistorial;

    // --- ELEMENTOS DE NUEVA VENTA ---
    @FXML private ComboBox<Cliente> cmbCliente;
    @FXML private ComboBox<Servicio> cmbServicios;
    @FXML private TextField txtCantidad;
    @FXML private TextField txtPrecio;
    @FXML private TextField txtDetalle; 
    @FXML private TextField txtMontoRecibido;
    @FXML private Label lblTotal;
    @FXML private DatePicker dpFechaVenta;
    
    @FXML private TableView<DetalleVenta> tblCarrito;
    @FXML private TableColumn<DetalleVenta, String> colServicio;
    @FXML private TableColumn<DetalleVenta, Integer> colCantidad;
    @FXML private TableColumn<DetalleVenta, Double> colPrecioUnitario;
    @FXML private TableColumn<DetalleVenta, Double> colSubtotal;

    // --- ELEMENTOS DEL HISTORIAL ---
    @FXML private TableView<Venta> tblHistorial;
    @FXML private TableColumn<Venta, Integer> colHistId;
    @FXML private TableColumn<Venta, String> colHistFecha;
    @FXML private TableColumn<Venta, String> colHistCliente;
    @FXML private TableColumn<Venta, Double> colHistTotal;
    @FXML private TableColumn<Venta, String> colHistDetalle;

    // --- ELEMENTOS DEL DETALLE DEL HISTORIAL ---
    @FXML private TableView<DetalleVenta> tblDetalleHistorial;
    @FXML private TableColumn<DetalleVenta, Integer> colDetHistCant;
    @FXML private TableColumn<DetalleVenta, String> colDetHistServicio;
    @FXML private TableColumn<DetalleVenta, Double> colDetHistPrecio;
    @FXML private TableColumn<DetalleVenta, Double> colDetHistSub;

    private final ClienteDAO clienteDAO;
    private final ServicioDAO servicioDAO;
    private final VentaDAO ventaDAO;
    private final DetalleVentaDAO detalleVentaDAO;
    private final PagoDAO pagoDAO;

    private ObservableList<DetalleVenta> carrito;
    private ObservableList<Venta> listaHistorial;

    public VentasController() {
        this.clienteDAO = new ClienteDAO();
        this.servicioDAO = new ServicioDAO();
        this.ventaDAO = new VentaDAO();
        this.detalleVentaDAO = new DetalleVentaDAO();
        this.pagoDAO = new PagoDAO();
    }

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        carrito = FXCollections.observableArrayList();
        tblCarrito.setItems(carrito);

        colServicio.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNombreServicio()));
        colCantidad.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getCantidad()));
        colPrecioUnitario.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getPrecioUnitario()));
        colSubtotal.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getSubtotal()));

        colHistId.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getId()));
        colHistFecha.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getFecha().toString()));
        colHistCliente.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNombreCliente()));
        colHistTotal.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getMontoTotal()));
        colHistDetalle.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getDetalle()));

        colDetHistCant.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getCantidad()));
        colDetHistServicio.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getNombreServicio()));
        colDetHistPrecio.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getPrecioUnitario()));
        colDetHistSub.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().getSubtotal()));

        configurarColumnaDinero(colPrecioUnitario);
        configurarColumnaDinero(colSubtotal);
        configurarColumnaDinero(colHistTotal);
        configurarColumnaDinero(colDetHistPrecio);
        configurarColumnaDinero(colDetHistSub);

        cargarClientes();
        cargarServicios();
        cargarHistorial();

        dpFechaVenta.setValue(LocalDate.now());

        FormatoUtil.aplicarFormatoNumerico(txtCantidad);
        FormatoUtil.aplicarFormatoNumerico(txtPrecio);
        FormatoUtil.aplicarFormatoNumerico(txtMontoRecibido);
        FormatoUtil.aplicarFormatoMayusculas(txtDetalle);

        tblHistorial.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                cargarDetallesDeVentaSeleccionada(newSel.getId());
            } else {
                tblDetalleHistorial.getItems().clear(); 
            }
        });

        // Restringir el DatePicker de ventas para que no permita fechas futuras
        dpFechaVenta.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (date.isAfter(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #e0e0e0;");
                }
            }
        });

        mostrarNuevaVenta();
    }

    // --- MÉTODOS DE NAVEGACIÓN ---
    @FXML
    private void mostrarNuevaVenta() {
        panelNuevaVenta.setVisible(true);
        panelNuevaVenta.setManaged(true);
        panelHistorial.setVisible(false);
        panelHistorial.setManaged(false);

        btnNavNuevaVenta.getStyleClass().remove("btn-form-secundario");
        if (!btnNavNuevaVenta.getStyleClass().contains("btn-form-primario")) btnNavNuevaVenta.getStyleClass().add("btn-form-primario");

        btnNavHistorial.getStyleClass().remove("btn-form-primario");
        if (!btnNavHistorial.getStyleClass().contains("btn-form-secundario")) btnNavHistorial.getStyleClass().add("btn-form-secundario");
    }

    @FXML
    private void mostrarHistorial() {
        panelNuevaVenta.setVisible(false);
        panelNuevaVenta.setManaged(false);
        panelHistorial.setVisible(true);
        panelHistorial.setManaged(true);
        cargarHistorial(); 

        btnNavHistorial.getStyleClass().remove("btn-form-secundario");
        if (!btnNavHistorial.getStyleClass().contains("btn-form-primario")) btnNavHistorial.getStyleClass().add("btn-form-primario");

        btnNavNuevaVenta.getStyleClass().remove("btn-form-primario");
        if (!btnNavNuevaVenta.getStyleClass().contains("btn-form-secundario")) btnNavNuevaVenta.getStyleClass().add("btn-form-secundario");
    }

    // --- LÓGICA DEL BUSCADOR PREDICTIVO ---
    
    // Método genérico para convertir cualquier ComboBox en un buscador inteligente
    private <T> void configurarBuscadorComboBox(ComboBox<T> comboBox, ObservableList<T> datosOriginales, BiPredicate<T, String> filtro) {
        FilteredList<T> datosFiltrados = new FilteredList<>(datosOriginales, p -> true);
        comboBox.setItems(datosFiltrados);
        
        // 1. Hacemos que se pueda escribir adentro
        comboBox.setEditable(true);

        // NUEVO: Le cambiamos el color al campo de texto interno (Prompt Text y Texto escrito)
        comboBox.getEditor().setStyle("-fx-prompt-text-fill: black; -fx-text-fill: black; -fx-font-weight: bold;");

        // 2. Escuchamos cada tecla presionada
        comboBox.getEditor().textProperty().addListener((observable, oldValue, newValue) -> {
            // Evitamos buscar si el texto coincide exactamente con un elemento seleccionado (evita bucles)
            T seleccionado = comboBox.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                String textoSeleccionado = comboBox.getConverter().toString(seleccionado);
                if (textoSeleccionado != null && textoSeleccionado.equals(newValue)) {
                    return;
                }
            }

            // Aplicamos el "colador"
            datosFiltrados.setPredicate(item -> {
                if (newValue == null || newValue.trim().isEmpty()) return true;
                return filtro.test(item, newValue.toLowerCase());
            });

            // Mostramos u ocultamos la lista dinámicamente
            Platform.runLater(() -> {
                if (newValue != null && !newValue.isEmpty() && !datosFiltrados.isEmpty()) {
                    comboBox.show();
                } else {
                    comboBox.hide();
                }
                // Mantenemos el cursor al final de la palabra para que no salte incómodamente
                comboBox.getEditor().positionCaret(comboBox.getEditor().getText().length());
            });
        });
    }

    // --- MÉTODOS DE DATOS ---
    private void cargarClientes() {
        ObservableList<Cliente> listaOriginal = FXCollections.observableArrayList(clienteDAO.obtenerTodos());

        // El Converter traduce el objeto Cliente a Texto para mostrarlo, y de Texto a Cliente al seleccionarlo
        cmbCliente.setConverter(new javafx.util.StringConverter<Cliente>() {
            @Override
            public String toString(Cliente c) {
                return c == null ? "" : c.getNombreEmpresa();
            }
            @Override
            public Cliente fromString(String string) {
                return listaOriginal.stream()
                        .filter(c -> c.getNombreEmpresa().equals(string))
                        .findFirst().orElse(null);
            }
        });

        // Aplicamos el buscador filtrando solo por nombre de empresa
        configurarBuscadorComboBox(cmbCliente, listaOriginal, (cliente, texto) -> 
            cliente.getNombreEmpresa() != null && cliente.getNombreEmpresa().toLowerCase().contains(texto)
        );
    }

    private void cargarServicios() {
        ObservableList<Servicio> listaOriginal = FXCollections.observableArrayList(servicioDAO.listarTodos());

        // Cómo se ven los items dentro de la lista
        cmbServicios.setCellFactory(param -> new ListCell<Servicio>() {
            @Override
            protected void updateItem(Servicio servicio, boolean empty) {
                super.updateItem(servicio, empty);
                if (empty || servicio == null) {
                    setText(null);
                } else {
                    setText(servicio.getNombre() + " (" + servicio.getCategoria() + ")");
                }
            }
        });

        // Converter
        cmbServicios.setConverter(new javafx.util.StringConverter<Servicio>() {
            @Override
            public String toString(Servicio servicio) {
                return servicio == null ? "" : servicio.getNombre() + " (" + servicio.getCategoria() + ")";
            }
            @Override
            public Servicio fromString(String string) {
                return listaOriginal.stream()
                        .filter(s -> (s.getNombre() + " (" + s.getCategoria() + ")").equals(string))
                        .findFirst().orElse(null);
            }
        });

        // Aplicamos el buscador filtrando por NOMBRE o CATEGORÍA
        configurarBuscadorComboBox(cmbServicios, listaOriginal, (servicio, texto) -> {
            boolean coincideNombre = servicio.getNombre() != null && servicio.getNombre().toLowerCase().contains(texto);
            boolean coincideCategoria = servicio.getCategoria() != null && servicio.getCategoria().toLowerCase().contains(texto);
            return coincideNombre || coincideCategoria;
        });

        // Acción al seleccionar: si encuentran un servicio real, autocompletan el precio
        cmbServicios.setOnAction(e -> {
            Servicio s = cmbServicios.getValue();
            if (s != null) {
                txtPrecio.setText(String.valueOf((long) s.getPrecioSugerido()));
            } else {
                txtPrecio.clear(); // Si escriben algo que no existe, se borra el precio
            }
        });
    }

    private void cargarHistorial() {
        listaHistorial = FXCollections.observableArrayList(ventaDAO.obtenerTodas());
        tblHistorial.setItems(listaHistorial);
    }

    private void cargarDetallesDeVentaSeleccionada(int ventaId) {
        ObservableList<DetalleVenta> detalles = FXCollections.observableArrayList(detalleVentaDAO.listarPorVenta(ventaId));
        tblDetalleHistorial.setItems(detalles);
    }

    @FXML
    private void agregarAlCarrito() {
        if (txtCantidad.getText().trim().isEmpty() || txtPrecio.getText().trim().isEmpty()) {
            mostrarAlerta("Llene cantidad y precio.", Alert.AlertType.WARNING);
            return;
        }

        Servicio s = cmbServicios.getValue();
        if (s == null) { 
            mostrarAlerta("Seleccione un servicio válido de la lista.", Alert.AlertType.WARNING); 
            return; 
        }

        try {
            int cantidad = (int) FormatoUtil.obtenerValor(txtCantidad);
            double precio = FormatoUtil.obtenerValor(txtPrecio);

            DetalleVenta d = new DetalleVenta();
            d.setServicioId(s.getId());
            d.setNombreServicio(s.getNombre());
            d.setCantidad(cantidad);
            d.setPrecioUnitario(precio);
            carrito.add(d);
            
            actualizarTotal();
            txtCantidad.clear();
            txtPrecio.clear();
            
            // Importante al usar ComboBox Editable: Limpiar también el editor de texto
            cmbServicios.getSelectionModel().clearSelection();
            cmbServicios.getEditor().clear(); 

        } catch (NumberFormatException e) {
            mostrarAlerta("Formato de número incorrecto en cantidad o precio.", Alert.AlertType.WARNING);
        }
    }

    private void actualizarTotal() {
        double total = carrito.stream().mapToDouble(d -> d.getCantidad() * d.getPrecioUnitario()).sum();
        
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols();
        simbolos.setGroupingSeparator('.');
        DecimalFormat formato = new DecimalFormat("#,###", simbolos);
        lblTotal.setText("Total: $" + formato.format(total));
    }

    @FXML
    private void limpiarFormulario() {
        txtCantidad.clear();
        txtPrecio.clear();
        txtMontoRecibido.clear();
        txtDetalle.clear();
        
        cmbCliente.getSelectionModel().clearSelection();
        cmbCliente.getEditor().clear(); // Limpia la caja de texto predictiva
        
        cmbServicios.getSelectionModel().clearSelection();
        cmbServicios.getEditor().clear(); // Limpia la caja de texto predictiva
        
        carrito.clear();
        lblTotal.setText("Total: $0");
    }

    @FXML
    private void finalizarVenta() {
        if (cmbCliente.getValue() == null) {
            mostrarAlerta("Seleccione un cliente válido.", Alert.AlertType.WARNING);
            return;
        }
        if (carrito.isEmpty()) {
            mostrarAlerta("El carrito está vacío.", Alert.AlertType.WARNING);
            return;
        }

        double total = carrito.stream().mapToDouble(d -> d.getCantidad() * d.getPrecioUnitario()).sum();
        double montoRecibido = 0.0;
        
        if (!txtMontoRecibido.getText().trim().isEmpty()) {
            try {
                montoRecibido = FormatoUtil.obtenerValor(txtMontoRecibido);
            } catch (NumberFormatException e) {
                mostrarAlerta("El monto recibido debe ser un número.", Alert.AlertType.WARNING);
                return;
            }
        }

        if (montoRecibido > total) {
            mostrarAlerta("El monto recibido no puede ser mayor al total de la venta ($" + total + ").", Alert.AlertType.WARNING);
            return;
        }

        LocalDate fechaSeleccionada = dpFechaVenta.getValue() != null ? dpFechaVenta.getValue() : LocalDate.now();

        Venta v = new Venta();
        v.setClienteId(cmbCliente.getValue().getId());
        v.setDescripcion("Venta de " + carrito.size() + " items");
        v.setMontoTotal(total);
        v.setMontoRecibido(montoRecibido);
        v.setFecha(fechaSeleccionada);
        v.setDetalle(txtDetalle.getText());

        int idVenta = ventaDAO.insertar(v);
        if (idVenta == -1) {
            mostrarAlerta("Error al registrar la venta en la BD.", Alert.AlertType.ERROR);
            return;
        }

        for (DetalleVenta d : carrito) {
            d.setVentaId(idVenta);
            detalleVentaDAO.insertar(d);
        }

        if (montoRecibido > 0) {
            Pago p = new Pago(idVenta, montoRecibido, fechaSeleccionada);
            pagoDAO.insertar(p);
        }

        limpiarFormulario();
        mostrarAlerta("Venta finalizada con éxito.", Alert.AlertType.INFORMATION);
    }

    private void mostrarAlerta(String mensaje, Alert.AlertType tipo) {
        Alert alert = new Alert(tipo);
        alert.setTitle("Informacion");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }

    private <T> void configurarColumnaDinero(TableColumn<T, Double> columna) {
        columna.setCellFactory(col -> new TableCell<T, Double>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    DecimalFormatSymbols simbolos = new DecimalFormatSymbols();
                    simbolos.setGroupingSeparator('.');
                    DecimalFormat formato = new DecimalFormat("#,###", simbolos);
                    setText("$ " + formato.format(item));
                }
            }
        });
    }
}
