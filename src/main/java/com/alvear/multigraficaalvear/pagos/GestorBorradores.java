package com.alvear.multigraficaalvear.pagos;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

/** Ediciones temporales de una pantalla, en el orden en que se iniciaron. */
public final class GestorBorradores {
    public record Borrador(String texto, LocalDate fecha) {}

    private final Map<Integer, Borrador> porVenta = new LinkedHashMap<>();

    public void guardar(int ventaId, String texto, LocalDate fecha) {
        if (texto.isBlank()) limpiar(ventaId);
        else porVenta.put(ventaId, new Borrador(texto, fecha));
    }

    public void limpiar(int ventaId) {
        porVenta.remove(ventaId);
    }

    public Borrador obtener(int ventaId) {
        return porVenta.get(ventaId);
    }

    public int cantidad() {
        return porVenta.size();
    }

    public OptionalInt siguiente(Integer actual) {
        if (porVenta.isEmpty()) return OptionalInt.empty();
        boolean encontrado = false;
        for (Integer id : porVenta.keySet()) {
            if (encontrado) return OptionalInt.of(id);
            encontrado = id.equals(actual);
        }
        return OptionalInt.of(porVenta.keySet().iterator().next());
    }
}
