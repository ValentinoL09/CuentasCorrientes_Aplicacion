package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Edicion;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;

import java.sql.SQLException;
import java.util.*;

/** Conserva solo los cambios confirmados de la sesión. */
public final class CatalogoServicios {
    private static final int LIMITE = 5;
    private final RepositorioServicios repositorio;
    private final List<Cambio> historial = new ArrayList<>();

    public CatalogoServicios(RepositorioServicios repositorio) {
        this.repositorio = repositorio;
    }

    public List<Entrada> listar() throws SQLException {
        return repositorio.catalogo();
    }

    public record Cambio(String titulo, List<Edicion> ediciones) {
        public Cambio {
            ediciones = List.copyOf(ediciones);
            if (ediciones.isEmpty()) throw new IllegalArgumentException("No hay cambios para guardar.");
        }

        Set<Integer> ids() {
            var ids = new HashSet<Integer>();
            for (var e : ediciones) ids.add(e.id());
            return ids;
        }
        public int primero() { return ediciones.get(0).id(); }
    }

    public Cambio editar(FichaServicio antes, FichaServicio despues) throws SQLException {
        if (Objects.equals(antes, despues)) return null;
        String titulo = antes == null ? "Alta" : despues == null ? "Eliminación" : "Edición";
        return aplicar(new Cambio(titulo, List.of(new Edicion(antes, despues))));
    }

    public Cambio aplicar(Cambio propuesta) throws SQLException {
        var cambio = new Cambio(propuesta.titulo(), repositorio.aplicar(propuesta.ediciones()));
        historial.add(0, cambio);
        if (historial.size() > LIMITE) historial.remove(LIMITE);
        return cambio;
    }

    public List<Cambio> historial() { return List.copyOf(historial); }

    public boolean reversible(Cambio cambio) {
        var ids = cambio.ids();
        for (var c : historial) {
            if (c == cambio) return true;
            if (!Collections.disjoint(c.ids(), ids)) return false;
        }
        return false;
    }

    public void deshacer(Cambio cambio) throws SQLException {
        if (!reversible(cambio)) throw new IllegalArgumentException("Deshacé primero el cambio más reciente de ese servicio.");
        repositorio.aplicar(cambio.ediciones().stream().map(Edicion::inversa).toList());
        historial.remove(cambio);
    }
}
