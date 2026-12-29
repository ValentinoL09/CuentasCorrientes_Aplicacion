package com.alvear.multigraficaalvear.reportes;

import com.alvear.multigraficaalvear.caja.Cierre;
import com.alvear.multigraficaalvear.caja.Cierre.*;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReporteCajaPdfTest {
    private final LocalDate dia = LocalDate.of(2025, 3, 10);
    @TempDir Path carpeta;

    private List<String> paginas(Path pdf) throws Exception {
        PdfReader reader = new PdfReader(Files.readAllBytes(pdf));
        try {
            var texto = new ArrayList<String>();
            for (int n = 1; n <= reader.getNumberOfPages(); n++)
                texto.add(PdfTextExtractor.getTextFromPage(reader, n).replaceAll("\\s+", " "));
            return texto;
        } finally {
            reader.close();
        }
    }

    @Test void saldosPorPagoAnteriorSinRepetirElHistorial() throws Exception {
        var v = new VentaAlCierre(84, 1, "Gráfica Sur", "Lona", dia.minusDays(2), 10000, 1500,
                List.of(new Abono(1, dia.minusDays(1), 1000, false),
                        new Abono(2, dia, 4500, false), new Abono(3, dia, 3000, false)));
        var cierre = new Cierre(0, 0, 7500, 0, List.of(new Movimiento(dia, v, Tipo.ANTERIOR, 4500),
                new Movimiento(dia, v, Tipo.ANTERIOR, 3000)));
        DetalleCaja detalle = DetalleCaja.de(cierre, dia, dia);
        assertEquals(2, detalle.cantidadPagos());
        assertEquals(4500, detalle.anteriores().get(0).previo());
        assertEquals(1500, detalle.anteriores().get(0).saldo());
        assertEquals(9000, detalle.anteriores().get(1).previo());
        String texto = paginas(ReporteCajaPdf.guardar(carpeta, dia, dia, cierre, false)).get(0);
        assertTrue(texto.contains("Pago #2") && texto.contains("Pago #3"));
        assertFalse(texto.contains("Pago #1"));
        assertTrue(texto.contains("No se registraron ventas"));
        assertFalse(texto.contains("datos ficticios"));
    }

    @Test void anticipoYAbonosDeLaMismaVentaConCentavos() throws Exception {
        var v = new VentaAlCierre(123, 1, "Café", "Señalética", dia, 10000, 1499,
                List.of(new Abono(0, dia, 2000, true), new Abono(10, dia, 5000, false),
                        new Abono(11, dia.plusDays(1), 1501, false)));
        Cierre cierre = new Cierre(10000, 8501, 0, 1, List.of(new Movimiento(dia, v, Tipo.VENTA, 7000),
                new Movimiento(dia.plusDays(1), v, Tipo.PAGO, 1501)));
        var datos = DetalleCaja.de(cierre, dia, dia.plusDays(1));
        assertEquals(3, datos.cantidadPagos());
        assertEquals(1, datos.ventas().size());
        assertEquals(1, datos.parciales());
        String texto = paginas(ReporteCajaPdf.guardar(carpeta, dia, dia.plusDays(1), cierre, true)).get(0);
        assertTrue(texto.contains("Anticipo") && texto.contains("Pago #11") && texto.contains("Pago #10"));
        assertTrue(texto.contains("85,01") && texto.contains("14,99"));
        assertTrue(texto.contains("Café") && texto.contains("Señalética"));
        assertTrue(texto.contains("datos ficticios"));
    }

    @Test void exportarDosVecesNoReemplazaInformesYAdmiteDiasVacios() throws Exception {
        var vacio = new Cierre(0, 0, 0, 0, List.of());
        Path uno = ReporteCajaPdf.guardar(carpeta, dia, dia, vacio, false);
        byte[] bytes = Files.readAllBytes(uno);
        Path dos = ReporteCajaPdf.guardar(carpeta, dia, dia, vacio, true);
        assertTrue(dos.getFileName().toString().endsWith(" (2).pdf"));
        assertArrayEquals(bytes, Files.readAllBytes(uno));
        assertTrue(paginas(dos).get(0).contains("No hubo cobros"));
    }

    @Test void paginaSinPerderVentasNiDetallesLargos() throws Exception {
        var filas = new ArrayList<Movimiento>();
        for (int i = 1; i <= 42; i++) {
            var venta = new VentaAlCierre(i, i, "Cliente " + i,
                    i == 20 ? "Ploteo ".repeat(550) + "fin-de-texto" : "Trabajo " + i,
                    dia, 100000, 100000, List.of());
            filas.add(new Movimiento(dia, venta, Tipo.VENTA, 0));
        }
        var cierre = new Cierre(4200000, 0, 0, 42, filas);
        var hojas = paginas(ReporteCajaPdf.guardar(carpeta, dia, dia, cierre, false));
        assertTrue(hojas.size() > 3);
        for (String texto : hojas) {
            assertTrue(texto.contains("CAJA DIARIA") && texto.contains("Página"));
            if (texto.contains("Trabajo ")) assertTrue(texto.contains("Cliente y trabajo"));
        }
        assertTrue(String.join(" ", hojas).contains("fin-de-texto"));
        assertTrue(hojas.get(hojas.size() - 1).contains("Total cobrado del día")
                || hojas.get(hojas.size() - 1).contains("Total cobrado el"));
    }

    @Test void evitaCrearUnPdfConTotalesInconsistentes() throws Exception {
        var invalido = new Cierre(0, 0, 1, 0, List.of());
        assertThrows(IllegalArgumentException.class,
                () -> ReporteCajaPdf.guardar(carpeta, dia, dia, invalido, false));
        try (var archivos = Files.list(carpeta)) { assertEquals(0, archivos.count()); }
    }

    @Test void proponeNombreSegunPeriodoYEvitaNombresOcupados() throws Exception {
        String sugerido = "Reporte_Caja_2025-03-10_al_2025-03-11.pdf";
        assertEquals(sugerido, ReporteCajaPdf.nombreSugerido(null, dia, dia.plusDays(1)));
        Files.writeString(carpeta.resolve(sugerido), "cierre anterior");
        String otro = ReporteCajaPdf.nombreSugerido(carpeta, dia, dia.plusDays(1));
        assertEquals("Reporte_Caja_2025-03-10_al_2025-03-11 (2).pdf", otro);
        assertFalse(Files.exists(carpeta.resolve(otro)));
        assertEquals(sugerido, ReporteCajaPdf.nombreSugerido(Files.createDirectory(carpeta.resolve("otra")),
                dia, dia.plusDays(1)));
    }

    @Test void destinoPersonalizadoAdmiteAcentosYEspacios() throws Exception {
        var vacio = new Cierre(0, 0, 0, 0, List.of());
        Path destino = Files.createDirectory(carpeta.resolve("Cierres del año"));
        Path pdf = ReporteCajaPdf.guardarEn(destino.resolve("Día 10.03"), dia, dia, vacio, false);
        assertEquals(destino.resolve("Día 10.03.pdf"), pdf);
        assertEquals(1, paginas(pdf).size());
        Path mayusculas = ReporteCajaPdf.guardarEn(destino.resolve("Caja.PDF"), dia, dia, vacio, false);
        assertEquals(destino.resolve("Caja.PDF"), mayusculas);
        assertEquals(1, paginas(mayusculas).size());
    }

    @Test void alRepetirNombrePersonalizadoConservaElOriginalYLasCopias() throws Exception {
        Path original = carpeta.resolve("Turno tarde.pdf");
        Path copia = carpeta.resolve("Turno tarde (2).pdf");
        Files.writeString(original, "anterior");
        Files.writeString(copia, "segunda");
        Path nuevo = ReporteCajaPdf.guardarEn(carpeta.resolve("Turno tarde"), dia, dia,
                new Cierre(0, 0, 0, 0, List.of()), false);
        assertEquals(carpeta.resolve("Turno tarde (3).pdf"), nuevo);
        assertEquals("anterior", Files.readString(original));
        assertEquals("segunda", Files.readString(copia));
        assertEquals(1, paginas(nuevo).size());
    }

    @Test void siLaCarpetaDesapareceNoGuardaEnOtraUbicacion() throws Exception {
        var vacio = new Cierre(0, 0, 0, 0, List.of());
        Path dispositivo = Files.createDirectory(carpeta.resolve("Extraíble"));
        Files.delete(dispositivo);
        assertThrows(java.io.IOException.class, () ->
                ReporteCajaPdf.guardarEn(dispositivo.resolve("informe.pdf"), dia, dia, vacio, false));
        assertThrows(IllegalArgumentException.class, () ->
                ReporteCajaPdf.guardarEn(carpeta.resolve(".pdf"), dia, dia, vacio, false));
        assertThrows(IllegalArgumentException.class, () ->
                ReporteCajaPdf.guardarEn(carpeta, dia, dia, vacio, false));
        try (var archivos = Files.list(carpeta)) { assertEquals(0, archivos.count()); }
    }
}
