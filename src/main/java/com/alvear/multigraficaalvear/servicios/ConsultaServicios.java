package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static com.alvear.multigraficaalvear.utils.TextoBusqueda.normal;

public final class ConsultaServicios {
    private static final Pattern NUMERO = Pattern.compile("#?\\s*([0-9]+)");

    private ConsultaServicios() {}

    public enum Orden {
        USO("Más vendidos"), NOMBRE("Nombre de A a Z"), INVERSO("Nombre de Z a A"),
        MAYOR("Mayor precio"), MENOR("Menor precio"), ALTAS("Últimos agregados");
        final String nombre;
        Orden(String nombre) { this.nombre = nombre; }
        @Override public String toString() { return nombre; }

        Comparator<Entrada> comparador() {
            var az = Comparator.comparing((Entrada e) -> normal(e.ficha().nombre())).thenComparingInt(Entrada::id);
            return switch (this) {
                case USO -> Comparator.comparingInt(Entrada::ventas).reversed()
                        .thenComparing(e -> e.recientes().isEmpty() ? null : e.recientes().get(0).fecha(),
                                Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(az);
                case NOMBRE -> az;
                case INVERSO -> az.reversed();
                case MAYOR -> Comparator.comparingLong((Entrada e) -> e.ficha().centavos()).reversed().thenComparing(az);
                case MENOR -> Comparator.comparingLong((Entrada e) ->
                        e.ficha().cotizar() ? Long.MAX_VALUE : e.ficha().centavos()).thenComparing(az);
                case ALTAS -> Comparator.comparingInt(Entrada::id).reversed();
            };
        }
    }

    public static String clave(String s) { return normal(s).replaceAll("\\s+", " "); }

    public static List<Entrada> filtrar(List<Entrada> lista, String texto, String categoria, Orden orden) {
        String q = clave(texto);
        var numero = NUMERO.matcher(q);
        String id = numero.matches() ? numero.group(1).replaceFirst("^0+(?!$)", "") : null;
        return lista.stream()
                .filter(e -> categoria == null || clave(e.ficha().grupo()).equals(clave(categoria)))
                .filter(e -> id != null ? String.valueOf(e.id()).equals(id) :
                        clave(e.ficha().nombre() + " " + e.ficha().grupo()).contains(q))
                .sorted(orden.comparador()).toList();
    }

    public static List<String> categorias(List<Entrada> servicios) {
        Map<String,String> grupos = new TreeMap<>();
        servicios.forEach(s -> grupos.putIfAbsent(clave(s.ficha().grupo()), s.ficha().grupo()));
        return List.copyOf(grupos.values());
    }
}
