package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.CajaDAO;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;

import java.io.FileOutputStream;
import java.time.LocalDate;
import java.sql.SQLException;
import java.util.Locale;

public class CajaDiariaController {

    @FXML private DatePicker dpFechaInicio;
    @FXML private DatePicker dpFechaFin;
    
    @FXML private Label lblVentasTotales; 
    @FXML private Label lblTotalACobrar;   
    @FXML private Label lblTotalCobrado;   

    private final CajaDAO caja = new CajaDAO();

    // =========================================================================
    // PERSISTENCIA DE SESIÓN
    // Guardamos las fechas estáticamente para que no se borren al cambiar de pestaña
    // =========================================================================
    private static LocalDate sesionFechaInicio = LocalDate.now();
    private static LocalDate sesionFechaFin = LocalDate.now();

    @FXML
    public void initialize() {
        // 1. Bloqueamos el teclado para que no puedan escribir fechas inválidas a mano
        dpFechaInicio.setEditable(false);
        dpFechaFin.setEditable(false);

        // 2. Aplicamos las reglas de negocio (no fechas futuras, no desfasajes)
        configurarRestriccionesFechas();

        // 3. Restauramos las fechas que el usuario había elegido antes de cambiar de pestaña
        dpFechaInicio.setValue(sesionFechaInicio);
        dpFechaFin.setValue(sesionFechaFin);

        // 4. Forzamos un recálculo. Esto es clave: si el usuario hizo una venta en otra 
        // pestaña y volvió a la Caja, los números se van a actualizar solos al instante.
        calcularCaja(sesionFechaInicio, sesionFechaFin);
    }

    private void configurarRestriccionesFechas() {
        // RESTRICCIONES: FECHA DE INICIO
        dpFechaInicio.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (empty || date == null) {
                    setDisable(true);
                    return;
                }
                
                LocalDate fechaFin = dpFechaFin.getValue();
                
                // Regla: No puede ser en el futuro || No puede ser mayor a la Fecha Fin
                if (date.isAfter(LocalDate.now()) || (fechaFin != null && date.isAfter(fechaFin))) {
                    setDisable(true);
                    setStyle("-fx-background-color: #ffcdd2;"); // Rojo pastel
                } else {
                    setDisable(false);
                    setStyle(""); // IMPORTANTE: Limpiar el color si la celda se recicla
                }
            }
        });

        // RESTRICCIONES: FECHA DE FIN
        dpFechaFin.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (empty || date == null) {
                    setDisable(true);
                    return;
                }
                
                LocalDate fechaInicio = dpFechaInicio.getValue();
                
                // Regla: No puede ser en el futuro || No puede ser menor a la Fecha Inicio
                if (date.isAfter(LocalDate.now()) || (fechaInicio != null && date.isBefore(fechaInicio))) {
                    setDisable(true);
                    setStyle("-fx-background-color: #ffcdd2;"); 
                } else {
                    setDisable(false);
                    setStyle("");
                }
            }
        });
    }

    @FXML
    private void calcularCajaDesdeBoton() {
        calcularCaja(dpFechaInicio.getValue(), dpFechaFin.getValue());
    }

    private String formatear(double valor) {
        return String.format(Locale.forLanguageTag("es-AR"), "%,.2f", valor);
    }

    private CajaDAO.Resumen calcularCaja(LocalDate inicio, LocalDate fin) {
        try {
            CajaDAO.Resumen resumen = caja.calcular(inicio, fin);
            sesionFechaInicio = inicio;
            sesionFechaFin = fin;
            lblVentasTotales.setText(formatear(resumen.ventas()));
            lblTotalACobrar.setText(formatear(resumen.pendiente()));
            lblTotalCobrado.setText(formatear(resumen.cobrado()));
            return resumen;
        } catch (SQLException | IllegalArgumentException e) {
            lblVentasTotales.setText("—");
            lblTotalACobrar.setText("—");
            lblTotalCobrado.setText("—");
            new Alert(Alert.AlertType.ERROR, "No se pudo calcular el cierre. " + e.getMessage()).showAndWait();
            return null;
        }
    }

    @FXML
    private void exportarPDF() {
        LocalDate inicio = dpFechaInicio.getValue();
        LocalDate fin = dpFechaFin.getValue();
        CajaDAO.Resumen resumen = calcularCaja(inicio, fin);
        if (resumen == null) return;
        try {
            String fechaInicio = inicio.toString();
            String fechaFin = fin.toString();
            String nombreArchivo = "Reporte_Caja_" + fechaInicio + "_al_" + fechaFin + ".pdf";

            Document document = new Document();
            PdfWriter.getInstance(document, new FileOutputStream(nombreArchivo));
            document.open();

            Font fuenteTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, BaseColor.BLACK);
            Font fuenteSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 12, BaseColor.DARK_GRAY);
            Font fuenteTablaHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, BaseColor.WHITE);
            Font fuenteTablaBody = FontFactory.getFont(FontFactory.HELVETICA, 12, BaseColor.BLACK);
            Font fuenteDestacada = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new BaseColor(39, 174, 96)); // Verde

            Paragraph titulo = new Paragraph("Reporte de Cierre de Caja", fuenteTitulo);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingAfter(10);
            document.add(titulo);

            Paragraph fechas = new Paragraph("Período: " + fechaInicio + " hasta " + fechaFin, fuenteSubtitulo);
            fechas.setAlignment(Element.ALIGN_CENTER);
            fechas.setSpacingAfter(30);
            document.add(fechas);

            PdfPTable tabla = new PdfPTable(2);
            tabla.setWidthPercentage(80);
            tabla.setWidths(new float[]{2f, 1f});

            BaseColor colorMorado = new BaseColor(138, 43, 226);
            
            PdfPCell celdaHeader1 = new PdfPCell(new Phrase("Concepto", fuenteTablaHeader));
            celdaHeader1.setBackgroundColor(colorMorado);
            celdaHeader1.setHorizontalAlignment(Element.ALIGN_CENTER);
            celdaHeader1.setPadding(10);
            tabla.addCell(celdaHeader1);

            PdfPCell celdaHeader2 = new PdfPCell(new Phrase("Monto", fuenteTablaHeader));
            celdaHeader2.setBackgroundColor(colorMorado);
            celdaHeader2.setHorizontalAlignment(Element.ALIGN_CENTER);
            celdaHeader2.setPadding(10);
            tabla.addCell(celdaHeader2);

            PdfPCell celdaF1 = new PdfPCell(new Phrase("Ventas Totales", fuenteTablaBody));
            celdaF1.setPadding(10);
            tabla.addCell(celdaF1);
            PdfPCell celdaF1V = new PdfPCell(new Phrase("$ " + formatear(resumen.ventas()), fuenteTablaBody));
            celdaF1V.setHorizontalAlignment(Element.ALIGN_RIGHT);
            celdaF1V.setPadding(10);
            tabla.addCell(celdaF1V);

            PdfPCell celdaF2 = new PdfPCell(new Phrase("Pendiente al cierre de las ventas del período", fuenteTablaBody));
            celdaF2.setPadding(10);
            tabla.addCell(celdaF2);
            PdfPCell celdaF2V = new PdfPCell(new Phrase("$ " + formatear(resumen.pendiente()), fuenteTablaBody));
            celdaF2V.setHorizontalAlignment(Element.ALIGN_RIGHT);
            celdaF2V.setPadding(10);
            tabla.addCell(celdaF2V);

            PdfPCell celdaF3 = new PdfPCell(new Phrase("TOTAL COBRADO", fuenteDestacada));
            celdaF3.setHorizontalAlignment(Element.ALIGN_RIGHT);
            celdaF3.setPadding(15);
            tabla.addCell(celdaF3);
            PdfPCell celdaF3V = new PdfPCell(new Phrase("$ " + formatear(resumen.cobrado()), fuenteDestacada));
            celdaF3V.setHorizontalAlignment(Element.ALIGN_RIGHT);
            celdaF3V.setPadding(15);
            tabla.addCell(celdaF3V);

            document.add(tabla);

            Paragraph emision = new Paragraph("\n\nReporte generado el: " + LocalDate.now().toString(), fuenteSubtitulo);
            emision.setAlignment(Element.ALIGN_RIGHT);
            document.add(emision);

            document.close();

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("PDF Generado exitosamente");
            alert.setHeaderText(null);
            alert.setContentText("El reporte se ha guardado correctamente como:\n" + nombreArchivo);
            alert.showAndWait();

        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "No se pudo guardar el PDF. Compruebe que el archivo esté cerrado y que tenga permisos de escritura.").showAndWait();
        }
    }
}