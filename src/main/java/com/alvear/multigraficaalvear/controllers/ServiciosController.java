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
    @FXML private TextField txtBuscar; 
    @FXML private ComboBox<AccionHistorial> cmbHistorial; // Nuevo

    @FXML private Button btnAgregar;
    @FXML private Button btnActualizar;
    @FXML private Button btnEliminar;
    @FXML private Button btnLimpiar;
    @FXML private Button btnDeshacer; // Nuevo
    
    @FXML private TableView<Servicio> tblServicios;
    @FXML private TableColumn<Servicio, Integer> colId;
    @FXML private TableColumn<Servicio, String> colNombre;
    @FXML private TableColumn<Servicio, String> colCategoria;
    @FXML private TableColumn<Servicio, Double> colPrecio;

    private final ServicioDAO servicioDAO;
    private ObservableList<Servicio> listaServicios;
    
    // Lista para guardar el historial
    private ObservableList<AccionHistorial> listaHistorialAcciones = FXCollections.observableArrayList();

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
                txtCategoria.setText(newSelection.getCategoria() != null ? newSelection.getCategoria() : "");
                txtPrecioSugerido.setText(String.valueOf((long) newSelection.getPrecioSugerido()));
            }
        });
        
        FormatoUtil.aplicarFormatoNumerico(txtPrecioSugerido); 
        FormatoUtil.aplicarFormatoMayusculas(txtNombre);
        FormatoUtil.aplicarFormatoMayusculas(txtCategoria);

        txtBuscar.textProperty().addListener((observable, valorViejo, valorNuevo) -> filtrarTabla(valorNuevo));

        cargarTabla();
        
        // --- CONFIGURACIÓN DEL COMBOBOX DEL HISTORIAL ---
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
        
        cmbHistorial.setConverter(new javafx.util.StringConverter<AccionHistorial>() {
            @Override
            public String toString(AccionHistorial accion) {
                return accion == null ? "" : accion.descripcion;
            }
            @Override
            public AccionHistorial fromString(String string) {
                return null;
            }
        });
    }

    private void cargarTabla() {
        listaServicios = FXCollections.observableArrayList(servicioDAO.listarTodos());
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

            if (listaServicios.stream().anyMatch(s -> s.getNombre().equalsIgnoreCase(nombreIngresado))) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Servicio duplicado");
                alert.setHeaderText(null);
                alert.setContentText("Ya existe un servicio registrado con el nombre \"" + nombreIngresado + "\". ¿Desea continuar de todas formas?");
                ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                alert.getButtonTypes().setAll(btnSi, btnNo);
                if (alert.showAndWait().orElse(btnNo) == btnNo) return; 
            }

            double precio = FormatoUtil.obtenerValor(txtPrecioSugerido);
            
            Servicio servicio = new Servicio();
            servicio.setNombre(nombreIngresado);
            servicio.setCategoria(txtCategoria.getText().trim());
            servicio.setPrecioSugerido(precio);

            boolean exito = servicioDAO.insertar(servicio);
            
            if(exito) {
                registrarAccion(TipoAccion.AGREGAR, null, clonarServicio(servicio), "Agregado: " + servicio.getNombre());
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Servicio agregado correctamente.");
            }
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

                if (listaServicios.stream().anyMatch(s -> s.getNombre().equalsIgnoreCase(nombreIngresado) && s.getId() != servicioSeleccionado.getId())) {
                    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                    alert.setTitle("Servicio duplicado");
                    alert.setHeaderText(null);
                    alert.setContentText("Ya existe otro servicio con el nombre \"" + nombreIngresado + "\". ¿Continuar?");
                    ButtonType btnSi = new ButtonType("Sí, continuar", ButtonType.OK.getButtonData());
                    ButtonType btnNo = new ButtonType("No, cancelar", ButtonType.CANCEL.getButtonData());
                    alert.getButtonTypes().setAll(btnSi, btnNo);
                    if (alert.showAndWait().orElse(btnNo) == btnNo) return; 
                }
                
                // Sacamos FOTO antes de modificar
                Servicio estadoAnterior = clonarServicio(servicioSeleccionado);

                double precio = FormatoUtil.obtenerValor(txtPrecioSugerido);
                
                servicioSeleccionado.setNombre(nombreIngresado);
                servicioSeleccionado.setCategoria(txtCategoria.getText().trim());
                servicioSeleccionado.setPrecioSugerido(precio);

                boolean exito = servicioDAO.actualizar(servicioSeleccionado);
                
                if (exito) {
                    registrarAccion(TipoAccion.MODIFICAR, estadoAnterior, clonarServicio(servicioSeleccionado), "Actualizado: " + estadoAnterior.getNombre());
                    limpiarCampos();
                    cargarTabla();
                    mostrarAlerta("Servicio actualizado correctamente.");
                }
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
            
            // Sacamos FOTO antes de eliminar
            Servicio estadoAnterior = clonarServicio(servicioSeleccionado);
            
            boolean exito = servicioDAO.eliminar(servicioSeleccionado.getId());
            
            if (exito) {
                registrarAccion(TipoAccion.ELIMINAR, estadoAnterior, null, "Borrado: " + estadoAnterior.getNombre());
                limpiarCampos();
                cargarTabla();
                mostrarAlerta("Servicio eliminado correctamente.");
            } else {
                mostrarAlerta("Error al eliminar el servicio.");
            }
        } else {
            mostrarAlerta("Por favor, seleccione un servicio de la tabla.");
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
        
        if (accion.tipo == TipoAccion.AGREGAR) {
            exito = servicioDAO.eliminar(accion.servicioNuevo.getId());
        } else if (accion.tipo == TipoAccion.MODIFICAR) {
            exito = servicioDAO.actualizar(accion.servicioAnterior);
        } else if (accion.tipo == TipoAccion.ELIMINAR) {
            exito = servicioDAO.insertarConId(accion.servicioAnterior);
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

    private void registrarAccion(TipoAccion tipo, Servicio anterior, Servicio nuevo, String descripcion) {
        AccionHistorial nuevaAccion = new AccionHistorial(tipo, anterior, nuevo, descripcion);
        listaHistorialAcciones.add(0, nuevaAccion); 
        
        if (listaHistorialAcciones.size() > 5) {
            listaHistorialAcciones.remove(5);
        }
        cmbHistorial.getSelectionModel().selectFirst();
    }

    private Servicio clonarServicio(Servicio s) {
        Servicio copia = new Servicio();
        copia.setId(s.getId());
        copia.setNombre(s.getNombre());
        copia.setCategoria(s.getCategoria());
        copia.setPrecioSugerido(s.getPrecioSugerido());
        return copia;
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

    // --- CLASES AUXILIARES ---
    private enum TipoAccion { AGREGAR, MODIFICAR, ELIMINAR }

    private class AccionHistorial {
        TipoAccion tipo;
        Servicio servicioAnterior;
        Servicio servicioNuevo;
        String descripcion;

        public AccionHistorial(TipoAccion tipo, Servicio anterior, Servicio nuevo, String descripcion) {
            this.tipo = tipo;
            this.servicioAnterior = anterior;
            this.servicioNuevo = nuevo;
            this.descripcion = descripcion;
        }

        @Override
        public String toString() {
            return descripcion;
        }
    }
}