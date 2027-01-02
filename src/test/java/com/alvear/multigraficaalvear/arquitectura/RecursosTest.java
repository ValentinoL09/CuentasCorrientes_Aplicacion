package com.alvear.multigraficaalvear.arquitectura;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RecursosTest {
    private static final String RAIZ = "/com/alvear/multigraficaalvear/";

    @Test void conservaLosIconosActualesYElLogo() {
        assertNotNull(getClass().getResource(RAIZ + "images/logo.jpg"));
        for (String nombre : List.of("caja","clientes","cuenta_corriente","impresora","inicio",
                "respaldo","salir","servicios","ventas","ventas-claro")) {
            assertNotNull(getClass().getResource(RAIZ + "images/menu/" + nombre + ".png"), nombre);
        }
    }

    @Test void excluyeLasVistasRetiradasYLosIconosAntiguos() {
        for (String ruta : List.of("views/LoginView.fxml","views/TiposVentaView.fxml","css/styles.css",
                "controllers/LoginController.class","controllers/TiposVentaController.class",
                "daos/TipoVentaDAO.class","models/TipoVenta.class","ventas/TiposVenta.class")) {
            assertNull(getClass().getResource(RAIZ + ruta), ruta);
        }
        for (String nombre : List.of("caja","clientes","contrasena","cuenta_corriente","servicios","usuarios","ventas")) {
            assertNull(getClass().getResource(RAIZ + "images/" + nombre + ".png"), nombre);
        }
    }
}
