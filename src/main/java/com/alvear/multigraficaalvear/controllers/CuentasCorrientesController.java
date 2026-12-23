package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class CuentasCorrientesController {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML private TextField txtBuscar;
    @FXML private CheckBox chkSaldadas;
    @FXML private TableView<Venta> tblVentas;
    @FXML private TableColumn<Venta, Integer> colIdVenta;
    @FXML private TableColumn<Venta, LocalDate> colFecha;
    @FXML private TableColumn<Venta, String> colCliente;
    @FXML private TableColumn<Venta, Double> colTotal, colRecibido, colSaldoPendiente;
    @FXML private Label lblHistorial, lblSinPagos;
    @FXML private TableView<Pago> tblPagos;
    @FXML private TableColumn<Pago, Integer> colPagoId;
    @FXML private TableColumn<Pago, LocalDate> colPagoFecha;
    @FXML private TableColumn<Pago, Double> colPagoMonto;
    @FXML private Button btnEditarPago;
    @FXML private HBox panelPago;
    @FXML private DatePicker dpFechaPago;
    @FXML private TextField txtMontoPagar;

    private final VentaDAO ventaDAO = new VentaDAO();
    private final PagoDAO pagoDAO = new PagoDAO();
    private List<Venta> ventas = List.of();
    private Integer clienteInicio;

    @FXML
    private void initialize() {
        colIdVenta.setCellValueFactory(new PropertyValueFactory<>("id"));
        colCliente.setCellValueFactory(new PropertyValueFactory<>("nombreCliente"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("montoTotal"));
        colRecibido.setCellValueFactory(new PropertyValueFactory<>("montoRecibido"));
        colSaldoPendiente.setCellValueFactory(new PropertyValueFactory<>("saldoPendiente"));
        colPagoId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colPagoMonto.setCellValueFactory(new PropertyValueFactory<>("montoPagado"));
        configurarFecha(colFecha);
        configurarFecha(colPagoFecha);
        FormatoUtil.configurarColumnaDinero(colTotal);
        FormatoUtil.configurarColumnaDinero(colRecibido);
        FormatoUtil.configurarColumnaDinero(colSaldoPendiente);
        FormatoUtil.configurarColumnaDinero(colPagoMonto);
        FormatoUtil.aplicarFormatoImporte(txtMontoPagar);

        btnEditarPago.disableProperty().bind(tblPagos.getSelectionModel().selectedItemProperty().isNull());
        panelPago.setDisable(true);
        dpFechaPago.setValue(LocalDate.now());
        dpFechaPago.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate dia, boolean vacio) {
                super.updateItem(dia, vacio);
                Venta venta = seleccionada();
                setDisable(vacio || dia == null || dia.isAfter(LocalDate.now())
                        || (venta != null && dia.isBefore(venta.getFecha())));
            }
        });
        tblVentas.getSelectionModel().selectedItemProperty().addListener((obs, antes, venta) -> mostrarPagos(venta));
        txtBuscar.textProperty().addListener((obs, antes, texto) -> {
            clienteInicio = null;
            filtrar(null);
        });
        chkSaldadas.selectedProperty().addListener((obs, antes, valor) -> filtrar(seleccionada()));
        recargar(null);
    }

    private <T> void configurarFecha(TableColumn<T, LocalDate> columna) {
        columna.setCellValueFactory(new PropertyValueFactory<>("fecha"));
        columna.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate fecha, boolean vacia) {
                super.updateItem(fecha, vacia);
                setText(vacia || fecha == null ? null : FECHA.format(fecha));
            }
        });
    }

    private Venta seleccionada() {
        return tblVentas.getSelectionModel().getSelectedItem();
    }

    private void recargar(Venta previa) {
        try {
            ventas = ventaDAO.obtenerTodas();
            filtrar(previa);
        } catch (SQLException e) {
            ventas = List.of();
            filtrar(null);
            error("No se pudo actualizar la lista. Vuelva a abrir Cuentas corrientes antes de continuar.", e);
        }
    }

    boolean hayPagoEnCurso() {
        return !panelPago.isDisabled() && !txtMontoPagar.getText().isBlank();
    }

    void filtrarCliente(int id, String nombre) {
        txtBuscar.setText(nombre);
        clienteInicio = id;
        filtrar(null);
        if (tblVentas.getItems().size() == 1) tblVentas.getSelectionModel().selectFirst();
    }

    private void filtrar(Venta previa) {
        String filtro = txtBuscar.getText().strip().toLowerCase(Locale.ROOT);
        var visibles = ventas.stream()
                .filter(v -> chkSaldadas.isSelected() || v.getSaldoPendiente() > 0)
                .filter(v -> clienteInicio != null ? v.getClienteId() == clienteInicio
                        : v.getNombreCliente().toLowerCase(Locale.ROOT).contains(filtro)
                        || Integer.toString(v.getId()).equals(filtro)).toList();
        tblVentas.getSelectionModel().clearSelection();
        tblVentas.setItems(FXCollections.observableArrayList(visibles));
        if (previa != null) {
            visibles.stream().filter(v -> v.getId() == previa.getId()).findFirst().ifPresent(v -> {
                tblVentas.getSelectionModel().select(v);
                tblVentas.scrollTo(v);
            });
        }
    }

    private void mostrarPagos(Venta venta) {
        tblPagos.getSelectionModel().clearSelection();
        tblPagos.getItems().clear();
        panelPago.setDisable(true);
        txtMontoPagar.clear();
        dpFechaPago.setValue(LocalDate.now());
        lblHistorial.setText("Historial de pagos");
        lblSinPagos.setText("Seleccioná una venta para ver sus pagos.");
        if (venta == null) return;

        lblHistorial.setText("Pagos de la venta Nº " + venta.getId()
                + (venta.getSaldoPendiente() == 0 ? "  ·  Saldada" : ""));
        lblSinPagos.setText("Esta venta todavía no tiene pagos registrados.");
        try {
            tblPagos.getItems().setAll(pagoDAO.obtenerPorVenta(venta.getId()));
            panelPago.setDisable(venta.getSaldoPendiente() <= 0);
        } catch (SQLException e) {
            lblSinPagos.setText("No se pudo consultar el historial.");
            error("No se pudieron cargar los pagos de esta venta.", e);
        }
    }

    @FXML
    private void registrarPago() {
        Venta venta = seleccionada();
        if (venta == null || panelPago.isDisabled()) return;
        try {
            double monto = FormatoUtil.obtenerValor(txtMontoPagar);
            pagoDAO.registrar(venta, new Pago(venta.getId(), monto, dpFechaPago.getValue()));
        } catch (IllegalArgumentException e) {
            aviso(e.getMessage());
            return;
        } catch (IllegalStateException e) {
            recargar(venta);
            aviso(e.getMessage());
            return;
        } catch (SQLException e) {
            error("No se pudo confirmar el pago. Revise el historial antes de reintentar.", e);
            return;
        }
        recargar(venta);
        informar("Pago registrado correctamente.");
    }

    @FXML
    private void editarPago() {
        Venta venta = seleccionada();
        Pago pago = tblPagos.getSelectionModel().getSelectedItem();
        if (venta == null || pago == null) return;

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.initOwner(tblVentas.getScene().getWindow());
        dialogo.setTitle("Modificar pago");
        dialogo.getDialogPane().getStylesheets().add(
                getClass().getResource("/com/alvear/multigraficaalvear/css/styles.css").toExternalForm());
        dialogo.getDialogPane().getStyleClass().add("dialogo-pago");
        dialogo.setHeaderText(venta.getNombreCliente() + "  ·  Venta Nº " + venta.getId());
        ButtonType guardar = new ButtonType("Guardar cambio", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);
        var boton = dialogo.getDialogPane().lookupButton(guardar);
        boton.setDisable(true);

        TextField importe = new TextField(Importes.formato(pago.getMontoPagado()));
        importe.setId("txtNuevoMonto");
        importe.getStyleClass().add("input-form");
        Label resultado = new Label("Ingresá el importe correcto del pago.");
        resultado.setWrapText(true);
        resultado.setMinHeight(48);
        Label datos = new Label("Pago Nº " + pago.getId() + " del " + FECHA.format(pago.getFecha())
                + " por $ " + importe.getText());
        Label etiqueta = new Label("Nuevo monto del pago ($)");
        etiqueta.setLabelFor(importe);
        VBox campos = new VBox(9, datos, etiqueta, importe, resultado);
        campos.setPrefWidth(425);
        dialogo.getDialogPane().setContent(campos);
        importe.textProperty().addListener((obs, previo, actual) -> {
            boton.setDisable(true);
            try {
                double nuevo = FormatoUtil.obtenerValor(importe);
                double recibido = venta.recibidoConCambio(pago.getMontoPagado(), nuevo);
                double saldo = (Importes.centavos(venta.getMontoTotal()) - Importes.centavos(recibido)) / 100.0;
                resultado.getStyleClass().setAll("label", "resultado");
                resultado.setText("Total pagado  $ " + Importes.formato(recibido)
                        + "\nSaldo pendiente  $ " + Importes.formato(saldo));
                boton.setDisable(nuevo == pago.getMontoPagado());
            } catch (IllegalArgumentException e) {
                resultado.getStyleClass().setAll("label", "aviso");
                resultado.setText(e.getMessage());
            }
        });
        dialogo.setOnShown(event -> Platform.runLater(() -> {
            importe.requestFocus();
            importe.selectAll();
        }));
        if (dialogo.showAndWait().orElse(ButtonType.CANCEL) != guardar) return;

        try {
            pagoDAO.corregirMonto(venta, pago, FormatoUtil.obtenerValor(importe));
        } catch (IllegalArgumentException | IllegalStateException e) {
            recargar(venta);
            aviso(e.getMessage());
            return;
        } catch (SQLException e) {
            error("No se pudo confirmar la corrección. Revise el historial antes de reintentar.", e);
            return;
        }
        recargar(venta);
        informar("Pago actualizado. Se conservó la fecha original.");
    }

    private void error(String mensaje, SQLException e) {
        e.printStackTrace();
        new Alert(Alert.AlertType.ERROR, mensaje).showAndWait();
    }

    private void aviso(String mensaje) {
        new Alert(Alert.AlertType.WARNING, mensaje).showAndWait();
    }

    private void informar(String mensaje) {
        new Alert(Alert.AlertType.INFORMATION, mensaje).showAndWait();
    }
}
