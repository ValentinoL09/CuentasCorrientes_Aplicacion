package com.alvear.multigraficaalvear.interfaz;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.daos.ServicioDAO;
import com.alvear.multigraficaalvear.daos.VentaDAO;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.models.Venta;
import javafx.scene.control.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static com.alvear.multigraficaalvear.interfaz.DialogosFX.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EntornoFX.class)
class CatalogosTest {
    @TempDir Path carpeta;
    private DatabaseConnection base;
    private Menu menu;
    @Test void ordenClientesMantieneRotulosYDimensiones() throws Exception {
        abrir("btnClientes", () -> comprobarSelector("orden", 234, 5, 3, "Ordenar · Mayor deuda"));
    }

    @Test void ordenServiciosYCategoriaSonIndependientes() throws Exception {
        abrir("btnServicios", () -> {
            comprobarSelector("orden", 260, 7, 4, "Ordenar · Menor precio");
            var categorias = (ComboBox<?>) menu.buscar("categoria");
            comprobarSelector("categoria", 260, 7, categorias.getItems().indexOf("Vinilos"), "Vinilos");
            assertEquals(4, ((ComboBox<?>) menu.buscar("orden")).getSelectionModel().getSelectedIndex());
        });
    }

    private void comprobarSelector(String id, int ancho, int filas, int indice, String titulo) {
        var combo = (ComboBox<?>) menu.buscar(id);
        var skin = (javafx.scene.control.skin.ComboBoxListViewSkin<?>) combo.getSkin();
        var popup = (ListView<?>) skin.getPopupContent();
        assertEquals("listaOrden", popup.getId());
        assertEquals(42, popup.getFixedCellSize());
        assertEquals(ancho, popup.getMinWidth());
        assertEquals(filas, combo.getVisibleRowCount());
        assertTrue(popup.getStylesheets().stream().anyMatch(css -> css.endsWith("/cuentas.css")));
        combo.getSelectionModel().select(indice);
        combo.applyCss();
        combo.layout();
        assertEquals(titulo, combo.getTooltip().getText());
        assertNotNull(combo.getButtonCell().getGraphic());
    }


    @FunctionalInterface
    private interface Recorrido { void probar() throws Exception; }

    private void abrir(String acceso, Recorrido recorrido) throws Exception {
        try (var conexion = DatabaseConnection.abrir(carpeta.resolve("catalogos.db"), true)) {
            base = conexion;
            try (var st = base.obtener().createStatement()) {
                st.executeUpdate("""
                        INSERT INTO clientes(id,nombre_empresa,encargado,telefono_alternativo,cuit) VALUES
                        (12,'Taller Sur','Ana Vera','2625 555 202','30-71550001-3'),
                        (27,'Taller Sur','Bruno Paz',NULL,NULL),
                        (30,'Gráfica Norte',NULL,NULL,NULL),(31,'Estudio Lago',NULL,NULL,NULL)
                        """);
                st.executeUpdate("""
                        INSERT INTO servicios(id,nombre,categoria,precio_sugerido) VALUES
                        (12,'Impresión','Vinilos',12500),(27,'Impresión','Lonas',12500),
                        (31,'Diseño a medida','Diseño',NULL),(42,'Tarjetas','Papelería',8000)
                        """);
            }
            venta(12, 12, 10000, 8000);
            venta(27, 27, 50000, 0);
            venta(30, 42, 8000, 8000);
            menu = new Menu(base);
            var ventana = menu.mostrar();
            try {
                menu.pulsar(acceso);
                recorrido.probar();
            } finally {
                ventana.hide();
            }
        }
    }

    private void venta(int cliente, int servicio, double total, double recibido) throws SQLException {
        var venta = new Venta(cliente, servicio == 42 ? "Tarjetas" : "Impresión",
                total, recibido, LocalDate.now(), "Muestra");
        new VentaDAO(base).registrar(venta, List.of(new DetalleVenta(0, servicio, 1, total)));
    }

    private String texto(String id) { return ((Label) menu.buscar(id)).getText(); }

    private static TextField campo(DialogPane panel, String id) {
        return assertInstanceOf(TextField.class, panel.lookup("#" + id), id);
    }

    private FichaServicio servicio(int id) throws SQLException {
        return new ServicioDAO(base).catalogo().stream().filter(s -> s.id() == id)
                .findFirst().orElseThrow().ficha();
    }

    @Test void abreLaCuentaDelHomonimoElegidoSinMezclarDeudas() throws Exception {
        abrir("btnClientes", () -> {
            menu.escribir("txtBuscar", "Taller Sur");
            assertEquals("2 clientes", texto("cantidad"));
            menu.escribir("txtBuscar", "Bruno");
            assertEquals("Cliente #027", texto("numeroCliente"));
            menu.importe("deudaCliente", "$ 50.000");
            menu.accion("btnVerCuenta");
            menu.importe("deudaCliente", "$ 50.000");
            menu.importe("saldoVenta", "$ 50.000");
            menu.volver();
            assertEquals("$ 52.000", menu.texto("lblPendiente"));
        });
    }

    @Test void combinaElTelefonoAlternativoConLosFiltrosDeCuenta() throws Exception {
        abrir("btnClientes", () -> {
            menu.accion("filtro-DEUDA");
            assertEquals("2 clientes", texto("cantidad"));
            menu.escribir("txtBuscar", "2625555202");
            assertEquals("1 cliente", texto("cantidad"));
            assertEquals("Cliente #012", texto("numeroCliente"));
            menu.accion("filtro-AL_DIA");
            assertTrue(menu.buscar("sinSeleccion").isVisible());
            menu.accion("btnLimpiar");
            assertEquals("Cliente #030", texto("numeroCliente"));
            menu.accion("filtro-SIN_VENTAS");
            assertEquals("Cliente #031", texto("numeroCliente"));
            assertEquals("Todavía sin movimientos", texto("ultimaVenta"));
        });
    }

    @Test void bloqueaElCuitRepetidoYExigeConfirmacionExplicitaParaOtroHomonimo() throws Exception {
        abrir("btnClientes", () -> {
            responder(() -> menu.accion("btnNuevo"), p -> {
                campo(p, "txtNombreEmpresa").setText("Taller Sur");
                var guardar = boton(p, ButtonBar.ButtonData.OK_DONE);
                assertFalse(guardar.isDefaultButton());
                campo(p, "txtCuit").setText("30715500013");
                assertTrue(guardar.isDisabled());
                campo(p, "txtCuit").clear();
                campo(p, "txtEncargado").setText("Clara");
                assertEquals("Guardar como otro cliente", guardar.getText());
                assertFalse(guardar.isDefaultButton());
                aceptar("Nuevo cliente").accept(p);
            });
            var clientes = new ClienteDAO(base).listar();
            assertEquals(5, clientes.size());
            assertEquals(3, clientes.stream().filter(c -> "Taller Sur".equals(c.getNombreEmpresa())).count());
            assertEquals(1, clientes.stream().filter(c -> "Clara".equals(c.getEncargado())).count());
            assertEquals(1, clientes.stream().filter(c -> "30-71550001-3".equals(c.getCuit())).count());
        });
    }

    @Test void permiteCorregirUnAltaInvalidaSinCrearDosFichas() throws Exception {
        abrir("btnClientes", () -> {
            responder(() -> menu.accion("btnNuevo"), p -> {
                boton(p, ButtonBar.ButtonData.OK_DONE).fire();
                assertTrue(p.lookup("#errorCliente").isVisible());
                campo(p, "txtNombreEmpresa").setText(" Estudio Sol ");
                assertFalse(p.lookup("#errorCliente").isVisible());
                aceptar("Nuevo cliente").accept(p);
            });
            assertEquals("Estudio Sol", texto("nombreCliente"));
            assertEquals(5, new ClienteDAO(base).listar().size());
        });
    }

    @Test void descartarUnaEdicionNoAfectaAlClienteConVentas() throws Exception {
        abrir("btnClientes", () -> {
            menu.escribir("txtBuscar", "#12");
            responder(() -> menu.accion("btnEditar"), p -> {
                assertTrue(p.lookup("#btnEliminar").isDisabled());
                campo(p, "txtNombreEmpresa").setText("Otro nombre");
                cancelar(p);
            }, aceptar("¿Descartar los cambios?"));
            assertEquals("Taller Sur", texto("nombreCliente"));
            menu.importe("deudaCliente", "$ 2.000");
            assertEquals("Taller Sur", new ClienteDAO(base).listar().stream()
                    .filter(c -> c.getId() == 12).findFirst().orElseThrow().getNombreEmpresa());
        });
    }

    @Test void eliminarYDeshacerConservaElNumeroDeCliente() throws Exception {
        abrir("btnClientes", () -> {
            menu.escribir("txtBuscar", "#31");
            responder(() -> menu.accion("btnEditar"), p -> ((Button) p.lookup("#btnEliminar")).fire(),
                    aceptar("¿Eliminar a Estudio Lago?"));
            assertEquals(3, new ClienteDAO(base).listar().size());
            responder(() -> menu.accion("btnHistorialClientes"), p -> ((Button) p.lookup(".deshacer")).fire(),
                    aceptar("¿Deshacer el cambio en Estudio Lago?"));
            assertEquals("Cliente #031", texto("numeroCliente"));
            assertEquals("Estudio Lago", texto("nombreCliente"));
            assertEquals(4, new ClienteDAO(base).listar().size());
        });
    }

    @Test void elNumeroSinNumeralDistingueServiciosYLaCalculadoraRespetaLaCotizacion() throws Exception {
        abrir("btnServicios", () -> {
            menu.escribir("txtBuscar", "12");
            assertEquals("1 servicio", texto("cantidad"));
            assertTrue(texto("numeroServicio").contains("#012"));
            menu.accion("btnMas");
            menu.importe("estimado", "$ 25.000");
            menu.accion("btnMenos");
            menu.importe("estimado", "$ 12.500");
            assertTrue(menu.buscar("btnMenos").isDisabled());
            menu.escribir("txtBuscar", "31");
            assertEquals("A cotizar", texto("precioFicha"));
            assertFalse(menu.buscar("calculadora").isVisible());
            assertTrue(menu.buscar("cotizar").isVisible());
            assertNull(servicio(31).precio());
        });
    }

    @Test void elAltaACotizarConservaElIconoElegidoEnElBanco() throws Exception {
        abrir("btnServicios", () -> {
            responder(() -> menu.accion("btnNuevo"), p -> {
                campo(p, "txtNombre").setText("Instalación");
                campo(p, "txtPrecioSugerido").setText("1500");
                ((CheckBox) p.lookup("#aCotizar")).fire();
                assertTrue(campo(p, "txtPrecioSugerido").isDisabled());
                ((Button) p.lookup("#btnElegirIcono")).fire();
                assertEquals("Elegido a mano", ((Label) p.lookup("#modoIcono")).getText());
                aceptar("Nuevo servicio").accept(p);
            }, banco -> ((Button) banco.lookup("#icono-bandera")).fire());
            var nuevo = new ServicioDAO(base).catalogo().stream().map(e -> e.ficha())
                    .filter(s -> s.nombre().equals("Instalación")).findFirst().orElseThrow();
            assertEquals("bandera", nuevo.icono());
            assertNull(nuevo.precio());
            assertEquals("A cotizar", texto("precioFicha"));
        });
    }

    @Test void elServicioConVentasNoSeEliminaYElPrecioNuevoNoReescribeLaVenta() throws Exception {
        abrir("btnServicios", () -> {
            menu.escribir("txtBuscar", "#12");
            responder(() -> menu.accion("btnEditar"), p -> {
                assertTrue(p.lookup("#btnEliminar").isDisabled());
                campo(p, "txtPrecioSugerido").setText("15000");
                aceptar("Editar servicio #12").accept(p);
            });
            assertEquals(15000.0, servicio(12).precio());
            assertEquals(12500.0, servicio(27).precio());
            comprobarVentaAnterior();
        });
    }

    private void comprobarVentaAnterior() throws SQLException {
        try (var st = base.obtener().createStatement();
             var rs = st.executeQuery("""
                     SELECT precio_unitario, monto_total, monto_recibido
                     FROM detalle_ventas d JOIN ventas v ON d.venta_id=v.id WHERE d.servicio_id=12
                     """)) {
            assertTrue(rs.next());
            assertEquals(10000, rs.getDouble(1));
            assertEquals(10000, rs.getDouble(2));
            assertEquals(8000, rs.getDouble(3));
            assertFalse(rs.next());
        }
    }

    private void elegirImpresiones() {
        menu.accion("btnPrecios");
        menu.escribir("txtBuscar", "impresion");
        assertEquals("2 servicios", texto("cantidad"));
        menu.accion("marcarTodos");
        menu.escribir("porcentaje", "10");
    }

    @Test void soloVisiblesRespetaElFiltroAunqueCoincidanNombreYPrecio() throws Exception {
        abrir("btnServicios", () -> {
            elegirImpresiones();
            var categorias = (ComboBox<?>) menu.buscar("categoria");
            categorias.getSelectionModel().select(categorias.getItems().indexOf("Vinilos"));
            assertEquals("2 en total · 1 fuera del filtro", texto("seleccionados"));
            responder(() -> menu.accion("btnRevisar"), p -> {
                ((Button) p.lookup("#soloVisibles")).fire();
                assertTrue(((CheckBox) p.lookup("#incluir-12")).isSelected());
                assertFalse(((CheckBox) p.lookup("#incluir-27")).isSelected());
                assertEquals("Aplicar a 1 servicio", boton(p, ButtonBar.ButtonData.OK_DONE).getText());
                aceptar("Revisar cambios").accept(p);
            });
            assertEquals(13750.0, servicio(12).precio());
            assertEquals(12500.0, servicio(27).precio());
            assertNull(servicio(31).precio());
            assertEquals(8000.0, servicio(42).precio());
            comprobarVentaAnterior();
        });
    }

    @Test void quitarTodasLasFilasBloqueaAplicarYVolverNoCambiaPrecios() throws Exception {
        abrir("btnServicios", () -> {
            elegirImpresiones();
            responder(() -> menu.accion("btnRevisar"), p -> {
                ((CheckBox) p.lookup("#incluir-12")).fire();
                ((CheckBox) p.lookup("#incluir-27")).fire();
                assertTrue(boton(p, ButtonBar.ButtonData.OK_DONE).isDisabled());
                ((Button) p.lookup("#incluirTodos")).fire();
                assertFalse(boton(p, ButtonBar.ButtonData.OK_DONE).isDisabled());
                cancelar(p);
            });
            assertFalse(menu.buscar("btnRevisar").isDisabled());
            assertEquals(12500.0, servicio(12).precio());
            assertEquals(12500.0, servicio(27).precio());
        });
    }

    @Test void elDetalleDelLoteMuestraDosFilasYDeshacerRestauraAmbas() throws Exception {
        abrir("btnServicios", () -> {
            elegirImpresiones();
            responder(() -> menu.accion("btnRevisar"), aceptar("Revisar cambios"));
            assertEquals(13750.0, servicio(12).precio());
            assertEquals(13750.0, servicio(27).precio());
            responder(() -> menu.accion("btnHistorial"), p -> {
                var detalle = (Button) p.lookup(".ver-detalle");
                detalle.fire();
                assertEquals(List.of("#012", "#027"), p.lookupAll(".numero-precio").stream()
                        .map(n -> ((Label) n).getText()).sorted().toList());
                detalle.fire();
                assertTrue(p.lookupAll(".numero-precio").isEmpty());
                ((Button) p.lookup(".deshacer")).fire();
            }, aceptar("Deshacer cambio"));
            assertEquals(12500.0, servicio(12).precio());
            assertEquals(12500.0, servicio(27).precio());
            comprobarVentaAnterior();
        });
    }

    @Test void unSoloPrecioTieneRevisionSimpleYNoPermiteUnPorcentajeVacio() throws Exception {
        abrir("btnServicios", () -> {
            menu.accion("btnPrecios");
            menu.escribir("txtBuscar", "42");
            menu.accion("marcarTodos");
            menu.accion("tasa15");
            menu.escribir("porcentaje", "");
            assertTrue(menu.buscar("btnRevisar").isDisabled());
            menu.escribir("porcentaje", "15");
            menu.accion("reducir");
            responder(() -> menu.accion("btnRevisar"), p -> {
                assertNotNull(p.lookup("#revisionPrecios"));
                assertNull(p.lookup("#incluir-42"));
                assertNull(p.lookup("#soloVisibles"));
                aceptar("Revisar cambios").accept(p);
            });
            assertEquals(6800.0, servicio(42).precio());
        });
    }
}
