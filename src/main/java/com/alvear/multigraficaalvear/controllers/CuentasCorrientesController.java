package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TableCell;
import javafx.scene.control.cell.PropertyValueFactory;
import com.alvear.multigraficaalvear.utils.FormatoUtil;

import java.net.URL;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

public class CuentasCorrientesController implements Initializable {

    // --- TABLA MAESTRA (VENTAS) ---
    @FXML private TableView<Venta> tblVentas;
    @FXML private TableColumn<Venta, Integer> colIdVenta;
    @FXML private TableColumn<Venta, String> colCliente; 
    @FXML private TableColumn<Venta, Double> colTotal;
    @FXML private TableColumn<Venta, Double> colRecibido;
    @FXML private TableColumn<Venta, Double> colSaldoPendiente;
    
    // --- TABLA DETALLE (PAGOS) ---
    @FXML private TableView<Pago> tblPagos;
    @FXML private TableColumn<Pago, String> colPagoFecha;
    @FXML private TableColumn<Pago, Double> colPagoMonto;

    // --- CONTROLES DE PAGO ---
    @FXML private DatePicker dpFechaPago; // Nuevo DatePicker
    @FXML private TextField txtMontoPagar;
    @FXML private Button btnRegistrarPago;

    private final VentaDAO ventaDAO;
    private final PagoDAO pagoDAO;
    private ObservableList<Venta> listaVentasImpagas;

    public CuentasCorrientesController() {
        this.ventaDAO = new VentaDAO();
        this.pagoDAO = new PagoDAO();
    }

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        colIdVenta.setCellValueFactory(new PropertyValueFactory<>("id"));
        colCliente.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getNombreCliente()));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("montoTotal"));
        colRecibido.setCellValueFactory(new PropertyValueFactory<>("montoRecibido"));
        colSaldoPendiente.setCellValueFactory(cellData -> {
            double saldo = cellData.getValue().getMontoTotal() - cellData.getValue().getMontoRecibido();
            return new SimpleDoubleProperty(saldo).asObject();
        });

        colPagoFecha.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFecha().toString()));
        colPagoMonto.setCellValueFactory(new PropertyValueFactory<>("montoPagado"));

        configurarColumnaDinero(colTotal);
        configurarColumnaDinero(colRecibido);
        configurarColumnaDinero(colSaldoPendiente);
        configurarColumnaDinero(colPagoMonto);

        tblVentas.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                cargarHistorialDePagos(newSel.getId());
            } else {
                tblPagos.getItems().clear();
            }
        });

        cargarTabla();
        FormatoUtil.aplicarFormatoNumerico(txtMontoPagar);
        
        // Seteamos la fecha de hoy por defecto al iniciar
        dpFechaPago.setValue(LocalDate.now());

        // Restringir el DatePicker para que no permita seleccionar fechas futuras
        dpFechaPago.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (date.isAfter(LocalDate.now())) {
                    setDisable(true);
                    setStyle("-fx-background-color: #e0e0e0;"); // Color gris para los días bloqueados
                }
            }
        });
    }

    private void cargarTabla() {
        listaVentasImpagas = FXCollections.observableArrayList(
                ventaDAO.obtenerTodas().stream()
                        .filter(v -> v.getMontoTotal() > v.getMontoRecibido())
                        .collect(Collectors.toList())
        );
        tblVentas.setItems(listaVentasImpagas);
    }

    private void cargarHistorialDePagos(int ventaId) {
        ObservableList<Pago> listaPagos = FXCollections.observableArrayList(pagoDAO.obtenerPorVenta(ventaId));
        tblPagos.setItems(listaPagos);
    }

    @FXML
    private void registrarPago() {
        Venta ventaSeleccionada = tblVentas.getSelectionModel().getSelectedItem();
        if (ventaSeleccionada == null) {
            mostrarAlerta("Por favor, seleccione una cuenta de la tabla.", Alert.AlertType.WARNING);
            return;
        }

        double montoPagar;
        try {
            montoPagar = FormatoUtil.obtenerValor(txtMontoPagar);
        } catch (NumberFormatException e) {
            mostrarAlerta("El monto a pagar debe ser un numero valido.", Alert.AlertType.WARNING);
            return;
        }

        if (montoPagar <= 0) {
            mostrarAlerta("El monto a pagar debe ser mayor a 0.", Alert.AlertType.WARNING);
            return;
        }

        double saldoPendiente = ventaSeleccionada.getMontoTotal() - ventaSeleccionada.getMontoRecibido();
        if (montoPagar > saldoPendiente) {
            mostrarAlerta("El monto a pagar no puede superar el saldo pendiente ($" + saldoPendiente + ").", Alert.AlertType.WARNING);
            return;
        }

        // Tomamos la fecha del DatePicker (si lo borraron, forzamos a hoy para que no explote)
        LocalDate fechaSeleccionada = dpFechaPago.getValue() != null ? dpFechaPago.getValue() : LocalDate.now();

        Pago pago = new Pago();
        pago.setVentaId(ventaSeleccionada.getId());
        pago.setMontoPagado(montoPagar);
        pago.setFecha(fechaSeleccionada);
        pagoDAO.insertar(pago);

        ventaSeleccionada.setMontoRecibido(ventaSeleccionada.getMontoRecibido() + montoPagar);
        ventaDAO.actualizar(ventaSeleccionada);

        txtMontoPagar.clear();
        dpFechaPago.setValue(LocalDate.now()); // Reseteamos el calendario a hoy
        
        int idVentaActual = ventaSeleccionada.getId();
        cargarTabla();
        cargarHistorialDePagos(idVentaActual);
        
        mostrarAlerta("Pago registrado correctamente.", Alert.AlertType.INFORMATION);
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