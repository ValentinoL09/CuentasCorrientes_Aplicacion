package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Conserva el orden de selección y las marcas de otras búsquedas. */
public final class SeleccionServicios {
    private final Map<Integer, FichaServicio> elegidos = new LinkedHashMap<>();

    public boolean contiene(int id) { return elegidos.containsKey(id); }
    public boolean vacia() { return elegidos.isEmpty(); }
    public void vaciar() { elegidos.clear(); }
    public int cantidad() { return elegidos.size(); }

    public int visibles(Collection<Entrada> filas) {
        return (int) filas.stream().filter(e -> contiene(e.id())).count();
    }

    public void alternar(Entrada fila) {
        if (fila.ficha().cotizar()) return;
        if (elegidos.remove(fila.id()) == null) elegidos.put(fila.id(), fila.ficha());
    }

    public void alternarVisibles(Collection<Entrada> filas) {
        var disponibles = filas.stream().filter(e -> !e.ficha().cotizar()).toList();
        boolean quitar = disponibles.stream().allMatch(e -> contiene(e.id()));
        for (var e : disponibles) {
            if (quitar) elegidos.remove(e.id());
            else elegidos.put(e.id(), e.ficha());
        }
    }

    public void sincronizar(Collection<Entrada> catalogo) {
        var disponibles = new HashMap<Integer, FichaServicio>();
        for (var e : catalogo) if (!e.ficha().cotizar()) disponibles.put(e.id(), e.ficha());
        elegidos.keySet().retainAll(disponibles.keySet());
        elegidos.replaceAll((id, anterior) -> disponibles.get(id));
    }

    public Cambio anticipar(BigDecimal porcentaje) {
        return AjustePrecios.anticipar(elegidos.values(), porcentaje);
    }

    /** Al volver solo se quitan las filas excluidas expresamente en la revisión. */
    public void actualizar(RevisionPrecios revision) {
        for (var fila : revision.propuesta().ediciones()) {
            if (!revision.incluido(fila.id())) elegidos.remove(fila.id());
        }
    }
}
