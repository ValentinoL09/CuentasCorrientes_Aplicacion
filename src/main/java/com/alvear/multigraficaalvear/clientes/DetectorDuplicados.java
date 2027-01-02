package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.utils.TextoBusqueda;

import java.util.*;

import static com.alvear.multigraficaalvear.models.FichaCliente.digitos;
import static com.alvear.multigraficaalvear.models.FichaCliente.texto;

/** Índice local del directorio completo. No consulta SQLite mientras se escribe. */
public final class DetectorDuplicados {
    public enum Motivo { CUIT, NOMBRE, TELEFONO, CORREO }

    public record Coincidencia(FichaCliente ficha, Set<Motivo> motivos) {
        public Coincidencia { motivos = Set.copyOf(motivos); }
        public boolean bloquea() { return motivos.contains(Motivo.CUIT); }
    }

    private record Clave(Motivo motivo, String valor) {}

    private static final Comparator<Coincidencia> ORDEN = Comparator.comparing(Coincidencia::bloquea)
            .thenComparingInt(c -> c.motivos().size()).reversed().thenComparingInt(c -> c.ficha().id());
    private final Map<Clave, List<FichaCliente>> indice = new HashMap<>();

    public DetectorDuplicados(List<FichaCliente> fichas) {
        for (var ficha : fichas) {
            for (var clave : claves(ficha)) {
                indice.computeIfAbsent(clave, k -> new ArrayList<>()).add(ficha);
            }
        }
    }

    private static Set<Clave> claves(FichaCliente ficha) {
        Set<Clave> claves = new HashSet<>();
        String cuit = digitos(ficha.cuit());
        if (cuit.length() == 11) claves.add(new Clave(Motivo.CUIT, cuit));
        claves.add(new Clave(Motivo.NOMBRE, TextoBusqueda.nombre(ficha.nombre())));
        claves.add(new Clave(Motivo.TELEFONO, digitos(ficha.telefono())));
        claves.add(new Clave(Motivo.TELEFONO, digitos(ficha.alternativo())));
        claves.add(new Clave(Motivo.CORREO, texto(ficha.correo()).toLowerCase(Locale.ROOT)));
        claves.removeIf(c -> c.valor().isEmpty());
        return claves;
    }

    public List<Coincidencia> buscar(FichaCliente propuesta) {
        Map<FichaCliente, Set<Motivo>> encontrados = new HashMap<>();
        for (var clave : claves(propuesta)) {
            for (var ficha : indice.getOrDefault(clave, List.of())) {
                if (ficha.id() != propuesta.id()) {
                    encontrados.computeIfAbsent(ficha, f -> EnumSet.noneOf(Motivo.class)).add(clave.motivo());
                }
            }
        }
        return encontrados.entrySet().stream().map(e -> new Coincidencia(e.getKey(), e.getValue()))
                .sorted(ORDEN).toList();
    }
}
