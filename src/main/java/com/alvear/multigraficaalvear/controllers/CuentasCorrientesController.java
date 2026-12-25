package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.daos.PagoDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.FormatoUtil;
import com.alvear.multigraficaalvear.utils.Importes;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.CuentaCliente.pendiente;

public class CuentasCorrientesController {
    @FXML private ScrollPane vista;
    @FXML private HBox aviso, buscador, campoImporte;
    @FXML private StackPane avatar;
    @FXML private GridPane saldos;
    @FXML private VBox panelPago;
    @FXML private Label lblAviso, lblCantidadClientes, sinClientes, totalGeneral, nombreCliente,
            resumenCliente, deudaCliente, sinVentas, numeroVenta, detalleVenta, saldoVenta,
            cantidadPagos, lblSinPagos, tituloPago, saldoNuevo, deudaNueva, errorPago;
    @FXML private Button btnVolverFicha, btnConDeuda, btnTodos, btnLimpiar, btnRegistrarPago, btnBorradores, btnLimpiarPago;
    @FXML private ComboBox<CuentaCliente.Orden> orden;
    @FXML private TextField txtBuscar, txtMontoPagar;
    @FXML private CheckBox chkSaldadas;
    @FXML private ListView<CuentaCliente> listaClientes;
    @FXML private TableView<Venta> tblVentas;
    @FXML private ListView<Pago> listaPagos;
    @FXML private DatePicker dpFechaPago;

    private final VentaDAO ventaDAO = new VentaDAO();
    private final ClienteDAO clienteDAO = new ClienteDAO();
    private final PagoDAO pagoDAO = new PagoDAO();
    private List<CuentaCliente> cuentas = List.of();
    private boolean soloDeuda = true, actualizando;
    private CuentaCliente cuenta;
    private Venta venta;

    // Los borradores viven únicamente mientras esté abierta esta pantalla.
    private record Borrador(String texto, LocalDate fecha) {}
    private final Map<Integer,Borrador> borradores = new LinkedHashMap<>();

    @FXML private void initialize() {
        EstiloCuentas.clientes(listaClientes);
        EstiloCuentas.ventas(tblVentas);
        EstiloCuentas.pagos(listaPagos, this::editarPago);
        buscador.getChildren().add(0, EstiloVentas.trazo("buscar"));
        btnRegistrarPago.setGraphic(EstiloVentas.trazo("ok"));
        FormatoUtil.aplicarFormatoImporte(txtMontoPagar);
        orden.getItems().setAll(CuentaCliente.Orden.values());
        orden.getSelectionModel().selectFirst();
        EstiloCuentas.orden(orden);
        marcar(btnConDeuda, "activa", true);
        mostrar(btnLimpiar, false);
        vista.widthProperty().addListener((o,a,b) -> {
            boolean estrecha = b.doubleValue() < 1150;
            marcar(vista, "estrecha", estrecha);
            mostrar(lblCantidadClientes, b.doubleValue() >= 1080);
            txtBuscar.setPromptText(estrecha ? "Cliente o nº de venta" : "Buscar cliente o nº de venta");
        });
        vista.heightProperty().addListener((o,a,b) -> marcar(vista, "compacta", b.doubleValue() < 670));
        txtBuscar.focusedProperty().addListener((o,a,b) -> marcar(buscador, "activo", b));
        txtMontoPagar.focusedProperty().addListener((o,a,b) -> marcar(campoImporte, "activo", b));
        btnBorradores.setTooltip(new Tooltip("Ir al siguiente pago sin registrar"));
        var formato = EstiloCuentas.FECHA;
        dpFechaPago.setConverter(new javafx.util.converter.LocalDateStringConverter(formato, formato));
        dpFechaPago.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate dia, boolean vacio) {
                super.updateItem(dia, vacio);
                setDisable(vacio || !fechaValida(dia));
            }
        });
        txtBuscar.textProperty().addListener((o,a,b) -> {
            mostrar(btnLimpiar, !b.isEmpty());
            if (!actualizando) filtrar(true);
        });
        orden.valueProperty().addListener((o,a,b) -> filtrar(false));
        chkSaldadas.selectedProperty().addListener((o,a,b) -> {
            if (!actualizando) cargarVentas(venta == null ? null : venta.getId(), false);
        });
        listaClientes.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            if (!actualizando) cargarCliente(b, null);
        });
        tblVentas.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            if (!actualizando) cargarPagos(b);
        });
        txtMontoPagar.textProperty().addListener((o,a,b) -> guardarBorrador());
        dpFechaPago.valueProperty().addListener((o,a,b) -> guardarBorrador());
        recargar(null, false);
    }

    private static void mostrar(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private static void marcar(Node nodo, String estado, boolean activo) {
        nodo.pseudoClassStateChanged(PseudoClass.getPseudoClass(estado), activo);
    }

    boolean hayPagoEnCurso() { return !borradores.isEmpty(); }

    @FXML private void limpiar() { txtBuscar.clear(); txtBuscar.requestFocus(); }
    @FXML private void cerrarAviso() { mostrar(aviso, false); }
    @FXML private void conDeuda() { soloDeuda = true; filtrar(false); }
    @FXML private void todos() { soloDeuda = false; filtrar(false); }

    void filtrarCliente(int id, String nombre) {
        var destino = cuentas.stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta seleccionada."));
        soloDeuda = destino.deuda() > 0;
        actualizarLista(id, null, false);
    }

    void alVolverAFicha(Runnable volver) {
        mostrar(btnVolverFicha, true);
        btnVolverFicha.setOnAction(e -> volver.run());
    }

    private boolean recargar(Venta anterior, boolean conservarSaldada) {
        try {
            cuentas = CuentaCliente.agrupar(clienteDAO.obtenerTodos(), ventaDAO.obtenerTodas());
            long total = 0;
            for (var c : cuentas) total = Math.addExact(total, c.deuda());
            totalGeneral.setText(dinero(total));
            totalGeneral.setTooltip(new Tooltip("Todas las cuentas, sin filtros · " + dinero(total)));
            if (anterior != null && conservarSaldada) {
                cuentas.stream().filter(c -> c.id() == anterior.getClienteId() && c.deuda() == 0)
                        .findFirst().ifPresent(c -> soloDeuda = false);
            }
            actualizarLista(anterior == null ? null : anterior.getClienteId(),
                    anterior == null ? null : anterior.getId(), false);
            return true;
        } catch (SQLException | RuntimeException e) {
            cuentas = List.of();
            actualizarLista(null, null, false);
            totalGeneral.setText("—");
            mensaje("No se pudieron consultar las cuentas. Volvé a abrir la sección antes de seguir.", true);
            e.printStackTrace();
            return false;
        }
    }

    private void filtrar(boolean buscarVenta) {
        actualizarLista(cuenta == null ? null : cuenta.id(), venta == null ? null : venta.getId(), buscarVenta);
    }

    private void actualizarLista(Integer clienteId, Integer ventaId, boolean buscarVenta) {
        String texto = SelectorVenta.normal(txtBuscar.getText());
        boolean numero = texto.matches("#?\\s*\\d+");
        var visibles = cuentas.stream()
                .filter(c -> !soloDeuda || c.deuda() > 0)
                .filter(c -> c.indice().contains(texto) || (numero && c.buscarNumero(texto) != null))
                .sorted(orden.getValue().comparador()).toList();
        CuentaCliente elegida = visibles.stream().filter(c -> Objects.equals(c.id(), clienteId))
                .findFirst().orElse(visibles.isEmpty() ? null : visibles.get(0));
        if (buscarVenta && numero) {
            for (var c : visibles) {
                Venta coincidencia = c.buscarNumero(texto);
                if (coincidencia != null) {
                    elegida = c;
                    ventaId = coincidencia.getId();
                    break;
                }
            }
        }
        marcar(btnConDeuda,"activa",soloDeuda);
        marcar(btnTodos,"activa",!soloDeuda);
        lblCantidadClientes.setText(Integer.toString(visibles.size()));
        sinClientes.setText(cuentas.isEmpty() ? "Todavía no hay clientes."
                : soloDeuda ? "Sin resultados. Probá con Todos los clientes." : "No hay coincidencias.");
        actualizando = true;
        try {
            listaClientes.getSelectionModel().clearSelection();
            listaClientes.getItems().setAll(visibles);
            if (elegida != null) {
                listaClientes.getSelectionModel().select(elegida);
                listaClientes.scrollTo(elegida);
            }
        } finally { actualizando = false; }
        cargarCliente(elegida, ventaId);
    }

    private void cargarCliente(CuentaCliente elegida, Integer ventaId) {
        cuenta = elegida;
        avatar.getChildren().clear();
        mostrar(avatar, cuenta != null);
        if (cuenta != null) avatar.getChildren().add(EstiloCuentas.avatar(cuenta));
        nombreCliente.setText(cuenta == null ? "Sin selección" : cuenta.nombre());
        nombreCliente.setTooltip(cuenta == null ? null : new Tooltip(cuenta.nombre()));
        resumenCliente.setText(cuenta == null ? "Elegí un cliente para revisar sus ventas" : cuenta.resumen());
        deudaCliente.setText(cuenta == null ? "—" : dinero(cuenta.deuda()));
        cargarVentas(ventaId, true);
    }

    private void cargarVentas(Integer id, boolean revelar) {
        List<Venta> ventas = cuenta == null ? List.of() : cuenta.ventas();
        actualizando = true;
        try {
            boolean todasSaldadas = !ventas.isEmpty() && cuenta.deuda() == 0;
            if (todasSaldadas || (revelar && ventas.stream().anyMatch(v -> Objects.equals(id, v.getId()) && pendiente(v) == 0)))
                chkSaldadas.setSelected(true);
            chkSaldadas.setDisable(ventas.isEmpty() || todasSaldadas);
            var filas = ventas.stream().filter(v -> chkSaldadas.isSelected() || pendiente(v) > 0).toList();
            tblVentas.getSelectionModel().clearSelection();
            tblVentas.getItems().setAll(filas);
            sinVentas.setText(cuenta == null ? "Seleccioná un cliente." : "Este cliente todavía no tiene ventas.");
            if (!filas.isEmpty()) {
                var primera = filas.stream().filter(v -> pendiente(v) > 0).findFirst().orElse(filas.get(0));
                var preferida = filas.stream().filter(v -> Objects.equals(id, v.getId())).findFirst().orElse(primera);
                tblVentas.getSelectionModel().select(preferida);
                tblVentas.scrollTo(preferida);
            }
        } finally { actualizando = false; }
        cargarPagos(tblVentas.getSelectionModel().getSelectedItem());
    }

    private void cargarPagos(Venta elegida) {
        venta = elegida;
        listaPagos.getItems().clear();
        boolean disponible = false;
        numeroVenta.setText(venta == null ? "Sin venta" : "Venta #" + venta.getId());
        detalleVenta.setText(venta == null ? "" : CuentaCliente.detalle(venta));
        detalleVenta.setTooltip(venta == null ? null : new Tooltip(detalleVenta.getText()));
        saldoVenta.setText(venta == null ? "—" : dinero(pendiente(venta)));
        lblSinPagos.setText("Seleccioná una venta para ver sus pagos.");
        if (venta != null) {
            try {
                var pagos = pagoDAO.obtenerPorVenta(venta.getId());
                Collections.reverse(pagos);
                listaPagos.getItems().setAll(pagos);
                listaPagos.scrollTo(0);
                disponible = pendiente(venta) > 0;
                lblSinPagos.setText(venta.getMontoRecibido() > 0
                        ? "El importe cobrado no tiene pagos individuales registrados." : "Esta venta aún no tiene pagos.");
            } catch (SQLException | RuntimeException e) {
                lblSinPagos.setText("No se pudo leer el historial. Volvé a abrir Cuentas corrientes.");
                e.printStackTrace();
            }
        }
        cantidadPagos.setText(Integer.toString(listaPagos.getItems().size()));
        panelPago.setDisable(!disponible);
        tituloPago.setText(venta != null && pendiente(venta) == 0 ? "Sin saldo pendiente" : "Nuevo pago");
        var borrador = venta == null ? null : borradores.get(venta.getId());
        actualizando = true;
        try {
            txtMontoPagar.setText(borrador == null ? "" : borrador.texto());
            dpFechaPago.setValue(borrador == null ? LocalDate.now() : borrador.fecha());
        } finally { actualizando = false; }
        actualizarVistaPrevia();
    }

    private boolean fechaValida(LocalDate fecha) {
        return venta != null && fecha != null && !fecha.isBefore(venta.getFecha()) && !fecha.isAfter(LocalDate.now());
    }

    private void guardarBorrador() {
        if (actualizando || venta == null || panelPago.isDisabled()) return;
        if (txtMontoPagar.getText().isBlank()) borradores.remove(venta.getId());
        else borradores.put(venta.getId(), new Borrador(txtMontoPagar.getText(), dpFechaPago.getValue()));
        actualizarVistaPrevia();
    }

    @FXML private void limpiarPago() {
        if (venta == null) return;
        borradores.remove(venta.getId());
        txtMontoPagar.clear();
        dpFechaPago.setValue(LocalDate.now());
        actualizarVistaPrevia();
    }

    @FXML private void irABorrador() {
        if (borradores.isEmpty()) return;
        var ids = new ArrayList<>(borradores.keySet());
        int indice = venta == null ? -1 : ids.indexOf(venta.getId());
        int id = ids.get((indice + 1) % ids.size());
        for (var c : cuentas) {
            if (c.ventas().stream().noneMatch(v -> v.getId() == id)) continue;
            actualizando = true;
            try { txtBuscar.clear(); } finally { actualizando = false; }
            if (c.deuda() == 0) soloDeuda = false;
            actualizarLista(c.id(), id, false);
            txtMontoPagar.requestFocus();
            return;
        }
    }

    private CuentaCliente.Proyeccion calcular() {
        if (!fechaValida(dpFechaPago.getValue()))
            throw new IllegalArgumentException("Elegí una fecha entre el día de la venta y hoy.");
        return cuenta.proyectar(venta, 0, FormatoUtil.obtenerValor(txtMontoPagar));
    }

    private void actualizarVistaPrevia() {
        int n = borradores.size();
        btnBorradores.setText(n == 1 ? "1 borrador" : n + " borradores");
        mostrar(btnBorradores, n > 0);
        mostrar(btnLimpiarPago, venta != null && borradores.containsKey(venta.getId()));
        btnRegistrarPago.setDisable(true);
        errorPago.setText("");
        saldoNuevo.setText(venta == null ? "—" : dinero(pendiente(venta)));
        deudaNueva.setText(cuenta == null ? "—" : dinero(cuenta.deuda()));
        if (!panelPago.isDisabled() && !txtMontoPagar.getText().isBlank()) {
            try {
                var datos = calcular();
                saldoNuevo.setText(dinero(datos.saldoVenta()));
                deudaNueva.setText(dinero(datos.deudaCliente()));
                btnRegistrarPago.setDisable(false);
            } catch (IllegalArgumentException e) {
                errorPago.setText(DialogoPago.motivo(e));
            }
        }
        boolean error = !errorPago.getText().isEmpty();
        saldos.setVisible(!error);
        errorPago.setVisible(error);
        marcar(campoImporte, "error", error);
    }

    @FXML private void usarSaldo() {
        if (venta == null || panelPago.isDisabled()) return;
        txtMontoPagar.setText(Importes.formato(pendiente(venta) / 100.0));
        txtMontoPagar.requestFocus();
        txtMontoPagar.selectAll();
    }

    @FXML private void registrarPago() {
        if (venta == null || panelPago.isDisabled() || btnRegistrarPago.isDisabled()) return;
        actualizarVistaPrevia();
        if (btnRegistrarPago.isDisabled()) return;
        var pago = new Pago(venta.getId(), FormatoUtil.obtenerValor(txtMontoPagar), dpFechaPago.getValue());
        guardar(pago);
    }

    private void editarPago(Pago pago) {
        if (venta != null && pago.getVentaId() == venta.getId()) guardar(pago);
    }

    private void guardar(Pago pago) {
        boolean edicion = pago.getId() > 0;
        Venta original = venta;
        var valor = DialogoPago.revisar(vista.getScene().getWindow(), cuenta, original, pago);
        if (valor.isEmpty()) return;
        try {
            if (edicion) pagoDAO.corregirMonto(original, pago, valor.getAsDouble());
            else pagoDAO.registrar(original, pago);
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (recargar(original, true)) mensaje(e.getMessage(), true);
            return;
        } catch (SQLException e) {
            e.printStackTrace();
            if (recargar(original, true)) mensaje("No se pudo confirmar el cambio. Verificá el historial antes de reintentar.", true);
            return;
        }
        if (!edicion) borradores.remove(original.getId());
        if (recargar(original, true)) {
            mensaje((edicion ? "Pago modificado" : "Pago registrado") + "   ·   Venta #" + original.getId()
                    + "   ·   " + dinero(Importes.centavos(valor.getAsDouble()))
                    + (edicion ? "   ·   Se conservó la fecha original." : ""), false);
        } else mensaje("El cambio se guardó, pero no se pudo cargar la lista. Volvé a abrir la sección.", true);
    }

    private void mensaje(String texto, boolean problema) {
        marcar(aviso, "problema", problema);
        lblAviso.setText(texto);
        mostrar(aviso, true);
    }
}
