package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.*;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ServicioClientesTest {
    private final FichaCliente ana = new FichaCliente(0, "Ana", "", "", "", "", "ana@sur.example");

    @Test void unAltaNoPuedeImponerIdNiUnaEdicionCambiarDeCliente() {
        var servicio = new ServicioClientes(new Memoria());
        assertThrows(IllegalArgumentException.class, () -> servicio.guardar(null, ana.conId(3)));
        assertThrows(IllegalArgumentException.class, () -> servicio.guardar(ana.conId(1), ana.conId(2)));
        assertTrue(servicio.cambios().isEmpty());
    }

    @Test void consultaDeNuevoElSaldoAlVolverDeLaCuenta() throws SQLException {
        var repositorio = new Memoria();
        var servicio = new ServicioClientes(repositorio);
        var antes = servicio.consultar().get(0);
        assertEquals(4000000, antes.cuenta().deuda());
        repositorio.recibido = 100000;
        var despues = servicio.consultar().get(0);
        assertEquals(0, despues.cuenta().deuda());
        assertEquals(ConsultaClientes.Estado.AL_DIA, despues.estado());
        assertEquals(4000000, antes.cuenta().deuda());
    }

    @Test void repetirUnDeshacerNoRepiteLaEscritura() throws SQLException {
        var repo = new Memoria();
        var servicio = new ServicioClientes(repo);
        var cambio = servicio.guardar(null, ana);
        servicio.deshacer(cambio);
        assertThrows(IllegalArgumentException.class, () -> servicio.deshacer(cambio));
        assertEquals(2, repo.escrituras);
        assertTrue(servicio.cambios().isEmpty());
    }

    @Test void dosEdicionesIdenticasSeDeshacenEnOrdenSinConfundirInstancias() throws SQLException {
        var servicio = new ServicioClientes(new Memoria());
        var a = servicio.guardar(null, ana).despues();
        var b = new FichaCliente(2, "Nueva", null, null, null, null, null);
        var primero = servicio.guardar(a, b);
        servicio.guardar(primero.despues(), a);
        var ultimo = servicio.guardar(a, b);
        assertEquals(primero, ultimo);
        assertFalse(servicio.esUltimo(primero));
        assertTrue(servicio.esUltimo(ultimo));
        assertThrows(IllegalArgumentException.class, () -> servicio.deshacer(primero));
        servicio.deshacer(ultimo);
        assertFalse(servicio.esUltimo(primero));
        servicio.deshacer(servicio.cambios().get(0));
        assertTrue(servicio.esUltimo(primero));
    }

    @Test void formatoDeCamposYDatosAntiguos() {
        var f = new FichaCliente(0," Ana "," Encargada "," 123 "," 456 ","30.71550001.3"," ana@sur.example ");
        var nueva = ReglasCliente.validar(f, null);
        assertEquals(new FichaCliente(0,"Ana","Encargada","123","456","30-71550001-3","ana@sur.example"),nueva);
        assertThrows(IllegalArgumentException.class, () -> ReglasCliente.validar(
                new FichaCliente(0,"Ana",null,null,null,"30-1",null),null));
        assertThrows(IllegalArgumentException.class, () -> ReglasCliente.validar(
                new FichaCliente(0,"Ana",null,null,null,"30X715500013",null),null));
        assertThrows(IllegalArgumentException.class, () -> ReglasCliente.validar(
                new FichaCliente(0,"\u00a0",null,null,null,null,null),null));
    }

    private static class Memoria implements RepositorioClientes {
        int escrituras;
        double recibido = 60000;
        public List<Cliente> listar() {
            return List.of(new Cliente(1, "Taller Sur", null, null, null, null, null));
        }
        public List<Venta> ventas() {
            return List.of(new Venta(1, 1, "", 100000, recibido, LocalDate.of(2026,12,28), ""));
        }
        public FichaCliente aplicar(FichaCliente antes, FichaCliente nueva) {
            escrituras++;
            return nueva == null ? null : nueva.conId(2);
        }
    }
}
