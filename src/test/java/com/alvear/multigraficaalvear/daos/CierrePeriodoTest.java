package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.caja.FiltroMovimientos;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.reportes.ReporteCajaPdf;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CierrePeriodoTest {
    private static final LocalDate DIA = LocalDate.of(2025, 2, 1);
    private Connection db;
    private CajaDAO caja;

    @BeforeEach void abrir() throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        caja = new CajaDAO(db);
        ejecutar("INSERT INTO clientes (nombre_empresa) VALUES ('Taller Sur'), ('Gráfica Norte'), ('Ruta 1')");
        ejecutar("""
                INSERT INTO ventas (id, cliente_id, fecha, detalle, monto_total, monto_recibido) VALUES
                (1, 1, '2025-01-31', 'Ploteo', 100000, 80000),
                (10, 2, '2025-02-01', 'Logo', 25000, 25000),
                (11, 2, '2025-02-01', 'Cartel', 40000, 10000),
                (20, 3, '2025-02-01', 'Lona', 30000, 15000),
                (21, 2, '2025-02-01', 'Calendarios 2027', 18500, 0)
                """);
        ejecutar("""
                INSERT INTO pagos_cuenta_corriente (venta_id, fecha, monto_pagado) VALUES
                (1, '2025-01-31', 60000), (1, '2025-02-01', 20000),
                (10, '2025-02-01', 25000), (11, '2025-02-01', 10000), (20, '2025-02-01', 15000)
                """);
    }

    private void ejecutar(String sql) throws SQLException {
        try (var stmt = db.createStatement()) { stmt.executeUpdate(sql); }
    }

    @AfterEach void cerrar() throws SQLException { db.close(); }

    @Test void filtrarLaTablaNoRecortaElPdfNiDuplicaElCobroAnterior(@TempDir Path carpeta) throws Exception {
        var cierre = caja.consultar(DIA, DIA);
        var filtro = new FiltroMovimientos(cierre.movimientos());
        var resultado = filtro.aplicar("#1", FiltroMovimientos.Filtro.TODOS);
        assertEquals(1, resultado.filas().size());
        assertEquals(2_000_000, resultado.cobrado());
        assertEquals(7_000_000, cierre.cobrado());
        assertEquals(11_350_000, cierre.vendido());
        assertEquals(6_350_000, cierre.pendiente());
        var archivo = ReporteCajaPdf.guardar(carpeta, DIA, DIA, cierre, true);
        var pdf = new PdfReader(Files.readAllBytes(archivo));
        try {
            StringBuilder texto = new StringBuilder();
            for (int p = 1; p <= pdf.getNumberOfPages(); p++) {
                texto.append(PdfTextExtractor.getTextFromPage(pdf, p));
            }
            for (var dato : List.of("113.500", "63.500", "70.000", "50.000", "20.000",
                    "Taller Sur", "Gráfica Norte", "Calendarios 2027", "Ruta 1")) {
                assertTrue(texto.toString().contains(dato), dato);
            }
        } finally {
            pdf.close();
        }
    }

    @Test void corregirUnCobroDeFebreroNoCambiaElCierreDeEnero() throws SQLException {
        var enero = DIA.minusDays(1);
        var antes = caja.consultar(enero, enero);
        var venta = new VentaDAO(db).obtenerTodas().stream().filter(v -> v.getId() == 1).findFirst().orElseThrow();
        var pagos = new PagoDAO(db);
        pagos.corregirMonto(venta, pagos.obtenerPorVenta(1).get(1), 19999.99);
        assertEquals(antes, caja.consultar(enero, enero));
        assertEquals(4_000_000, antes.pendiente());
        var febrero = caja.consultar(DIA, DIA);
        assertEquals(1_999_999, febrero.anteriores());
        assertEquals(6_999_999, febrero.cobrado());
        var ambos = caja.consultar(enero, DIA);
        assertEquals(0, ambos.anteriores());
        assertEquals(12_999_999, ambos.cobrado());
        assertEquals(8_350_001, ambos.pendiente());
    }

    @Test void noOcultaUnaVentaSinFechaSiSeCobroDuranteElPeriodo() throws SQLException {
        ejecutar("UPDATE ventas SET fecha = NULL WHERE id = 1");
        var error = assertThrows(SQLException.class, () -> caja.consultar(DIA, DIA));
        assertTrue(error.getMessage().contains("#1"));
    }

    @Test void rechazaFechaDePagoIlegibleAunqueLaVentaEsteEnElPeriodo() throws SQLException {
        ejecutar("UPDATE pagos_cuenta_corriente SET fecha='incorrecta' WHERE venta_id=10");
        var error = assertThrows(SQLException.class, () -> caja.consultar(DIA, DIA));
        assertTrue(error.getMessage().contains("#10"));
    }
}
