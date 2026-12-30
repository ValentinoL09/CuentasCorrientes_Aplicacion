package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.servicios.AjustePrecios;
import com.alvear.multigraficaalvear.servicios.CalculadoraServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios;
import com.alvear.multigraficaalvear.servicios.ConsultaServicios;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import com.alvear.multigraficaalvear.servicios.RevisionPrecios;
import com.alvear.multigraficaalvear.servicios.SeleccionServicios;
import javafx.animation.PauseTransition;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.sql.SQLException;
import java.util.*;

import static com.alvear.multigraficaalvear.servicios.ConsultaServicios.Orden;
import static com.alvear.multigraficaalvear.servicios.ConsultaServicios.categorias;
import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloServicios.*;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.*;

public class ServiciosController implements Formulario {
    @FXML private ScrollPane vista;
    @FXML private ColumnConstraints izquierda, derecha;
    @FXML private Button btnHistorial, btnNuevo, btnPrecios, btnLimpiar, btnRestablecer, btnEditar;
    @FXML private Button btnMas, btnMenos, aumentar, reducir, btnRevisar, btnVaciar;
    @FXML private HBox aviso, buscador, filtroActivo, cabecera, calculadora, tasas;
    @FXML private VBox ficha, vacio, panelLote, recientes;
    @FXML private StackPane simbolo, simboloLote;
    @FXML private TextField txtBuscar, unidades, porcentaje;
    @FXML private ComboBox<String> categoria;
    @FXML private ComboBox<Orden> orden;
    @FXML private ListView<Entrada> listaServicios;
    @FXML private CheckBox marcarTodos;
    @FXML private Label lblAviso, sinServicios, sinSeleccion, cantidad, grupo, cotizaciones;
    @FXML private Label nombreServicio, numeroServicio, precioFicha, uso, ultima, cotizar, estimado;
    @FXML private Label seleccionados, ejemplo, comparacion;

    private final CatalogoServicios catalogo;
    private final CalculadoraServicio calculo = new CalculadoraServicio();
    private final PauseTransition temporizador = new PauseTransition(Duration.seconds(3));
    private List<Entrada> lista = List.of();
    private Entrada actual;
    private boolean cargando, lote, descuento;
    private final SeleccionServicios elegidos = new SeleccionServicios();
    private final Map<Integer,Long> nuevos = new HashMap<>();
    private Cambio propuesta;

    private static void mostrar(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }

    private static void marcar(Node n, String estado, boolean activo) {
        n.pseudoClassStateChanged(PseudoClass.getPseudoClass(estado), activo);
    }

    public ServiciosController(CatalogoServicios catalogo) {
        this.catalogo = catalogo;
    }

    @FXML private void initialize() {
        btnNuevo.setGraphic(trazo("mas"));
        btnHistorial.setGraphic(trazo("historial"));
        btnPrecios.setGraphic(signo(true));
        btnEditar.setGraphic(trazo("editar"));
        btnMenos.setGraphic(trazo("menos"));
        btnMas.setGraphic(trazo("mas"));
        simboloLote.getChildren().add(signo(true));
        aumentar.setGraphic(trazo("mas"));
        reducir.setGraphic(trazo("menos"));
        btnRevisar.setGraphic(EstiloClientes.icono("flecha"));
        buscador.getChildren().add(0, trazo("buscar"));
        txtBuscar.setTooltip(new Tooltip("Buscá por nombre, categoría o número de servicio. Por ejemplo, 12 o #012."));
        mostrar(btnLimpiar, false);
        txtBuscar.textProperty().addListener((o,a,b) -> { mostrar(btnLimpiar, !b.isEmpty()); filtrar(); });
        txtBuscar.focusedProperty().addListener((o,a,b) -> marcar(buscador, "activo", b));
        txtBuscar.setOnAction(e -> {
            listaServicios.getSelectionModel().selectFirst();
            listaServicios.requestFocus();
        });
        orden.getItems().setAll(Orden.values());
        orden.getSelectionModel().selectFirst();
        selector(orden, false);
        selector(categoria, true);
        orden.setOnAction(e -> filtrar());
        categoria.setOnAction(e -> filtrar());
        temporizador.setOnFinished(e -> cerrarAviso());
        listaServicios.setCellFactory(v -> new Celda());
        listaServicios.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            if (!cargando && !lote) presentar(b);
        });
        listaServicios.setOnKeyPressed(e -> {
            if (lote && e.getCode() == KeyCode.SPACE) {
                elegir(listaServicios.getSelectionModel().getSelectedItem());
                e.consume();
            }
        });
        unidades.setTextFormatter(new TextFormatter<>(c -> c.getControlNewText().matches("\\d{0,6}") ? c : null));
        unidades.textProperty().addListener((o,a,b) -> calcular());
        for (int n : new int[]{5,10,15}) {
            var boton = new Button(n + "%");
            boton.setId("tasa" + n);
            boton.getStyleClass().addAll("accion-venta","tasa");
            boton.setOnAction(e -> porcentaje.setText(Integer.toString(n)));
            tasas.getChildren().add(boton);
        }
        porcentaje.textProperty().addListener((o,a,b) -> anticiparLote());
        marcarTodos.setTooltip(new Tooltip("Marcar o desmarcar todos los resultados con precio"));
        vista.widthProperty().addListener((o,a,b) -> {
            marcar(vista, "estrecha", b.doubleValue() < 1150);
            txtBuscar.setPromptText(b.doubleValue() < 1150 ? "Nombre o número" : "Nombre, categoría o número");
            anchos();
        });
        vista.heightProperty().addListener((o,a,b) -> marcar(vista,"compacta",b.doubleValue()<669));
    }

    void abrir() {
        cerrarAviso();
        recargar(numero(), false);
    }

    private Integer numero() { return actual == null ? null : actual.id(); }
    private String filtro() { return categoria.getSelectionModel().getSelectedIndex() > 0 ? categoria.getValue() : null; }

    private List<Entrada> visibles() {
        return ConsultaServicios.filtrar(lista, txtBuscar.getText(), filtro(), orden.getValue());
    }

    private boolean recargar(Integer preferido, boolean revelar) {
        cargando = true;
        try {
            lista = catalogo.listar();
            String anterior = filtro();
            categoria.getItems().setAll("Todas las categorías");
            categoria.getItems().addAll(categorias(lista));
            int i = categoria.getItems().indexOf(anterior);
            categoria.getSelectionModel().select(Math.max(0,i));
            if (revelar && preferido != null) {
                if (lista.stream().anyMatch(x -> x.id() == preferido && filtro()!=null && !x.ficha().grupo().equals(filtro())))
                    todas();
                if (visibles().stream().noneMatch(x -> x.id() == preferido)) txtBuscar.clear();
            }
            elegidos.sincronizar(lista);
            int total = catalogo.historial().size();
            btnHistorial.setText("Últimos cambios" + (total == 0 ? "" : "  ·  " + total));
            btnHistorial.setDisable(false);
            btnPrecios.setDisable(false);
            btnNuevo.setDisable(false);
            actualizar(preferido);
            return true;
        } catch (SQLException | RuntimeException ex) {
            ex.printStackTrace();
            lista = List.of();
            elegidos.vaciar();
            btnNuevo.setDisable(true);
            btnHistorial.setDisable(true);
            btnPrecios.setDisable(!lote);
            actualizar(null);
            mensaje("No se pudo consultar el catálogo. Volvé a abrir Servicios antes de continuar.", true);
            return false;
        } finally { cargando = false; }
    }

    private void filtrar() {
        if (cargando) return;
        cargando = true;
        try { actualizar(numero()); } finally { cargando = false; }
    }

    private void actualizar(Integer preferido) {
        var filas = visibles();
        var elegida = filas.stream().filter(s -> Objects.equals(s.id(), preferido)).findFirst()
                .orElse(filas.isEmpty() ? null : filas.get(0));
        mostrar(filtroActivo, filtro() != null);
        grupo.setText(filtro());
        cantidad.setText(filas.size() + (filas.size() == 1 ? " servicio" : " servicios"));
        cotizaciones.setText(filas.stream().filter(s -> s.ficha().cotizar()).count() + " a cotizar");
        sinServicios.setText(lista.isEmpty() ? "Todavía no hay servicios." : "No hay coincidencias.");
        listaServicios.getItems().setAll(filas);
        listaServicios.getSelectionModel().select(elegida);
        if (!lote && elegida != null) listaServicios.scrollTo(elegida);
        presentar(elegida);
        if (lote) anticiparLote();
    }

    private void presentar(Entrada e) {
        actual = e;
        mostrar(ficha, !lote && e != null);
        mostrar(vacio, !lote && e == null);
        mostrar(btnRestablecer, !lista.isEmpty());
        sinSeleccion.setText(btnNuevo.isDisabled() ? "Catálogo no disponible" :
                lista.isEmpty() ? "Agregá tu primer servicio" : "No encontramos servicios");
        if (e == null || lote) return;
        var f = e.ficha();
        nombreServicio.setText(f.nombre());
        nombreServicio.setTooltip(new Tooltip(f.nombre()));
        numeroServicio.setText("Servicio #" + String.format("%03d",f.id()) + "   ·   " + f.grupo());
        simbolo.getChildren().setAll(iconoServicio(f));
        precioFicha.setText(importe(f));
        precioFicha.setTooltip(new Tooltip(importe(f)));
        uso.setText(e.ventas()==0 ? "Sin ventas" : e.ventas()==1 ? "1 venta" : e.ventas() + " ventas");
        var fecha = e.recientes().isEmpty() ? null : e.recientes().get(0).fecha();
        mostrar(ultima, fecha != null);
        if (fecha != null) ultima.setText("Última el " + EstiloCuentas.FECHA.format(fecha));
        mostrar(cotizar, f.cotizar());
        mostrar(calculadora, !f.cotizar());
        if (calculo.mostrar(f)) unidades.setText("1");
        calcular();
        recientes.getChildren().clear();
        if (e.recientes().isEmpty()) recientes.getChildren().add(texto("Todavía no hay ventas de este servicio.", "secundario"));
        for (var v : e.recientes()) recientes.getChildren().add(venta(v));
    }

    private int cantidadActual() { return unidades.getText().isBlank() ? 0 : Integer.parseInt(unidades.getText()); }
    private void calcular() {
        if (actual == null || actual.ficha().cotizar()) return;
        int n = cantidadActual();
        btnMenos.setDisable(n<=1);
        btnMas.setDisable(n>=999999);
        var valor = calculo.estimar(n);
        String total = n == 0 ? "—" : valor.isPresent() ? dinero(valor.getAsLong()) : "Fuera de rango";
        estimado.setText(total);
        estimado.setTooltip(new Tooltip(total));
    }

    @FXML private void mas() { unidades.setText(Integer.toString(cantidadActual()+1)); }
    @FXML private void menos() { unidades.setText(Integer.toString(Math.max(1,cantidadActual()-1))); }
    @FXML private void limpiar() { txtBuscar.clear(); txtBuscar.requestFocus(); }
    @FXML private void todas() { categoria.getSelectionModel().selectFirst(); }
    @FXML private void restablecer() { todas(); limpiar(); }
    @FXML private void cerrarAviso() { temporizador.stop(); mostrar(aviso, false); }

    private void mensaje(String msj, boolean error) {
        lblAviso.setText(msj);
        marcar(aviso,"problema",error);
        mostrar(aviso,true);
        if (!error) temporizador.playFromStart();
    }

    private DialogoServicio dialogo() {
        return new DialogoServicio(vista.getScene().getWindow(), catalogo, lista);
    }

    private void procesar(Cambio c, boolean deshacer) {
        if (c == null) return;
        var x = c.ediciones().get(0);
        boolean revelar = !lote && c.ediciones().size()==1 && (deshacer ? x.antes() : x.despues()) != null;
        if (recargar(revelar ? Integer.valueOf(c.primero()) : numero(), revelar))
            mensaje(deshacer ? "Cambio deshecho." : x.despues()==null ? "Servicio eliminado." :
                    x.antes()==null ? "Servicio agregado." : "Servicio actualizado.",false);
    }

    @FXML private void nuevo() { procesar(dialogo().editar(null),false); }
    @FXML private void editar() { if (actual != null) procesar(dialogo().editar(actual),false); }
    @FXML private void historial() { procesar(dialogo().historial(),true); }
    @Override public boolean hayCambios() { return lote && !elegidos.vacia(); }

    private void anchos() {
        double ancho = lote ? (vista.getWidth() < 1100 ? 64 : 69) : (vista.getWidth() < 1100 ? 38 : 36);
        izquierda.setPercentWidth(ancho);
        derecha.setPercentWidth(100-ancho);
    }

    @FXML private void alternar() {
        if (hayCambios() && !Dialogos.confirmar(vista.getScene().getWindow(), "¿Volver al catálogo?",
                "Se descartará la selección. No se cambiará ningún precio.", "Volver", false)) return;
        alternar(!lote);
    }

    private void alternar(boolean activo) {
        cerrarAviso();
        lote = activo;
        anchos();
        marcar(vista, "lote", lote);
        mostrar(cabecera, lote);
        mostrar(panelLote, lote);
        mostrar(btnNuevo,!lote);
        btnPrecios.setText(lote ? "Volver al catálogo" : "Actualizar precios");
        btnPrecios.setGraphic(lote ? EstiloClientes.icono("flecha") : signo(true));
        if (lote) btnPrecios.getGraphic().setRotate(180);
        elegidos.vaciar();
        descuento = false;
        porcentaje.setText("10");
        filtrar();
        listaServicios.refresh();
    }

    private void elegir(Entrada s) {
        if (s == null) return;
        elegidos.alternar(s);
        anticiparLote();
    }

    @FXML private void todos() {
        elegidos.alternarVisibles(listaServicios.getItems());
        anticiparLote();
    }

    @FXML private void reducir() { descuento = true; anticiparLote(); }
    @FXML private void aumentar() { descuento = false; anticiparLote(); }
    @FXML private void vaciar() { elegidos.vaciar(); anticiparLote(); }

    private void anticiparLote() {
        if (!lote) return;
        marcar(aumentar, "activa", !descuento);
        marcar(reducir, "activa", descuento);
        var filas = listaServicios.getItems();
        long disponibles = filas.stream().filter(s -> !s.ficha().cotizar()).count();
        int visibles = elegidos.visibles(filas);
        marcarTodos.setDisable(disponibles == 0);
        marcarTodos.setIndeterminate(visibles > 0 && visibles < disponibles);
        marcarTodos.setSelected(disponibles > 0 && disponibles == visibles);
        int total = elegidos.cantidad();
        long ocultos = total - visibles;
        String etiqueta = total == 1 ? "1 servicio seleccionado" : total + " servicios seleccionados";
        seleccionados.setText(ocultos == 0 ? etiqueta : total + " en total · " + ocultos + " fuera del filtro");
        btnVaciar.setDisable(total == 0);
        propuesta = null;
        nuevos.clear();
        String atajo = "";
        try {
            var tasa = AjustePrecios.porcentaje(porcentaje.getText(), descuento);
            atajo = "tasa" + tasa.abs().stripTrailingZeros().toPlainString();
            if (total == 0) {
                ejemplo.setText("Elegí los servicios");
                comparacion.setText("Marcá los precios que querés ajustar.");
            } else {
                propuesta = elegidos.anticipar(tasa);
                for (var c : propuesta.ediciones()) nuevos.put(c.id(), c.despues().centavos());
                var primero = propuesta.ediciones().get(0);
                ejemplo.setText(primero.antes().nombre());
                comparacion.setText(importe(primero.antes()) + "  →  " + importe(primero.despues()));
            }
        } catch (IllegalArgumentException | ArithmeticException ex) {
            ejemplo.setText("Revisá el ajuste");
            comparacion.setText(ex.getMessage());
        }
        for (Node nodo : tasas.getChildren()) {
            if (nodo instanceof Button boton) marcar(boton, "activa", atajo.equals(boton.getId()));
        }
        btnRevisar.setDisable(propuesta == null);
        listaServicios.refresh();
    }

    @FXML private void revisar() {
        if (propuesta == null) return;
        var revision = new RevisionPrecios(propuesta, listaServicios.getItems());
        Cambio guardado = dialogo().revisar(revision);
        if (guardado == null) {
            elegidos.actualizar(revision);
            anticiparLote();
            return;
        }
        alternar(false);
        int n = guardado.ediciones().size();
        if (recargar(guardado.primero(), true)) mensaje(n == 1 ? "Precio actualizado." : n + " precios actualizados.",false);
    }

    private final class Celda extends ListCell<Entrada> {
        Celda() {
            setPrefWidth(0);
            setOnMouseClicked(e -> {
                if (!lote || isEmpty() || e.getClickCount()!=1) return;
                for (Node n = (Node)e.getTarget(); n != null && n != this; n = n.getParent())
                    if (n instanceof ButtonBase) return;
                elegir(getItem());
            });
        }

        @Override protected void updateItem(Entrada s, boolean vacia) {
            super.updateItem(s, vacia);
            setGraphic(null);
            setTooltip(null);
            setAccessibleText(null);
            marcar(this,"marcada",false);
            if (vacia || s == null) return;
            var f = s.ficha();
            var fila = fila(s);
            var nombre = "#" + s.id() + " · " + f.nombre() + " · " + importe(f);
            setAccessibleText(nombre);
            setTooltip(new Tooltip(nombre));
            if (lote) {
                var marca = new CheckBox();
                marca.setId("elegir-" + s.id());
                marca.setAccessibleText("Seleccionar " + nombre + " · " + f.grupo());
                marca.setDisable(f.cotizar());
                marca.setSelected(elegidos.contiene(s.id()));
                marca.setOnAction(e -> elegir(s));
                marcar(this,"marcada",marca.isSelected());
                var edicion = botonIcono("Editar " + f.nombre(),"editar");
                edicion.setOnAction(e -> procesar(dialogo().editar(s),false));
                var nuevo = texto(nuevos.containsKey(s.id()) ? dinero(nuevos.get(s.id())) : "—", "resaltado");
                nuevo.setId("nuevo-" + s.id());
                nuevo.getStyleClass().add("col-importe");
                nuevo.setTooltip(new Tooltip(nuevo.getText()));
                var precio = (Label) fila.getChildren().get(2);
                precio.getStyleClass().add("col-importe");
                precio.setMinWidth(Region.USE_COMPUTED_SIZE);
                fila.getChildren().add(0,marca);
                fila.getChildren().addAll(nuevo,edicion);
            }
            setGraphic(fila);
        }
    }
}
