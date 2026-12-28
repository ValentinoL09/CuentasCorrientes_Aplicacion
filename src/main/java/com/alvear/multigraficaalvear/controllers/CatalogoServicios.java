package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ServicioDAO;
import com.alvear.multigraficaalvear.daos.ServicioDAO.Edicion;
import com.alvear.multigraficaalvear.daos.ServicioDAO.Entrada;
import com.alvear.multigraficaalvear.models.FichaServicio;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.*;

import static com.alvear.multigraficaalvear.controllers.SelectorVenta.normal;

final class CatalogoServicios {
    private final ServicioDAO dao;
    private final List<Cambio> historial = new ArrayList<>();
    CatalogoServicios(ServicioDAO dao) { this.dao = dao; }

    enum Orden {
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

    record Cambio(String titulo, List<Edicion> ediciones) {
        Set<Integer> ids() {
            var ids = new HashSet<Integer>();
            for (var e : ediciones) ids.add(e.id());
            return ids;
        }
        int primero() { return ediciones.get(0).id(); }
    }

    static String clave(String s) { return normal(s).replaceAll("\\s+", " "); }

    static List<Entrada> filtrar(List<Entrada> lista, String texto, String categoria, Orden orden) {
        String q = clave(texto);
        boolean numero = q.matches("#\\s*\\d+");
        String id = numero ? q.substring(1).strip().replaceFirst("^0+(?!$)", "") : "";
        return lista.stream()
                .filter(e -> categoria == null || clave(e.ficha().grupo()).equals(clave(categoria)))
                .filter(e -> numero ? String.valueOf(e.id()).equals(id) :
                        clave(e.ficha().nombre() + " " + e.ficha().grupo()).contains(q))
                .sorted(orden.comparador()).toList();
    }

    static List<String> categorias(List<Entrada> servicios) {
        Map<String,String> grupos = new TreeMap<>();
        servicios.forEach(s -> grupos.putIfAbsent(clave(s.ficha().grupo()), s.ficha().grupo()));
        return List.copyOf(grupos.values());
    }

    static BigDecimal porcentaje(String texto, boolean reducir) {
        String p = texto.strip();
        if (!p.matches("[0-9]{1,3}(,[0-9]{1,2})?"))
            throw new IllegalArgumentException("Usá hasta tres enteros y dos decimales, por ejemplo 12,5.");
        var valor = new BigDecimal(p.replace(',', '.'));
        if (valor.signum() <= 0 || reducir && valor.compareTo(BigDecimal.valueOf(100)) >= 0)
            throw new IllegalArgumentException(reducir ? "La reducción debe ser mayor a 0 y menor a 100 %." :
                    "Ingresá un porcentaje mayor a cero.");
        return reducir ? valor.negate() : valor;
    }

    /** Redondear una sola vez por servicio, al centavo más cercano. */
    static Cambio anticipar(Collection<FichaServicio> seleccion, BigDecimal porcentaje) {
        var cambios = new ArrayList<Edicion>();
        var factor = BigDecimal.ONE.add(porcentaje.movePointLeft(2));
        for (var f : seleccion) {
            if (f.cotizar()) throw new IllegalArgumentException("Los servicios a cotizar no se pueden ajustar.");
            long nuevo = BigDecimal.valueOf(f.centavos()).multiply(factor)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (nuevo == f.centavos()) continue;
            if (nuevo <= 0 || nuevo >= 1_000_000_000_000_000L)
                throw new IllegalArgumentException("El precio de «" + f.nombre() + "» quedaría fuera de rango.");
            cambios.add(new Edicion(f, f.conPrecio(nuevo)));
        }
        if (cambios.isEmpty()) throw new IllegalArgumentException("Este porcentaje no modifica los precios seleccionados.");
        String titulo = (porcentaje.signum() < 0 ? "Reducción" : "Aumento") + " del " +
                porcentaje.abs().stripTrailingZeros().toPlainString().replace('.', ',') + " %";
        return new Cambio(titulo, List.copyOf(cambios));
    }

    Cambio editar(FichaServicio antes, FichaServicio despues) throws SQLException {
        if (Objects.equals(antes, despues)) return null;
        String titulo = antes == null ? "Alta" : despues == null ? "Eliminación" : "Edición";
        return aplicar(new Cambio(titulo, List.of(new Edicion(antes, despues))));
    }

    Cambio aplicar(Cambio propuesta) throws SQLException {
        var cambio = new Cambio(propuesta.titulo(), dao.aplicar(propuesta.ediciones()));
        historial.add(0, cambio);
        if (historial.size() > 5) historial.remove(5);
        return cambio;
    }

    List<Cambio> historial() { return List.copyOf(historial); }

    boolean reversible(Cambio cambio) {
        var ids = cambio.ids();
        for (var c : historial) {
            if (c == cambio) return true;
            if (!Collections.disjoint(c.ids(), ids)) return false;
        }
        return false;
    }

    void deshacer(Cambio cambio) throws SQLException {
        if (!reversible(cambio)) throw new IllegalArgumentException("Deshacé primero el cambio más reciente de ese servicio.");
        dao.aplicar(cambio.ediciones().stream().map(Edicion::inversa).toList());
        historial.remove(cambio);
    }
}
