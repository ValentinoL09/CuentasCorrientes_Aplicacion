package com.alvear.multigraficaalvear.caja;

import com.alvear.multigraficaalvear.caja.Cierre.Movimiento;
import com.alvear.multigraficaalvear.caja.Cierre.Tipo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.alvear.multigraficaalvear.utils.TextoBusqueda.normal;

/** Índice de un cierre completo. Filtrar no modifica los importes del informe. */
public final class FiltroMovimientos {
    public enum Filtro {
        TODOS, VENTAS, COBROS, ANTERIORES;

        boolean acepta(Movimiento movimiento) {
            return switch (this) {
                case TODOS -> true;
                case VENTAS -> movimiento.tipo() == Tipo.VENTA;
                case COBROS -> movimiento.cobrado() > 0;
                case ANTERIORES -> movimiento.tipo() == Tipo.ANTERIOR;
            };
        }
    }

    public record Resultado(List<Movimiento> filas, long cobrado, boolean filtrado) {
        public Resultado { filas = List.copyOf(filas); }
    }

    private static final Pattern NUMERO = Pattern.compile("#?\\s*([0-9]+)");

    private record Fila(Movimiento movimiento, String numero, String cliente, String detalle) {
        Fila(Movimiento m) {
            this(m, Integer.toString(m.venta().id()), normal(m.venta().cliente()), normal(m.venta().detalle()));
        }

        boolean coincide(String texto, String numeroBuscado) {
            if (numeroBuscado != null) return numero.equals(numeroBuscado);
            return cliente.contains(texto) || detalle.contains(texto);
        }
    }

    private final List<Fila> indice;

    public FiltroMovimientos(List<Movimiento> movimientos) {
        indice = movimientos.stream().map(Fila::new).toList();
    }

    public Resultado aplicar(String busqueda, Filtro filtro) {
        String texto = normal(busqueda);
        var patron = NUMERO.matcher(texto);
        String numero = patron.matches() ? patron.group(1) : null;
        List<Movimiento> visibles = new ArrayList<>();
        long cobrado = 0;
        for (var fila : indice) {
            if (filtro.acepta(fila.movimiento()) && fila.coincide(texto, numero)) {
                visibles.add(fila.movimiento());
                cobrado = Math.addExact(cobrado, fila.movimiento().cobrado());
            }
        }
        return new Resultado(visibles, cobrado, !texto.isEmpty() || filtro != Filtro.TODOS);
    }
}
