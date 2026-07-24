package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.utils.FormatoUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.net.URL;
import java.util.ResourceBundle;

public class ClientesController implements Initializable {

    // --- CAMPOS DE TEXTO ---
    @FXML private TextField txtNombreEmpresa;
    @FXML private TextField txtEncargado;
    @FXML private TextField txtTelefono;
    @FXML private TextField txtTelefonoAlternativo;
    @FXML private TextField txtCuit;
    @FXML private TextField txtCorreo;
    @FXML private TextField txtBuscar; // El buscador que faltaba

    // --- BOTONES ---
    @FXML private Button btnGuardar;
    @FXML private Button btnModificar;
    @FXML private Button btnEliminar;

    // --- TABLA Y COLUMNAS ---
    @FXML private TableView<Cliente> tblClientes;
    @FXML private TableColumn<Cliente, Integer> colId;
    @FXML private TableColumn<Cliente, String> colNombreEmpresa;
    @FXML private TableColumn<Cliente, String> colEncargado;
    @FXML private TableColumn<Cliente, String> colTelefono;
    @FXML private TableColumn<Cliente, String> colTelefonoAlternativo;
    @FXML private TableColumn<Cliente, String> colCuit;
    @FXML private TableColumn<Cliente, String> colCorreo;

    private final ClienteDAO clienteDAO;
    private ObservableList<Cliente> listaClientes;

    public ClientesController() {
        this.clienteDAO = new ClienteDAO();
    }

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        colId.setCellValueFactory(cellData -> new javafx.beans.property.SimpleObjectProperty<>(cellData.getValue().getId()));
        colNombreEmpresa.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getNombreEmpresa()));
        colEncargado.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getEncargado()));
        colTelefono.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getTelefono()));
        colTelefonoAlternativo.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getTelefonoAlternativo()));
        colCuit.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getCuit()));
        colCorreo.setCellValueFactory(cellData -> new javafx.beans.property.SimpleStringProperty(cellData.getValue().getCorreo()));

        cargarTabla();

        FormatoUtil.aplicarFormatoMayusculas(txtNombreEmpresa);
        FormatoUtil.aplicarFormatoMayusculas(txtEncargado);

        // Escuchador del Buscador en tiempo real
        txtBuscar.textProperty().addListener((observable, valorViejo, valorNuevo) -> {
            filtrarTabla(valorNuevo);
        });

        // Escuchador para cuando hacen clic en la tabla
        tblClientes.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                txtNombreEmpresa.setText(newSelection.getNombreEmpresa());
                txtEncargado.setText(newSelection.getEncargado() != null ? newSelection.getEncargado() : "");
                txtTelefono.setText(newSelection.getTelefono());
                txtTelefonoAlternativo.setText(newSelection.getTelefonoAlternativo() != null ? newSelection.getTelefonoAlternativo() : "");
                txtCuit.setText(newSelection.getCuit());
                txtCorreo.setText(newSelection.getCorreo());
            }
        });
    }

    private void cargarTabla() {
        listaClientes = FXCollections.observableArrayList(clienteDAO.obtenerTodos());
        filtrarTabla(txtBuscar.getText()); // Mantiene el filtro actual al recargar
    }

    private void filtrarTabla(String filtro) {
        if (listaClientes == null) return;

        FilteredList<Cliente> datosFiltrados = new FilteredList<>(listaClientes, b -> true);

        if (filtro != null && !filtro.trim().isEmpty()) {
            String busqueda = filtro.toLowerCase();
            datosFiltrados.setPredicate(cliente -> {
                boolean coincideEmpresa = cliente.getNombreEmpresa() != null && cliente.getNombreEmpresa().toLowerCase().contains(busqueda);
                boolean coincideEncargado = cliente.getEncargado() != null && cliente.getEncargado().toLowerCase().contains(busqueda);
                
                return coincideEmpresa || coincideEncargado;
            });
        }

        SortedList<Cliente> datosOrdenados = new SortedList<>(datosFiltrados);
        datosOrdenados.comparatorProperty().bind(tblClientes.comparatorProperty());
        
        tblClientes.setItems(datosOrdenados);
        tblClientes.refresh();
    }

    @FXML
    private void guardarCliente() {
        String nombreEmpresa = txtNombreEmpresa.getText().trim();
        if (nombreEmpresa.isEmpty()) {
            mostrarAlerta("El Nombre de la Empresa es obligatorio.");
            return; 
        }

        boolean yaExiste = listaClientes.stream()
                .anyMatch(c -> c.getNombreEmpresa().equalsIgnoreCase(nombreEmpresa));

        if (yaExiste) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Cliente duplicado");
            alert.setHeaderText(null);
            alert.setContentText("Ya existe un cliente registrado con la empresa \"" + nombreEmpresa + "\". ¿Desea continuar de todas formas?");
            
            ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
            ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
            alert.getButtonTypes().setAll(btnSi, btnNo);

            java.util.Optional<ButtonType> resultado = alert.showAndWait();
            if (resultado.isPresent() && resultado.get() == btnNo) {
                return; 
            }
        }

        Cliente cliente = new Cliente();
        cliente.setNombreEmpresa(nombreEmpresa);
        cliente.setEncargado(txtEncargado.getText().trim());
        cliente.setTelefono(txtTelefono.getText().trim());
        cliente.setTelefonoAlternativo(txtTelefonoAlternativo.getText().trim());
        cliente.setCuit(txtCuit.getText().trim());
        cliente.setCorreo(txtCorreo.getText().trim());

        boolean exito = clienteDAO.insertar(cliente);
        
        if (exito) {
            limpiarCampos();
            cargarTabla();
            mostrarAlerta("Cliente guardado correctamente.");
        } else {
            mostrarAlerta("Error en la Base de Datos. Revisa la consola de VS Code para ver el error exacto.");
        }
    }

    @FXML
    private void modificarCliente() {
        Cliente clienteSeleccionado = tblClientes.getSelectionModel().getSelectedItem();
        if (clienteSeleccionado != null) {
            String nombreEmpresa = txtNombreEmpresa.getText().trim();
            if (nombreEmpresa.isEmpty()) {
                mostrarAlerta("El Nombre de la Empresa no puede estar vacío.");
                return;
            }

            boolean yaExiste = listaClientes.stream()
                    .anyMatch(c -> c.getNombreEmpresa().equalsIgnoreCase(nombreEmpresa) && c.getId() != clienteSeleccionado.getId());

            if (yaExiste) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Cliente duplicado");
                alert.setHeaderText(null);
                alert.setContentText("Ya existe otro cliente registrado con la empresa \"" + nombreEmpresa + "\". ¿Desea continuar de todas formas?");
                
                ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                alert.getButtonTypes().setAll(btnSi, btnNo);

                java.util.Optional<ButtonType> resultado = alert.showAndWait();
                if (resultado.isPresent() && resultado.get() == btnNo) {
                    return; 
                }
            }

            clienteSeleccionado.setNombreEmpresa(nombreEmpresa);
            clienteSeleccionado.setEncargado(txtEncargado.getText().trim());
            clienteSeleccionado.setTelefono(txtTelefono.getText().trim());
            clienteSeleccionado.setTelefonoAlternativo(txtTelefonoAlternativo.getText().trim());
            clienteSeleccionado.setCuit(txtCuit.getText().trim());
            clienteSeleccionado.setCorreo(txtCorreo.getText().trim());

            boolean exito = clienteDAO.actualizar(clienteSeleccionado);
            
            if (exito) {
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Cliente modificado correctamente.");
            } else {
                mostrarAlerta("Error al modificar en la Base de Datos. Revisa la consola.");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un cliente de la tabla.");
        }
    }

    @FXML
    private void eliminarCliente() {
        Cliente clienteSeleccionado = tblClientes.getSelectionModel().getSelectedItem();
        if (clienteSeleccionado != null) {
            boolean exito = clienteDAO.eliminar(clienteSeleccionado.getId());
            
            if (exito) {
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Cliente eliminado correctamente.");
            } else {
                mostrarAlerta("Error al eliminar en la Base de Datos (puede que tenga ventas asociadas).");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un cliente de la tabla.");
        }
    }

    @FXML
    private void limpiarCampos() {
        txtNombreEmpresa.clear();
        txtEncargado.clear();
        txtTelefono.clear();
        txtTelefonoAlternativo.clear();
        txtCuit.clear();
        txtCorreo.clear();
        txtBuscar.clear();
        tblClientes.getSelectionModel().clearSelection();
    }

    private void mostrarAlerta(String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Informacion");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}