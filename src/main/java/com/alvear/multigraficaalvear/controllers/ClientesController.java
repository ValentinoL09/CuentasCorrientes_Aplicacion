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
import javafx.scene.control.*;

import java.net.URL;
import java.util.ResourceBundle;

public class ClientesController implements Initializable {

    // --- CAMPOS DE TEXTO Y CONTROLES ---
    @FXML private TextField txtNombreEmpresa;
    @FXML private TextField txtEncargado;
    @FXML private TextField txtTelefono;
    @FXML private TextField txtTelefonoAlternativo;
    @FXML private TextField txtCuit;
    @FXML private TextField txtCorreo;
    @FXML private TextField txtBuscar; 
    @FXML private ComboBox<AccionHistorial> cmbHistorial; // Nuevo

    @FXML private Button btnGuardar;
    @FXML private Button btnModificar;
    @FXML private Button btnEliminar;
    @FXML private Button btnDeshacer; // Nuevo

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
    
    // Lista para guardar el historial temporal (Patrón Comando)
    private ObservableList<AccionHistorial> listaHistorialAcciones = FXCollections.observableArrayList();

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
        cmbHistorial.setItems(listaHistorialAcciones);

        cmbHistorial.setButtonCell(new ListCell<AccionHistorial>() {
            @Override
            protected void updateItem(AccionHistorial item, boolean empty) {
                super.updateItem(item, empty);
                
                setStyle("-fx-text-fill: black; -fx-font-weight: bold;"); 
                
                if (empty || item == null) {
                    setText(cmbHistorial.getPromptText());
                } else {
                    setText(item.descripcion);
                }
            }
        });

        FormatoUtil.aplicarFormatoMayusculas(txtNombreEmpresa);
        FormatoUtil.aplicarFormatoMayusculas(txtEncargado);

        txtBuscar.textProperty().addListener((observable, valorViejo, valorNuevo) -> filtrarTabla(valorNuevo));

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
        filtrarTabla(txtBuscar.getText());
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
        if (nombreEmpresa.isEmpty()) { mostrarAlerta("El Nombre de la Empresa es obligatorio."); return; }

        if (listaClientes.stream().anyMatch(c -> c.getNombreEmpresa().equalsIgnoreCase(nombreEmpresa))) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Cliente duplicado");
            alert.setHeaderText(null);
            alert.setContentText("Ya existe un cliente registrado con la empresa \"" + nombreEmpresa + "\". ¿Desea continuar de todas formas?");
            ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
            ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
            alert.getButtonTypes().setAll(btnSi, btnNo);
            if (alert.showAndWait().orElse(btnNo) == btnNo) return; 
        }

        Cliente cliente = new Cliente();
        cliente.setNombreEmpresa(nombreEmpresa);
        cliente.setEncargado(txtEncargado.getText().trim());
        cliente.setTelefono(txtTelefono.getText().trim());
        cliente.setTelefonoAlternativo(txtTelefonoAlternativo.getText().trim());
        cliente.setCuit(txtCuit.getText().trim());
        cliente.setCorreo(txtCorreo.getText().trim());

        boolean exito = clienteDAO.insertar(cliente); // Esto ahora le setea el ID al objeto cliente
        
        if (exito) {
            // REGISTRAMOS LA ACCIÓN PARA DESHACER
            registrarAccion(TipoAccion.AGREGAR, null, clonarCliente(cliente), "Agregado: " + cliente.getNombreEmpresa());
            
            limpiarCampos();
            cargarTabla();
            mostrarAlerta("Cliente guardado correctamente.");
        }
    }

    @FXML
    private void modificarCliente() {
        Cliente clienteSeleccionado = tblClientes.getSelectionModel().getSelectedItem();
        if (clienteSeleccionado != null) {
            String nombreEmpresa = txtNombreEmpresa.getText().trim();
            if (nombreEmpresa.isEmpty()) { mostrarAlerta("El Nombre de la Empresa no puede estar vacío."); return; }

            if (listaClientes.stream().anyMatch(c -> c.getNombreEmpresa().equalsIgnoreCase(nombreEmpresa) && c.getId() != clienteSeleccionado.getId())) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Cliente duplicado");
                alert.setHeaderText(null);
                alert.setContentText("Ya existe otro cliente con la empresa \"" + nombreEmpresa + "\". ¿Continuar?");
                ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                alert.getButtonTypes().setAll(btnSi, btnNo);
                if (alert.showAndWait().orElse(btnNo) == btnNo) return; 
            }

            // SACAMOS FOTO AL ESTADO ANTERIOR
            Cliente estadoAnterior = clonarCliente(clienteSeleccionado);

            clienteSeleccionado.setNombreEmpresa(nombreEmpresa);
            clienteSeleccionado.setEncargado(txtEncargado.getText().trim());
            clienteSeleccionado.setTelefono(txtTelefono.getText().trim());
            clienteSeleccionado.setTelefonoAlternativo(txtTelefonoAlternativo.getText().trim());
            clienteSeleccionado.setCuit(txtCuit.getText().trim());
            clienteSeleccionado.setCorreo(txtCorreo.getText().trim());

            boolean exito = clienteDAO.actualizar(clienteSeleccionado);
            if (exito) {
                // REGISTRAMOS LA ACCIÓN
                registrarAccion(TipoAccion.MODIFICAR, estadoAnterior, clonarCliente(clienteSeleccionado), "Actualizado: " + estadoAnterior.getNombreEmpresa());
                
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Cliente modificado correctamente.");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un cliente de la tabla.");
        }
    }

    @FXML
    private void eliminarCliente() {
        Cliente clienteSeleccionado = tblClientes.getSelectionModel().getSelectedItem();
        if (clienteSeleccionado != null) {
            
            // SACAMOS FOTO AL CLIENTE ANTES DE QUE MUERA
            Cliente estadoAnterior = clonarCliente(clienteSeleccionado);
            
            boolean exito = clienteDAO.eliminar(clienteSeleccionado.getId());
            if (exito) {
                // REGISTRAMOS LA ACCIÓN
                registrarAccion(TipoAccion.ELIMINAR, estadoAnterior, null, "Borrado: " + estadoAnterior.getNombreEmpresa());
                
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Cliente eliminado correctamente.");
            } else {
                mostrarAlerta("Error al eliminar. Verifique que no tenga ventas asociadas.");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un cliente de la tabla.");
        }
    }

    // --- LÓGICA DE LA MÁQUINA DEL TIEMPO (DESHACER) ---
    @FXML
    private void deshacerCambio() {
        AccionHistorial accion = cmbHistorial.getValue();
        if (accion == null) {
            mostrarAlerta("Seleccione del menú desplegable el cambio que desea deshacer.");
            return;
        }

        boolean exito = false;
        
        // Invertimos la acción
        if (accion.tipo == TipoAccion.AGREGAR) {
            // Si agregó, deshacer es Eliminar
            exito = clienteDAO.eliminar(accion.clienteNuevo.getId());
        } else if (accion.tipo == TipoAccion.MODIFICAR) {
            // Si modificó, deshacer es Actualizar restaurando la "foto" vieja
            exito = clienteDAO.actualizar(accion.clienteAnterior);
        } else if (accion.tipo == TipoAccion.ELIMINAR) {
            // Si eliminó, deshacer es Insertar forzando el ID viejo
            exito = clienteDAO.insertarConId(accion.clienteAnterior);
        }

        if (exito) {
            listaHistorialAcciones.remove(accion);
            cmbHistorial.getSelectionModel().clearSelection();
            limpiarCampos();
            cargarTabla();
            mostrarAlerta("El cambio ha sido deshecho y el registro restaurado.");
        } else {
            mostrarAlerta("Ocurrió un error al intentar deshacer el cambio.");
        }
    }

    private void registrarAccion(TipoAccion tipo, Cliente anterior, Cliente nuevo, String descripcion) {
        AccionHistorial nuevaAccion = new AccionHistorial(tipo, anterior, nuevo, descripcion);
        listaHistorialAcciones.add(0, nuevaAccion); // Se agrega arriba de todo
        
        // Mantenemos solo los últimos 5 cambios para no sobrecargar memoria
        if (listaHistorialAcciones.size() > 5) {
            listaHistorialAcciones.remove(5);
        }
        cmbHistorial.getSelectionModel().selectFirst();
    }

    // Función vital para sacar "Fotos" independientes y que la memoria no se pise sola
    private Cliente clonarCliente(Cliente c) {
        Cliente copia = new Cliente();
        copia.setId(c.getId());
        copia.setNombreEmpresa(c.getNombreEmpresa());
        copia.setEncargado(c.getEncargado());
        copia.setTelefono(c.getTelefono());
        copia.setTelefonoAlternativo(c.getTelefonoAlternativo());
        copia.setCuit(c.getCuit());
        copia.setCorreo(c.getCorreo());
        return copia;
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

    // --- CLASES AUXILIARES ---
    private enum TipoAccion { AGREGAR, MODIFICAR, ELIMINAR }

    private class AccionHistorial {
        TipoAccion tipo;
        Cliente clienteAnterior;
        Cliente clienteNuevo;
        String descripcion;

        public AccionHistorial(TipoAccion tipo, Cliente anterior, Cliente nuevo, String descripcion) {
            this.tipo = tipo;
            this.clienteAnterior = anterior;
            this.clienteNuevo = nuevo;
            this.descripcion = descripcion;
        }

        @Override
        public String toString() {
            return descripcion;
        }
    }
}