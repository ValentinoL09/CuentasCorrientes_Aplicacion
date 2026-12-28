package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.utils.Importes;

import java.util.ArrayList;
import java.util.List;

/** La tabla puede observar la misma lista sin que el carrito dependa de JavaFX. */
public final class CarritoVenta {
    private final List<DetalleVenta> filas;

    public CarritoVenta(List<DetalleVenta> filas) {
        this.filas = filas;
    }

    public long total() {
        return ReglasVenta.total(filas);
    }

    public void agregar(Servicio servicio, String unidades, String precio) {
        var nuevo = articulo(servicio.getId(), servicio.getNombre(), unidades, precio);
        var propuesta = new ArrayList<>(filas);
        propuesta.add(nuevo);
        ReglasVenta.total(propuesta);
        filas.add(nuevo);
    }

    public DetalleVenta simularEdicion(int indice, String unidades, String precio) {
        var anterior = filas.get(indice);
        var nuevo = articulo(anterior.getServicioId(), anterior.getNombreServicio(), unidades, precio);
        var propuesta = new ArrayList<>(filas);
        propuesta.set(indice, nuevo);
        ReglasVenta.total(propuesta);
        return nuevo;
    }

    public void editar(int indice, String unidades, String precio) {
        filas.set(indice, simularEdicion(indice, unidades, precio));
    }

    public void quitar(DetalleVenta fila) {
        filas.remove(fila);
    }

    public void vaciar() {
        filas.clear();
    }

    private static DetalleVenta articulo(int id, String nombre, String unidades, String unitario) {
        double precio;
        try {
            precio = Importes.leer(unitario.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Revisá el precio. Usá coma para los centavos.", e);
        }
        var item = new DetalleVenta(0, id, cantidad(unidades), precio);
        item.setNombreServicio(nombre);
        return item;
    }

    public static int cambiarCantidad(String texto, int cambio) {
        int valor = texto.isBlank() ? 0 : cantidad(texto);
        return Math.max(1, Math.addExact(valor, cambio));
    }

    private static int cantidad(String texto) {
        String valor = texto.strip();
        if (!valor.matches("[0-9]+")) throw new IllegalArgumentException("La cantidad debe ser un número entero.");
        try {
            int n = Integer.parseInt(valor);
            if (n > 0) return n;
        } catch (NumberFormatException ignored) {
            // El texto contiene sólo dígitos, pero no entra en un int.
        }
        throw new IllegalArgumentException("Ingresá una cantidad válida mayor a cero.");
    }
}
