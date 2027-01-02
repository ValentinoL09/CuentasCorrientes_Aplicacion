package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.FichaCliente;

import java.util.ArrayList;
import java.util.List;

/** Últimos cinco cambios confirmados de la sesión, con deshacer por cliente. */
public final class HistorialClientes {
    private static final int LIMITE = 5;
    private final List<Cambio> historial = new ArrayList<>();

    public record Cambio(FichaCliente antes, FichaCliente despues) {
        public FichaCliente cliente() { return antes == null ? despues : antes; }
        public int id() { return cliente().id(); }
    }

    List<Cambio> cambios() { return List.copyOf(historial); }

    void registrar(Cambio cambio) {
        historial.add(0, cambio);
        if (historial.size() > LIMITE) historial.remove(LIMITE);
    }

    boolean esUltimo(Cambio cambio) {
        // Si se repite la misma edición, solo sirve la instancia más reciente.
        return historial.stream().filter(c -> c.id() == cambio.id()).findFirst().orElse(null) == cambio;
    }

    void quitar(Cambio cambio) {
        historial.remove(cambio);
    }
}
