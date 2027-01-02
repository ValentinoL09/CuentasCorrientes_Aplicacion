package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Una revisión solo permite quitar o reincorporar cambios de la propuesta original. */
public final class RevisionPrecios {
    private final Cambio propuesta;
    private final Set<Integer> candidatos;
    private final Set<Integer> visibles = new HashSet<>();
    private final Set<Integer> incluidos = new HashSet<>();

    public RevisionPrecios(Cambio propuesta, Collection<Entrada> filtro) {
        this.propuesta = propuesta;
        candidatos = propuesta.ids();
        filtro.forEach(e -> visibles.add(e.id()));
        incluirTodos();
    }

    public Cambio propuesta() { return propuesta; }
    public boolean multiple() { return candidatos.size() > 1; }
    public int cantidad() { return incluidos.size(); }
    public boolean incluido(int id) { return incluidos.contains(id); }
    public boolean oculto(int id) { return !visibles.contains(id); }
    public int ocultos() { return (int) incluidos.stream().filter(this::oculto).count(); }

    public void incluir(int id, boolean incluir) {
        if (!candidatos.contains(id)) throw new IllegalArgumentException("El servicio no pertenece al ajuste.");
        if (incluir) incluidos.add(id);
        else incluidos.remove(id);
    }

    public void soloVisibles() { incluidos.retainAll(visibles); }
    public void incluirTodos() { incluidos.addAll(candidatos); }

    public Cambio confirmar() {
        return new Cambio(propuesta.titulo(), propuesta.ediciones().stream().filter(e -> incluido(e.id())).toList());
    }
}
