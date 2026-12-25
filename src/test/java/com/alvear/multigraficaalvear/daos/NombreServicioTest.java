package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class NombreServicioTest {
    @Test void migrarDosVecesYRenombrarNoCambiaVentasNiPrecios() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:"); var stmt = db.createStatement()) {
            stmt.execute("CREATE TABLE detalle_ventas(id INTEGER PRIMARY KEY, venta_id INTEGER, servicio_id INTEGER, cantidad INTEGER, precio_unitario REAL)");
            stmt.execute("CREATE TABLE servicios(id INTEGER PRIMARY KEY, nombre TEXT, categoria TEXT, precio_sugerido REAL)");
            stmt.execute("INSERT INTO servicios VALUES(1,'Lona','Impresión',123.45)");
            stmt.execute("INSERT INTO detalle_ventas VALUES(1,1,1,3,86.75)");
            DatabaseInitializer.initializeDatabase(db);
            var detalles = new DetalleVentaDAO(db);
            stmt.execute("UPDATE servicios SET nombre='Lona nueva', precio_sugerido=200");
            detalles.insertar(2, new DetalleVenta(0,1,2,198.5));
            stmt.execute("UPDATE servicios SET nombre='Otro nombre', precio_sugerido=450");
            DatabaseInitializer.initializeDatabase(db);
            assertEquals("Lona",detalles.listarPorVenta(1).get(0).getNombreServicio());
            assertEquals(86.75,detalles.listarPorVenta(1).get(0).getPrecioUnitario());
            assertEquals("Lona nueva",detalles.listarPorVenta(2).get(0).getNombreServicio());
            assertEquals(198.5,detalles.listarPorVenta(2).get(0).getPrecioUnitario());
        }
    }
}
