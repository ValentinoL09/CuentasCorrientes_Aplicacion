package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ServicioDAO;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.utils.FormatoUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.net.URL;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ResourceBundle;

public class ServiciosController implements Initializable {

    @FXML private TextField txtNombre;
    @FXML private TextField txtCategoria;
    @FXML private TextField txtPrecioSugerido;
    
    // Nuestro nuevo buscador
    @FXML private TextField txtBuscar; 
    
    @FXML private Button btnAgregar;
    @FXML private Button btnActualizar;
    @FXML private Button btnEliminar;
    @FXML private Button btnLimpiar;
    
    @FXML private TableView<Servicio> tblServicios;
    @FXML private TableColumn<Servicio, Integer> colId;
    @FXML private TableColumn<Servicio, String> colNombre;
    @FXML private TableColumn<Servicio, String> colCategoria;
    @FXML private TableColumn<Servicio, Double> colPrecio;

    private final ServicioDAO servicioDAO;
    private ObservableList<Servicio> listaServicios;

    public ServiciosController() {
        this.servicioDAO = new ServicioDAO();
    }

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colCategoria.setCellValueFactory(new PropertyValueFactory<>("categoria"));
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precioSugerido"));

        configurarColumnaDinero(colPrecio);

        tblServicios.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                txtNombre.setText(newSelection.getNombre());
                txtCategoria.setText(newSelection.getCategoria());
                txtPrecioSugerido.setText(String.valueOf((long) newSelection.getPrecioSugerido()));
            }
        });
        
        FormatoUtil.aplicarFormatoNumerico(txtPrecioSugerido); 
        FormatoUtil.aplicarFormatoMayusculas(txtNombre);
        FormatoUtil.aplicarFormatoMayusculas(txtCategoria);

        // ESCUCHADOR DEL BUSCADOR
        txtBuscar.textProperty().addListener((observable, valorViejo, valorNuevo) -> {
            filtrarTabla(valorNuevo);
        });

        cargarTabla();
    }

    private void cargarTabla() {
        // Traemos datos frescos de la BD
        listaServicios = FXCollections.observableArrayList(servicioDAO.listarTodos());
        // Aplicamos el filtro que esté escrito en el buscador
        filtrarTabla(txtBuscar.getText());
    }

    private void filtrarTabla(String filtro) {
        if (listaServicios == null) return;

        FilteredList<Servicio> datosFiltrados = new FilteredList<>(listaServicios, b -> true);

        if (filtro != null && !filtro.trim().isEmpty()) {
            String busqueda = filtro.toLowerCase();
            datosFiltrados.setPredicate(servicio -> {
                boolean coincideNombre = servicio.getNombre() != null && servicio.getNombre().toLowerCase().contains(busqueda);
                boolean coincideCategoria = servicio.getCategoria() != null && servicio.getCategoria().toLowerCase().contains(busqueda);
                
                return coincideNombre || coincideCategoria;
            });
        }

        SortedList<Servicio> datosOrdenados = new SortedList<>(datosFiltrados);
        datosOrdenados.comparatorProperty().bind(tblServicios.comparatorProperty());
        
        tblServicios.setItems(datosOrdenados);
        tblServicios.refresh();
    }

    @FXML
    private void agregarServicio() {
        try {
            String nombreIngresado = txtNombre.getText().trim();
            if (nombreIngresado.isEmpty()) {
                mostrarAlerta("El nombre del servicio es obligatorio.");
                return;
            }

            // Validamos si ya existe un servicio con el mismo nombre
            boolean yaExiste = listaServicios.stream()
                    .anyMatch(s -> s.getNombre().equalsIgnoreCase(nombreIngresado));

            if (yaExiste) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Servicio duplicado");
                alert.setHeaderText(null);
                alert.setContentText("Ya existe un servicio registrado con el nombre \"" + nombreIngresado + "\". ¿Desea continuar de todas formas?");
                
                ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                alert.getButtonTypes().setAll(btnSi, btnNo);

                java.util.Optional<ButtonType> resultado = alert.showAndWait();
                if (resultado.isPresent() && resultado.get() == btnNo) {
                    return; // El usuario decidió cancelar
                }
            }

            double precio = FormatoUtil.obtenerValor(txtPrecioSugerido);
            
            Servicio servicio = new Servicio();
            servicio.setNombre(nombreIngresado);
            servicio.setCategoria(txtCategoria.getText().trim());
            servicio.setPrecioSugerido(precio);

            servicioDAO.insertar(servicio);
            limpiarCampos();
            cargarTabla();
            mostrarAlerta("Servicio agregado correctamente.");
        } catch (NumberFormatException e) {
            mostrarAlerta("El precio sugerido debe ser un número válido.");
        }
    }

    @FXML
    private void actualizarServicio() {
        Servicio servicioSeleccionado = tblServicios.getSelectionModel().getSelectedItem();
        if (servicioSeleccionado != null) {
            try {
                String nombreIngresado = txtNombre.getText().trim();
                if (nombreIngresado.isEmpty()) {
                    mostrarAlerta("El nombre del servicio no puede estar vacío.");
                    return;
                }

                // Validamos si ya existe OTRO servicio con el mismo nombre (excluyendo el que estamos editando)
                boolean yaExiste = listaServicios.stream()
                        .anyMatch(s -> s.getNombre().equalsIgnoreCase(nombreIngresado) && s.getId() != servicioSeleccionado.getId());

                if (yaExiste) {
                    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                    alert.setTitle("Servicio duplicado");
                    alert.setHeaderText(null);
                    alert.setContentText("Ya existe otro servicio registrado con el nombre \"" + nombreIngresado + "\". ¿Desea continuar de todas formas?");
                    
                    ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                    ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                    alert.getButtonTypes().setAll(btnSi, btnNo);

                    java.util.Optional<ButtonType> resultado = alert.showAndWait();
                    if (resultado.isPresent() && resultado.get() == btnNo) {
                        return; // El usuario decidió cancelar
                    }
                }

                double precio = FormatoUtil.obtenerValor(txtPrecioSugerido);
                
                servicioSeleccionado.setNombre(nombreIngresado);
                servicioSeleccionado.setCategoria(txtCategoria.getText().trim());
                servicioSeleccionado.setPrecioSugerido(precio);

                servicioDAO.actualizar(servicioSeleccionado);
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Servicio actualizado correctamente.");
            } catch (NumberFormatException e) {
                mostrarAlerta("El precio sugerido debe ser un número válido.");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un servicio de la tabla.");
        }
    }

    @FXML
    private void eliminarServicio() {
        Servicio servicioSeleccionado = tblServicios.getSelectionModel().getSelectedItem();
        if (servicioSeleccionado != null) {
            servicioDAO.eliminar(servicioSeleccionado.getId());
            limpiarCampos();
            cargarTabla();
            mostrarAlerta("Servicio eliminado correctamente.");
        } else {
            mostrarAlerta("Por favor, seleccione un servicio de la tabla.");
        }
    }

    @FXML
    private void limpiarCampos() {
        txtNombre.clear();
        txtCategoria.clear();
        txtPrecioSugerido.clear();
        txtBuscar.clear();
        tblServicios.getSelectionModel().clearSelection();
    }

    private void mostrarAlerta(String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Informacion");
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }

    // Método para los puntos en los precios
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