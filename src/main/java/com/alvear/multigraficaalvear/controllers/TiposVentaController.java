package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.ventas.TiposVenta;
import java.sql.SQLException;
import com.alvear.multigraficaalvear.models.TipoVenta;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.net.URL;
import java.util.ResourceBundle;

public class TiposVentaController implements Initializable {

    @FXML
    private TextField txtNombre;
    @FXML
    private Button btnGuardar;
    @FXML
    private Button btnModificar;
    @FXML
    private Button btnEliminar;
    @FXML
    private TableView<TipoVenta> tblTiposVenta;
    @FXML
    private TableColumn<TipoVenta, Integer> colId;
    @FXML
    private TableColumn<TipoVenta, String> colNombre;

    private final TiposVenta tipos;
    private ObservableList<TipoVenta> listaTiposVenta;

    public TiposVentaController(TiposVenta tipos) {
        this.tipos = tipos;
    }

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));

        if (!cargarTabla()) mostrarAlerta("No se pudieron consultar los tipos de venta.");

        tblTiposVenta.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                txtNombre.setText(newSelection.getNombre());
            }
        });
    }

    private boolean cargarTabla() {
        try {
            listaTiposVenta = FXCollections.observableArrayList(tipos.obtenerTodos());
            tblTiposVenta.setItems(listaTiposVenta);
            return true;
        } catch (SQLException fallo) {
            tblTiposVenta.getItems().clear();
            return false;
        }
    }

    @FunctionalInterface
    private interface Cambio {
        void ejecutar() throws SQLException;
    }

    private void aplicar(Cambio cambio, String mensaje) {
        try {
            cambio.ejecutar();
            limpiarCampos();
            mostrarAlerta(cargarTabla() ? mensaje : "Cambio guardado. Volvé a abrir la lista para actualizarla.");
        } catch (SQLException fallo) {
            mostrarAlerta("No se pudo confirmar el cambio. Revisá la lista antes de reintentar.");
        }
    }

    @FXML
    private void guardarTipoVenta() {
        TipoVenta tipoVenta = new TipoVenta();
        tipoVenta.setNombre(txtNombre.getText());

        aplicar(() -> tipos.insertar(tipoVenta), "Tipo de venta guardado correctamente.");
    }

    @FXML
    private void modificarTipoVenta() {
        TipoVenta tipoSeleccionado = tblTiposVenta.getSelectionModel().getSelectedItem();
        if (tipoSeleccionado != null) {
            var editado = new TipoVenta();
            editado.setId(tipoSeleccionado.getId());
            editado.setNombre(txtNombre.getText());

            aplicar(() -> tipos.actualizar(editado), "Tipo de venta modificado correctamente.");
        } else {
            mostrarAlerta("Por favor, seleccione un tipo de venta de la tabla.");
        }
    }

    @FXML
    private void eliminarTipoVenta() {
        TipoVenta tipoSeleccionado = tblTiposVenta.getSelectionModel().getSelectedItem();
        if (tipoSeleccionado != null) {
            aplicar(() -> tipos.eliminar(tipoSeleccionado.getId()), "Tipo de venta eliminado correctamente.");
        } else {
            mostrarAlerta("Por favor, seleccione un tipo de venta de la tabla.");
        }
    }

    private void limpiarCampos() {
        txtNombre.clear();
        tblTiposVenta.getSelectionModel().clearSelection();
    }

    private void mostrarAlerta(String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Informacion");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
