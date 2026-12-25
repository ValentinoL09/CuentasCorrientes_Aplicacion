package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.*;
import com.alvear.multigraficaalvear.controllers.EntradaHistorial.Estado;
import com.alvear.multigraficaalvear.models.*;
import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.utils.Importes;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.converter.LocalDateStringConverter;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

public class VentasController implements Formulario {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final PseudoClass ACTIVA = PseudoClass.getPseudoClass("activa");
    @FXML private ScrollPane vista;
    @FXML private StackPane iconoVentas;
    @FXML private VBox panelNuevaVenta;
    @FXML private HBox panelHistorial;
    @FXML private Button btnNavNuevaVenta, btnNavHistorial, btnMas, btnMenos, btnAgregar,
            btnUsarTotal, btnLimpiar, btnFinalizar;
    @FXML private ComboBox<Cliente> cmbCliente;
    @FXML private ComboBox<Servicio> cmbServicios;
    @FXML private DatePicker dpFechaVenta;
    @FXML private TextField txtCantidad, txtPrecio, txtDetalle, txtMontoRecibido, txtBuscar;
    @FXML private Label lblTotal, lblSaldo, lblEstado, lblCantidad, lblAviso;
    @FXML private Label histNumero, histCliente, histFecha, histEstado, histTotal, histRecibido, histSaldo;
    @FXML private TextArea histNota;
    @FXML private Label histResultados;
    @FXML private StackPane iconoBuscarHistorial;
    @FXML private RadioButton filtroTodas, filtroSinPagos, filtroParcial, filtroSaldadas;
    @FXML private Button limpiarHistorial;
    @FXML private TableView<DetalleVenta> tblCarrito, tblDetalleHistorial;
    @FXML private TableView<Venta> tblHistorial;

    private final ClienteDAO clienteDAO = new ClienteDAO();
    private final ServicioDAO servicioDAO = new ServicioDAO();
    private final VentaDAO ventaDAO = new VentaDAO();
    private final DetalleVentaDAO detalleDAO = new DetalleVentaDAO();
    private final ObservableList<DetalleVenta> carrito = FXCollections.observableArrayList();
    private List<EntradaHistorial> historial = List.of();
    private final ToggleGroup estadoHistorial = new ToggleGroup();
    private final Label sinVentas = texto("No hay ventas para mostrar.", "secundario");
    private boolean ajustandoFiltros;
    private Map<Integer,Long> saldos;
    private Map<Integer,Servicio> servicios = Map.of();
    private SelectorVenta<Cliente> cliente;
    private SelectorVenta<Servicio> servicio;
    private boolean recargando;
    private LocalDate fechaInicial;
    private long totalCentavos;

    @FXML private void initialize() {
        iconoVentas.getChildren().add(ComponentesInicio.icono("ventas-claro",26));
        for (Button b : List.of(btnAgregar,btnLimpiar,btnFinalizar)) b.setMinWidth(Region.USE_PREF_SIZE);
        btnNavNuevaVenta.setGraphic(trazo("mas"));
        btnNavHistorial.setGraphic(trazo("historial"));
        btnAgregar.setGraphic(trazo("mas"));
        btnMenos.setGraphic(trazo("menos"));
        btnMas.setGraphic(trazo("mas"));
        btnLimpiar.setGraphic(trazo("limpiar"));
        btnFinalizar.setGraphic(trazo("ok"));
        lblAviso.managedProperty().bind(lblAviso.visibleProperty());
        vista.heightProperty().addListener((o,a,b) -> {
            vista.pseudoClassStateChanged(PseudoClass.getPseudoClass("compacta"), b.doubleValue() < 670);
            tblCarrito.setFixedCellSize(b.doubleValue()<670 ? 49 : 58);
        });
        vista.widthProperty().addListener((o,a,b) -> {
            vista.pseudoClassStateChanged(PseudoClass.getPseudoClass("angosta"),b.doubleValue()<1100);
            cmbServicios.setPromptText(b.doubleValue()<1130?"Buscar servicio":"Buscar servicio o categoría");
        });
        configurarBuscadores();
        configurarCarrito();
        configurarHistorial();
        dpFechaVenta.setConverter(new LocalDateStringConverter(FECHA, FECHA));
        dpFechaVenta.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date,empty);
                setDisable(empty || date==null || date.isAfter(LocalDate.now()));
            }
        });
        dpFechaVenta.setOnAction(e -> actualizarCobro());
        FormatoUtil.aplicarFormatoImporte(txtPrecio);
        FormatoUtil.aplicarFormatoImporte(txtMontoRecibido);
        txtMontoRecibido.textProperty().addListener((o,a,b) -> actualizarCobro());
        txtPrecio.setOnAction(e -> agregarAlCarrito());
        txtCantidad.setOnAction(e -> agregarAlCarrito());
        for (TextField campo : List.of(txtPrecio,txtCantidad,txtMontoRecibido)) {
            campo.focusedProperty().addListener((o,a,activo) ->
                    campo.getParent().pseudoClassStateChanged(PseudoClass.getPseudoClass("activo"),activo));
        }
        actualizarCatalogos();
        reiniciar();
        mostrarNuevaVenta();
    }

    private void configurarBuscadores() {
        cliente = new SelectorVenta<>(cmbCliente, "Clientes", "Deuda anterior",
                Cliente::getNombreEmpresa, c -> c.getNombreEmpresa()+" #"+c.getId()+" #"+String.format("%03d",c.getId()),
                EstiloVentas::iniciales, c -> cliente(c,saldos==null?null:saldos.getOrDefault(c.getId(),0L)),
                () -> servicio.enfocar());
        servicio = new SelectorVenta<>(cmbServicios, "Servicios", "Precio sugerido", Servicio::getNombre,
                s -> s.getNombre()+" "+Objects.toString(s.getCategoria(),""),
                EstiloVentas::dibujo, EstiloVentas::servicio,
                () -> { txtCantidad.requestFocus(); txtCantidad.selectAll(); });
        cmbServicios.valueProperty().addListener((o,antes,s) -> {
            if (!recargando) sugerirPrecio(s);
        });
    }

    private void sugerirPrecio(Servicio servicio) {
        boolean cotizar = servicio != null && servicio.getPrecioSugerido() <= 0;
        txtPrecio.setPromptText(cotizar ? "A cotizar" : "0");
        txtPrecio.setText(servicio == null || cotizar ? "" : Importes.formato(servicio.getPrecioSugerido()));
    }

    void actualizarCatalogos() {
        recargando = true;
        try {
            List<Servicio> catalogo = servicioDAO.listarTodos();
            servicios = catalogo.stream().collect(Collectors.toMap(Servicio::getId,s -> s));
            actualizarSaldos();
            cliente.recargar(clienteDAO.obtenerTodos(), Cliente::getId);
            var antes = cmbServicios.getValue();
            boolean sugerido = antes != null && txtPrecio.getText().equals(antes.getPrecioSugerido() > 0
                    ? Importes.formato(antes.getPrecioSugerido()) : "");
            servicio.recargar(catalogo, Servicio::getId);
            // Conservar el precio escrito a mano y los renglones ya agregados al carrito.
            if (antes != null && (sugerido || cmbServicios.getValue() == null)) sugerirPrecio(cmbServicios.getValue());
            tblCarrito.refresh();
        } finally { recargando = false; }
    }

    private void actualizarSaldos() {
        try { saldos = ventaDAO.saldosPorCliente(); }
        catch (SQLException | ArithmeticException | IllegalArgumentException e) {
            saldos = null; // No mostrar "Al día" ante un error de lectura.
            e.printStackTrace();
        }
    }

    private void configurarCarrito() {
        tblCarrito.setItems(carrito);
        tblCarrito.setFixedCellSize(58);
        tblCarrito.setPlaceholder(texto("Elegí un servicio y tocá Agregar para empezar.","secundario"));
        columna(tblCarrito,"Servicio",350,"izquierda",d -> {
            Servicio s = servicios.get(d.getServicioId());
            String cat = s==null ? "Servicio no disponible" : s.getCategoria();
            var icono = s == null ? IconoServicio.resolver(null, d.getNombreServicio(), null).dibujo() : dibujo(s);
            return descripcion(icono, d.getNombreServicio(), cat);
        });
        columna(tblCarrito,"Cantidad",100,"centro",d -> new Label(Integer.toString(d.getCantidad())));
        columna(tblCarrito,"Precio unitario",160,"derecha",d -> importe(d.getPrecioUnitario()));
        columna(tblCarrito,"Subtotal",150,"derecha",d -> texto(dinero(Importes.centavos(d.getSubtotal())),"negrita"));
        columna(tblCarrito,"",98,"centro",this::acciones);
        ajustar(tblCarrito,.37,.14,.21,.17,.11);
    }

    private HBox acciones(DetalleVenta d) {
        Button editar = botonIcono("Editar " + d.getNombreServicio(),"editar");
        editar.getStyleClass().add("editar-item");
        editar.setOnAction(e -> editar(d));
        Button quitar = botonIcono("Quitar " + d.getNombreServicio(),"quitar");
        quitar.getStyleClass().add("quitar-item");
        quitar.setOnAction(e -> {
            if (confirmar("¿Quitar este servicio?", d.getNombreServicio() + "   ·   "
                    + dinero(Importes.centavos(d.getSubtotal())), "Quitar servicio")) {
                carrito.remove(d);
                actualizarTotal();
            }
        });
        HBox botones = new HBox(6,editar,quitar);
        botones.setAlignment(Pos.CENTER);
        return botones;
    }

    private static Label importe(double n) { return new Label(dinero(Importes.centavos(n))); }

    private void configurarHistorial() {
        tblHistorial.setPlaceholder(sinVentas);
        iconoBuscarHistorial.getChildren().add(trazo("buscar"));
        txtBuscar.widthProperty().addListener((o, a, ancho) -> txtBuscar.setPromptText(
                ancho.doubleValue() < 284 ? "Cliente, número o detalle" : "Buscar por cliente, número o detalle"));
        limpiarHistorial.setGraphic(trazo("limpiar"));
        filtroSinPagos.setUserData(Estado.SIN_PAGOS);
        filtroParcial.setUserData(Estado.PARCIAL);
        filtroSaldadas.setUserData(Estado.SALDADA);
        estadoHistorial.getToggles().addAll(filtroTodas, filtroSinPagos, filtroParcial, filtroSaldadas);
        estadoHistorial.selectToggle(filtroTodas);
        estadoHistorial.selectedToggleProperty().addListener((o, a, b) -> filtrarHistorial());
        tblDetalleHistorial.setPlaceholder(texto("Sin artículos registrados.","secundario"));
        columna(tblHistorial,"Venta",69,"izquierda",v -> texto("#"+v.getId(),"resaltado"));
        columna(tblHistorial,"Fecha",101,"centro",v -> new Label(FECHA.format(v.getFecha())));
        columna(tblHistorial,"Cliente",195,"izquierda",v -> {
            Label l = new Label(v.getNombreCliente());
            l.setTooltip(new Tooltip(v.getNombreCliente()+" · #"+v.getClienteId()));
            return l;
        });
        columna(tblHistorial,"Estado",110,"centro",v -> {
            var l = new Label();
            estado(l,Importes.centavos(v.getMontoTotal()), Importes.centavos(v.getMontoRecibido()));
            return l;
        });
        columna(tblHistorial,"Total",125,"derecha",v -> texto(dinero(Importes.centavos(v.getMontoTotal())),"negrita"));
        ajustar(tblHistorial,.11,.19,.28,.20,.22);
        columna(tblDetalleHistorial,"Servicio",175,"izquierda",d -> {
            VBox item = new VBox(4,texto(d.getNombreServicio(),"negrita"),
                    texto(d.getCantidad()+" × "+dinero(Importes.centavos(d.getPrecioUnitario())),"secundario"));
            item.setAlignment(Pos.CENTER_LEFT);
            return item;
        });
        columna(tblDetalleHistorial,"Subtotal",110,"derecha",d -> importe(d.getSubtotal()));
        ajustar(tblDetalleHistorial,.60,.40);
        txtBuscar.textProperty().addListener((o,a,b) -> filtrarHistorial());
        tblHistorial.getSelectionModel().selectedItemProperty().addListener((o,a,v) -> mostrarDetalle(v));
    }

    @FXML private void mostrarHistorial() { abrirHistorial(null); }
    void abrirHistorial(Integer id) {
        cambiarPanel(true);
        try {
            historial = ventaDAO.obtenerTodas().stream()
                    .sorted(Comparator.comparing(Venta::getFecha).thenComparingInt(Venta::getId).reversed())
                    .map(EntradaHistorial::de).toList();
        } catch (SQLException e) {
            historial = List.of();
            aviso("No se pudo leer el historial. Volvé a intentarlo.");
        }
        restablecerFiltros();
        if (id != null) tblHistorial.getItems().stream().filter(v -> v.getId() == id).findFirst().ifPresent(v -> {
            tblHistorial.getSelectionModel().select(v);
            tblHistorial.scrollTo(v);
        });
    }

    @FXML private void restablecerFiltros() {
        ajustandoFiltros = true;
        try {
            txtBuscar.clear();
            estadoHistorial.selectToggle(filtroTodas);
        } finally {
            ajustandoFiltros = false;
        }
        filtrarHistorial();
    }

    private void filtrarHistorial() {
        if (ajustandoFiltros) return;
        String q = SelectorVenta.normal(txtBuscar.getText());
        var elegido = estadoHistorial.getSelectedToggle();
        Estado filtro = elegido == null ? null : (Estado) elegido.getUserData();
        var visibles = historial.stream().filter(f -> f.coincide(q, filtro))
                .map(EntradaHistorial::venta).toList();
        var seleccion = tblHistorial.getSelectionModel();
        Venta anterior = seleccion.getSelectedItem();
        tblHistorial.getItems().setAll(visibles);
        int n = visibles.size();
        histResultados.setText(n == 1 ? "1 venta" : n + " ventas");
        limpiarHistorial.setDisable(txtBuscar.getText().isEmpty() && filtro == null);
        sinVentas.setText(historial.isEmpty() ? "Todavía no hay ventas registradas."
                : "No hay ventas que coincidan con los filtros.");
        if (n == 0) {
            seleccion.clearSelection();
            mostrarDetalle(null);
        } else {
            Venta actual = anterior != null && visibles.contains(anterior) ? anterior : visibles.get(0);
            seleccion.select(actual);
            tblHistorial.scrollTo(actual);
        }
    }

    private void mostrarDetalle(Venta v) {
        tblDetalleHistorial.getItems().clear();
        histNumero.setText(v==null?"Detalle":"Venta #"+v.getId());
        histCliente.setText(v==null?"":v.getNombreCliente());
        histFecha.setText(v==null?"":FECHA.format(v.getFecha()));
        histTotal.setText(v==null?"—":dinero(Importes.centavos(v.getMontoTotal())));
        histRecibido.setText(v==null?"—":dinero(Importes.centavos(v.getMontoRecibido())));
        histSaldo.setText(v==null?"—":dinero(Importes.centavos(v.getSaldoPendiente())));
        histNota.setText(v==null?"":Objects.toString(v.getDetalle(),""));
        histEstado.setVisible(v!=null);
        if (v==null) return;
        estado(histEstado,Importes.centavos(v.getMontoTotal()),Importes.centavos(v.getMontoRecibido()));
        try {
            tblDetalleHistorial.getItems().setAll(detalleDAO.listarPorVenta(v.getId()));
        } catch (SQLException e) { aviso("No se pudieron cargar los artículos de la venta #"+v.getId()+"."); }
    }

    @FXML void mostrarNuevaVenta() { cambiarPanel(false); }

    private void cambiarPanel(boolean verHistorial) {
        panelHistorial.setVisible(verHistorial);
        panelHistorial.setManaged(verHistorial);
        panelNuevaVenta.setVisible(!verHistorial);
        panelNuevaVenta.setManaged(!verHistorial);
        btnNavHistorial.pseudoClassStateChanged(ACTIVA,verHistorial);
        btnNavNuevaVenta.pseudoClassStateChanged(ACTIVA,!verHistorial);
        vista.setVvalue(0);
        cmbCliente.hide();
        cmbServicios.hide();
    }

    private boolean sinAgregar() {
        return servicio.hayTexto() || cmbServicios.getValue()!=null || !txtPrecio.getText().isBlank()
                || !"1".equals(txtCantidad.getText().strip());
    }

    @Override public boolean hayCambios() {
        return !carrito.isEmpty() || cmbCliente.getValue()!=null || cliente.hayTexto() || sinAgregar()
                || !txtDetalle.getText().isBlank() || !txtMontoRecibido.getText().isBlank()
                || !Objects.equals(fechaInicial,dpFechaVenta.getValue());
    }

    @FXML private void sumar() { cambiarCantidad(1); }
    @FXML private void restar() { cambiarCantidad(-1); }
    private void cambiarCantidad(int cambio) {
        try {
            int valor = txtCantidad.getText().isBlank()?0:cantidad(txtCantidad.getText());
            txtCantidad.setText(Integer.toString(Math.max(1,Math.addExact(valor,cambio))));
        } catch (IllegalArgumentException | ArithmeticException e) { aviso("Revisá la cantidad ingresada."); }
    }

    private static int cantidad(String valor) {
        if (!valor.strip().matches("[0-9]+")) throw new IllegalArgumentException("La cantidad debe ser un número entero.");
        try {
            int n = Integer.parseInt(valor.strip());
            if (n>0) return n;
        } catch (NumberFormatException ignored) { }
        throw new IllegalArgumentException("Ingresá una cantidad válida mayor a cero.");
    }

    private DetalleVenta prepararItem(int id, String nombre, String unidades, String unitario, int reemplazo) {
        double precio;
        try { precio = Importes.leer(unitario.strip()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Revisá el precio. Usá coma para los centavos."); }
        var item = new DetalleVenta(0,id,cantidad(unidades),precio);
        item.setNombreServicio(nombre);
        var copia = new ArrayList<>(carrito);
        if (reemplazo<0) copia.add(item);
        else copia.set(reemplazo,item);
        VentaDAO.calcularTotal(copia);
        return item;
    }

    @FXML private void agregarAlCarrito() {
        servicio.resolverExacto();
        Servicio s = cmbServicios.getValue();
        if (s==null) { aviso("Elegí un servicio de la lista."); servicio.enfocar(); return; }
        try {
            if (s.getPrecioSugerido() <= 0 && txtPrecio.getText().isBlank()) {
                aviso("Ingresá el precio acordado para este trabajo.");
                txtPrecio.requestFocus();
                return;
            }
            carrito.add(prepararItem(s.getId(),s.getNombre(),txtCantidad.getText(),txtPrecio.getText(),-1));
            tblCarrito.scrollTo(carrito.size()-1);
            limpiarServicio();
            actualizarTotal();
            servicio.enfocar();
        } catch (IllegalArgumentException e) { aviso(e.getMessage()); }
    }

    private void limpiarServicio() {
        servicio.limpiar();
        txtCantidad.setText("1");
        txtPrecio.clear();
    }

    private void actualizarTotal() {
        totalCentavos = Importes.centavos(VentaDAO.calcularTotal(carrito));
        lblTotal.setText(dinero(totalCentavos));
        lblCantidad.setText(Integer.toString(carrito.size()));
        actualizarCobro();
    }

    private long recibido() {
        String valor = txtMontoRecibido.getText().strip();
        if (valor.isEmpty()) return 0;
        try { return Importes.validar(Importes.leer(valor)); }
        catch (IllegalArgumentException e) { return -1; }
    }

    private void actualizarCobro() {
        long pago = recibido();
        boolean valido = pago>=0 && pago<=totalCentavos;
        estado(lblEstado,totalCentavos,pago);
        lblSaldo.setText(valido ? dinero(totalCentavos-pago) : "—");
        lblAviso.setVisible(!valido);
        lblAviso.setText(pago<0 ? "Revisá el monto recibido. Usá coma para los centavos."
                : "El monto recibido no puede superar el total de esta venta.");
        txtMontoRecibido.getParent().pseudoClassStateChanged(PseudoClass.getPseudoClass("error"),!valido);
        btnUsarTotal.setDisable(carrito.isEmpty());
        btnFinalizar.setDisable(carrito.isEmpty() || !valido);
    }

    @FXML private void usarTotal() { txtMontoRecibido.setText(Importes.formato(totalCentavos/100.0)); }

    @FXML private void limpiarFormulario() {
        if (!hayCambios() || confirmar("¿Limpiar esta venta?",
                "Se descartará el borrador con sus servicios, notas y monto recibido.","Limpiar venta")) reiniciar();
    }

    private void reiniciar() {
        cliente.limpiar();
        limpiarServicio();
        txtMontoRecibido.clear();
        txtDetalle.clear();
        fechaInicial = LocalDate.now();
        dpFechaVenta.setValue(fechaInicial);
        carrito.clear();
        actualizarTotal();
    }


    private void editar(DetalleVenta fila) {
        int indice = carrito.indexOf(fila);
        if (indice<0) return;
        var unidades = new TextField(Integer.toString(fila.getCantidad()));
        var precio = new TextField(Importes.formato(fila.getPrecioUnitario()));
        unidades.setId("editarCantidad");
        precio.setId("editarPrecio");
        unidades.getStyleClass().add("entrada");
        precio.getStyleClass().add("entrada");
        FormatoUtil.aplicarFormatoImporte(precio);
        var subtotal = texto("","resaltado");
        var error = texto("","aviso");
        error.setWrapText(true);
        error.managedProperty().bind(error.visibleProperty());
        var contenido = new VBox(10,texto(fila.getNombreServicio(),"subtitulo"),
                new HBox(15,new VBox(6,new Label("Cantidad"),unidades),
                        new VBox(6,new Label("Precio unitario"),precio)),subtotal,error);
        var aplicar = new ButtonType("Guardar cambios",ButtonBar.ButtonData.OK_DONE);
        var cancelar = new ButtonType("Cancelar",ButtonBar.ButtonData.CANCEL_CLOSE);
        var dlg = dialogo("Editar servicio",contenido,cancelar,aplicar);
        var aceptar = dlg.getDialogPane().lookupButton(aplicar);
        Runnable revisar = () -> {
            try {
                var item = prepararItem(fila.getServicioId(),fila.getNombreServicio(),unidades.getText(),precio.getText(),indice);
                subtotal.setText("Subtotal    "+dinero(Importes.centavos(item.getSubtotal())));
                error.setVisible(false);
                aceptar.setDisable(false);
            } catch (IllegalArgumentException e) {
                subtotal.setText("Subtotal    —");
                error.setVisible(true);
                error.setText(e.getMessage());
                aceptar.setDisable(true);
            }
        };
        unidades.textProperty().addListener((o,a,b) -> revisar.run());
        precio.textProperty().addListener((o,a,b) -> revisar.run());
        revisar.run();
        if (dlg.showAndWait().orElse(cancelar)==aplicar) {
            carrito.set(indice,prepararItem(fila.getServicioId(),fila.getNombreServicio(),unidades.getText(),precio.getText(),indice));
            actualizarTotal();
        }
    }

    @FXML private void finalizarVenta() {
        cliente.resolverExacto();
        Cliente c = cmbCliente.getValue();
        if (c==null) { aviso("Elegí un cliente de la lista."); cliente.enfocar(); return; }
        if (carrito.isEmpty()) { aviso("Agregá un servicio antes de finalizar."); return; }
        LocalDate fecha = dpFechaVenta.getValue();
        if (fecha==null || fecha.isAfter(LocalDate.now())) { aviso("Revisá la fecha de venta."); return; }
        if (sinAgregar() && !confirmar("Hay un servicio sin agregar",
                "Podés cancelar para agregarlo. Si continuás, solo se guardarán los servicios de la tabla.",
                "Continuar sin agregar")) return;
        for (var d : carrito) {
            Servicio s = servicios.get(d.getServicioId());
            if (s==null || !Objects.equals(s.getNombre(),d.getNombreServicio())) {
                aviso("El servicio «"+d.getNombreServicio()+"» cambió o ya no está disponible. Quitalo y volvé a elegirlo.");
                return;
            }
        }
        long pago = recibido();
        if (pago<0 || pago>totalCentavos) { actualizarCobro(); return; }
        String resumen = c.getNombreEmpresa()+"  ·  #"+c.getId()+"    |    "+FECHA.format(fecha)
                +"\n\nTotal de la venta     "+dinero(totalCentavos)
                +"\nMonto recibido        "+dinero(pago)
                +"\nSaldo pendiente      "+dinero(totalCentavos-pago);
        if (!confirmar("Revisar venta",resumen,"Confirmar venta")) return;
        var v = new Venta(c.getId(),"Venta de "+carrito.size()+" items",totalCentavos/100.0,
                pago/100.0,fecha,txtDetalle.getText());
        try {
            ventaDAO.registrar(v,carrito);
        } catch (IllegalArgumentException e) { aviso(e.getMessage()); return; }
        catch (SQLException e) {
            e.printStackTrace();
            aviso("No se pudo guardar la venta. Revisá el historial antes de reintentar.");
            return;
        }
        reiniciar();
        actualizarSaldos();
        dialogo("Venta registrada",new Label("La venta de "+c.getNombreEmpresa()+" se guardó correctamente."),ButtonType.OK)
                .showAndWait();
    }

    private Dialog<ButtonType> dialogo(String titulo, Node cuerpo, ButtonType... opciones) {
        Dialog<ButtonType> d = new Dialog<>();
        if (vista.getScene()!=null) d.initOwner(vista.getScene().getWindow());
        d.setTitle(titulo);
        var panel = d.getDialogPane();
        panel.getStylesheets().add(css());
        panel.getStyleClass().add("dialogo-venta");
        panel.setContent(new VBox(16,texto(titulo,"subtitulo"),cuerpo));
        panel.getButtonTypes().setAll(opciones);
        for (ButtonType opcion:opciones) {
            Node b=panel.lookupButton(opcion);
            b.getStyleClass().addAll("accion-venta",opcion.getButtonData().isCancelButton()?"limpiar":"confirmar");
        }
        return d;
    }

    private boolean confirmar(String titulo, String mensaje, String accion) {
        var confirmar = new ButtonType(accion,ButtonBar.ButtonData.FINISH);
        var cancelar = new ButtonType("Cancelar",ButtonBar.ButtonData.CANCEL_CLOSE);
        var d = dialogo(titulo,parrafo(mensaje),cancelar,confirmar);
        ((Button)d.getDialogPane().lookupButton(confirmar)).setDefaultButton(false);
        ((Button)d.getDialogPane().lookupButton(cancelar)).setDefaultButton(true);
        return d.showAndWait().orElse(cancelar)==confirmar;
    }

    private Label parrafo(String mensaje) {
        var label = new Label(mensaje);
        label.setWrapText(true);
        label.setPrefWidth(385);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private void aviso(String texto) {
        dialogo("Revisá los datos",parrafo(texto),ButtonType.OK).showAndWait();
    }
}
