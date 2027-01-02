package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public interface RepositorioServicios {
    List<Entrada> catalogo() throws SQLException;

    /** Valida el estado anterior y guarda el conjunto completo en una transacción. */
    List<Edicion> aplicar(List<Edicion> cambios) throws SQLException;

    record Uso(int venta, LocalDate fecha, String cliente, long minimo, long maximo) {}
    record Entrada(FichaServicio ficha, int ventas, List<Uso> recientes) {
        public Entrada { recientes = List.copyOf(recientes); }
        public int id() { return ficha.id(); }
    }

    record Edicion(FichaServicio antes, FichaServicio despues) {
        public Edicion {
            if (antes == null && despues == null || antes != null && despues != null && antes.id() != despues.id())
                throw new IllegalArgumentException("La edición no corresponde al servicio.");
        }
        public int id() { return (antes != null ? antes : despues).id(); }
        public Edicion inversa() { return new Edicion(despues, antes); }
    }
}
