package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.CajaDAO;
import com.alvear.multigraficaalvear.daos.CajaDAO.*;
import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.reportes.ReporteCajaPdf;
import com.itextpdf.text.DocumentException;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BiFunction;

import static com.alvear.multigraficaalvear.controllers.ComponentesInicio.dinero;
import static com.alvear.multigraficaalvear.controllers.EstiloCuentas.FECHA;

public class CajaDiariaController {
    @FXML private ScrollPane vista;
    @FXML private Button hoy, ayer, semana, mes, personalizado, btnPDF;
    @FXML private Button todos, ventas, cobros, anteriores, limpiar;
    @FXML private Label lblVentasTotales, lblTotalACobrar, lblTotalCobrado, rango;
    @FXML private Label leyendaPendiente, cobroPropio, cobroAnterior, cantidad, ayuda, tituloPie, subtotal;
    @FXML private TableView<Movimiento> movimientos;
    @FXML private HBox buscador;
    @FXML private TextField buscar;

    private static final PseudoClass ACTIVA = PseudoClass.getPseudoClass("activa");
    private final CajaDAO caja = new CajaDAO();
    private List<Fila> filas = List.of();
    private Filtro filtro = Filtro.TODOS;
    private enum Periodo { HOY, AYER, SEMANA, MES, OTRO }
    private enum Filtro { TODOS, VENTAS, COBROS, ANTERIORES }

    // Se conserva la selección al ir al menú. Los atajos relativos se resuelven al volver.
    private static Periodo seleccion = Periodo.HOY;
    private static LocalDate inicio, fin;
    private static Path ultimaCarpetaPdf;

    private record Fila(Movimiento movimiento, String indice) {
        Fila(Movimiento m) {
            this(m, "#" + m.venta().id() + "\n" + SelectorVenta.normal(m.venta().cliente())
                    + "\n" + SelectorVenta.normal(m.venta().detalle()));
        }

        boolean coincide(String texto, Filtro filtro) {
            return indice.contains(texto) && switch (filtro) {
                case TODOS -> true;
                case VENTAS -> movimiento.tipo() == Tipo.VENTA;
                case COBROS -> movimiento.cobrado() > 0;
                case ANTERIORES -> movimiento.tipo() == Tipo.ANTERIOR;
            };
        }
    }

    @FXML private void initialize() {
        EstiloCaja.tabla(movimientos, venta -> EstiloCaja.detalle(vista, venta, inicio, fin));
        buscador.getChildren().add(0, EstiloVentas.trazo("buscar"));
        buscar.focusedProperty().addListener((o, antes, ahora) ->
                buscador.pseudoClassStateChanged(PseudoClass.getPseudoClass("activo"), ahora));
        buscar.textProperty().addListener((o, antes, ahora) -> filtrar());
        vista.widthProperty().addListener((o, antes, ancho) -> {
            boolean chica = ancho.doubleValue() < 1120;
            vista.pseudoClassStateChanged(PseudoClass.getPseudoClass("compacta"), chica);
            buscar.setPromptText(chica ? "Buscar movimientos" : "Cliente, detalle o n.º de venta");
        });
        hoy.setOnAction(e -> elegir(Periodo.HOY));
        ayer.setOnAction(e -> elegir(Periodo.AYER));
        semana.setOnAction(e -> elegir(Periodo.SEMANA));
        mes.setOnAction(e -> elegir(Periodo.MES));
        todos.setOnAction(e -> cambiar(Filtro.TODOS));
        ventas.setOnAction(e -> cambiar(Filtro.VENTAS));
        cobros.setOnAction(e -> cambiar(Filtro.COBROS));
        anteriores.setOnAction(e -> cambiar(Filtro.ANTERIORES));
        elegir(seleccion);
    }

    @FXML private void elegirPeriodo() {
        EstiloCaja.periodo(vista, inicio, fin).ifPresent(r -> {
            inicio = r.desde();
            fin = r.hasta();
            elegir(Periodo.OTRO);
        });
    }

    private void elegir(Periodo periodo) {
        LocalDate dia = LocalDate.now();
        switch (periodo) {
            case HOY -> inicio = fin = dia;
            case AYER -> inicio = fin = dia.minusDays(1);
            case SEMANA -> { inicio = dia.with(DayOfWeek.MONDAY); fin = dia; }
            case MES -> { inicio = dia.withDayOfMonth(1); fin = dia; }
            case OTRO -> { /* Fechas fijas del selector. */ }
        }
        seleccion = periodo;
        hoy.pseudoClassStateChanged(ACTIVA, periodo == Periodo.HOY);
        ayer.pseudoClassStateChanged(ACTIVA, periodo == Periodo.AYER);
        semana.pseudoClassStateChanged(ACTIVA, periodo == Periodo.SEMANA);
        mes.pseudoClassStateChanged(ACTIVA, periodo == Periodo.MES);
        personalizado.pseudoClassStateChanged(ACTIVA, periodo == Periodo.OTRO);
        limpiarFiltros();
        cargar();
    }

    private Cierre cargar() {
        try {
            Cierre cierre = caja.consultar(inicio, fin);
            filas = cierre.movimientos().stream().map(Fila::new).toList();
            String fechas = inicio.equals(fin) ? FECHA.format(fin) : FECHA.format(inicio) + " al " + FECHA.format(fin);
            String cuando = switch (seleccion) {
                case HOY -> "de hoy";
                case AYER -> "de ayer";
                default -> inicio.equals(fin) ? "del día" : "del período";
            };
            EstiloCaja.valor(lblVentasTotales, cierre.vendido());
            EstiloCaja.valor(lblTotalACobrar, cierre.pendiente());
            EstiloCaja.valor(lblTotalCobrado, cierre.cobrado());
            rango.setText(cierre.cantidad() + (cierre.cantidad() == 1 ? " venta · " : " ventas · ") + fechas);
            rango.setTooltip(new Tooltip(rango.getText()));
            leyendaPendiente.setText("De las ventas " + cuando);
            cobroPropio.setText(dinero(cierre.propio()) + " " + cuando);
            cobroAnterior.setText(dinero(cierre.anteriores()) + " de ventas anteriores");
            btnPDF.setDisable(false);
            filtrar();
            return cierre;
        } catch (SQLException | IllegalArgumentException e) {
            filas = List.of();
            for (var l : List.of(lblVentasTotales, lblTotalACobrar, lblTotalCobrado, rango, leyendaPendiente,
                    cobroPropio, cobroAnterior)) {
                l.setText("—");
                l.setTooltip(null);
            }
            btnPDF.setDisable(true);
            filtrar();
            new Alert(Alert.AlertType.ERROR, "No se pudo calcular el cierre. " + e.getMessage()).showAndWait();
            return null;
        }
    }

    @FXML private void limpiarFiltros() {
        buscar.clear();
        cambiar(Filtro.TODOS);
    }

    private void cambiar(Filtro nuevo) {
        filtro = nuevo;
        todos.pseudoClassStateChanged(ACTIVA, filtro == Filtro.TODOS);
        ventas.pseudoClassStateChanged(ACTIVA, filtro == Filtro.VENTAS);
        cobros.pseudoClassStateChanged(ACTIVA, filtro == Filtro.COBROS);
        anteriores.pseudoClassStateChanged(ACTIVA, filtro == Filtro.ANTERIORES);
        filtrar();
    }

    private void filtrar() {
        String texto = SelectorVenta.normal(buscar.getText());
        boolean filtrado = !texto.isEmpty() || filtro != Filtro.TODOS;
        var visibles = filas.stream().filter(f -> f.coincide(texto, filtro)).map(Fila::movimiento).toList();
        movimientos.getSelectionModel().clearSelection();
        movimientos.getItems().setAll(visibles);
        if (!visibles.isEmpty()) movimientos.scrollTo(0);
        String vacia = btnPDF.isDisabled() ? "No se pudo calcular el cierre. Volvé a elegir el período."
                : filtrado ? "Sin coincidencias. Probá con otro filtro." : "No hay movimientos en este período.";
        movimientos.setPlaceholder(new Label(vacia));
        cantidad.setText(Integer.toString(visibles.size()));
        limpiar.setManaged(filtrado);
        limpiar.setVisible(filtrado);
        ayuda.setManaged(!filtrado);
        ayuda.setVisible(!filtrado);
        tituloPie.setText(filtrado ? "Cobrado en las filas visibles" : "Total cobrado");
        subtotal.setText(btnPDF.isDisabled() ? "—" : dinero(visibles.stream().mapToLong(Movimiento::cobrado).sum()));
    }

    @FXML private void exportarPDF() {
        exportarCon(FileChooser::showSaveDialog);
    }

    void exportarCon(BiFunction<FileChooser, Window, File> elegir) {
        Window ventana = vista.getScene().getWindow();
        try {
            var selector = new FileChooser();
            selector.setTitle("Guardar informe de caja");
            selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF (*.pdf)", "*.pdf"));
            if (ultimaCarpetaPdf != null) {
                if (Files.isDirectory(ultimaCarpetaPdf)) selector.setInitialDirectory(ultimaCarpetaPdf.toFile());
                else ultimaCarpetaPdf = null; // Por ejemplo, se desconectó un pendrive.
            }
            selector.setInitialFileName(ReporteCajaPdf.nombreSugerido(ultimaCarpetaPdf, inicio, fin));
            File archivo = elegir.apply(selector, ventana);
            if (archivo == null) return;

            Cierre cierre = cargar();
            if (cierre == null) return;
            Path pdf = ReporteCajaPdf.guardarEn(archivo.toPath(), inicio, fin, cierre, Actualizador.enCasa());
            ultimaCarpetaPdf = pdf.getParent();
            Alert aviso = new Alert(Alert.AlertType.INFORMATION);
            aviso.initOwner(ventana);
            aviso.setTitle("Caja diaria");
            aviso.setHeaderText("Se guardó el informe del período completo");
            aviso.setContentText(pdf.toString());
            aviso.setResizable(true);
            aviso.showAndWait();
        } catch (IOException | DocumentException | IllegalArgumentException | SecurityException e) {
            var aviso = new Alert(Alert.AlertType.ERROR,
                    "No se pudo guardar el informe. Revisá el nombre y la carpeta elegida.\n" + e.getMessage());
            aviso.initOwner(ventana);
            aviso.showAndWait();
        }
    }
}
