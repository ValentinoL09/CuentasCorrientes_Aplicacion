package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.models.Venta;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ServicioVentas {
    @FunctionalInterface
    public interface Registro {
        void guardar(Venta venta, List<DetalleVenta> articulos) throws SQLException;
    }

    private final Registro registro;

    public ServicioVentas(Registro registro) {
        this.registro = registro;
    }

    /** El formulario necesita mostrar el cobro antes de autorizar la escritura. */
    public static final class Preparada {
        private final Venta venta;
        private final List<DetalleVenta> articulos;

        private Preparada(Venta venta, List<DetalleVenta> articulos) {
            this.venta = venta;
            this.articulos = articulos;
        }

        public CobroVenta cobro() {
            return venta.cobro();
        }
    }

    public static void validarCabecera(List<DetalleVenta> filas, LocalDate fecha) {
        if (filas.isEmpty()) throw new IllegalArgumentException("Agregá un servicio antes de finalizar.");
        if (!ReglasVenta.fechaValida(fecha, LocalDate.now())) {
            throw new IllegalArgumentException("Revisá la fecha de venta.");
        }
    }

    public Preparada preparar(int clienteId, LocalDate fecha, String nota, String recibido,
                              List<DetalleVenta> filas, Map<Integer, Servicio> catalogo) {
        validarCabecera(filas, fecha);
        var articulos = filas.stream().map(ServicioVentas::copiarArticulo).toList();
        for (var fila : articulos) {
            Servicio servicio = catalogo.get(fila.getServicioId());
            if (servicio == null || !Objects.equals(servicio.getNombre(), fila.getNombreServicio())) {
                throw new IllegalArgumentException("El servicio «" + fila.getNombreServicio()
                        + "» cambió o ya no está disponible. Quitalo y volvé a elegirlo.");
            }
        }
        var cobro = CobroVenta.desdeTexto(ReglasVenta.total(articulos), recibido);
        cobro.validar();
        var venta = new Venta(clienteId, "Venta de " + articulos.size() + " items",
                cobro.total() / 100.0, cobro.recibido() / 100.0, fecha, nota);
        return new Preparada(venta, articulos);
    }

    private static DetalleVenta copiarArticulo(DetalleVenta fila) {
        var copia = new DetalleVenta(0, fila.getServicioId(), fila.getCantidad(), fila.getPrecioUnitario());
        copia.setNombreServicio(fila.getNombreServicio());
        return copia;
    }

    public void registrar(Preparada preparada) throws SQLException {
        registro.guardar(preparada.venta, preparada.articulos);
    }
}
