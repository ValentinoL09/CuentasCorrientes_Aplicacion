package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.models.Venta;

import java.time.LocalDate;
import java.util.*;

import static com.alvear.multigraficaalvear.models.FichaCliente.digitos;
import static com.alvear.multigraficaalvear.utils.TextoBusqueda.nombre;

public final class ConsultaClientes {
    private ConsultaClientes() {}

    public enum Estado {
        TODOS("Todos"), DEUDA("Con deuda"), AL_DIA("Al día"), SIN_VENTAS("Sin ventas");
        public final String titulo;
        Estado(String titulo) { this.titulo = titulo; }
    }

    public enum Orden {
        ACTIVIDAD("Actividad reciente"), NOMBRE("Nombre de A a Z"), INVERSO("Nombre de Z a A"),
        DEUDA("Mayor deuda"), ALTAS("Últimos agregados");
        public final String titulo;
        Orden(String titulo) { this.titulo = titulo; }

        Comparator<Entrada> comparador() {
            var nombres = Comparator.comparing((Entrada e) -> e.cuenta.indice()).thenComparingInt(Entrada::id);
            return switch (this) {
                case NOMBRE -> nombres;
                case INVERSO -> nombres.reversed();
                case DEUDA -> Comparator.comparingLong((Entrada e) -> e.cuenta.deuda()).reversed().thenComparing(nombres);
                case ALTAS -> Comparator.comparingInt(Entrada::id).reversed();
                case ACTIVIDAD -> Comparator.comparing(Entrada::fecha)
                        .thenComparingInt(e -> e.ultima() == null ? 0 : e.ultima().getId())
                        .thenComparingInt(Entrada::id).reversed();
            };
        }
    }

    public record Entrada(FichaCliente ficha, CuentaCliente cuenta, String indice, List<String> numeros) {
        Entrada(FichaCliente f, CuentaCliente cuenta) {
            this(f, cuenta, String.join("\n", cuenta.indice(), nombre(f.encargado()), nombre(f.correo())),
                    List.of(digitos(f.telefono()), digitos(f.alternativo()), digitos(f.cuit())));
        }
        public int id() { return ficha.id(); }
        public Venta ultima() { return cuenta.ventas().isEmpty() ? null : cuenta.ventas().get(0); }
        public LocalDate fecha() { return ultima() == null ? LocalDate.MIN : ultima().getFecha(); }
        public Estado estado() {
            return ultima() == null ? Estado.SIN_VENTAS : cuenta.deuda() > 0 ? Estado.DEUDA : Estado.AL_DIA;
        }
    }

    public static List<Entrada> agrupar(List<Cliente> clientes, List<Venta> ventas) {
        var cuentas = new HashMap<Integer, CuentaCliente>();
        for (var cuenta : CuentaCliente.agrupar(clientes, ventas)) cuentas.put(cuenta.id(), cuenta);
        return clientes.stream().map(c -> new Entrada(FichaCliente.de(c), cuentas.get(c.getId()))).toList();
    }

    public static List<Entrada> filtrar(List<Entrada> lista, String consulta, Estado estado, Orden orden) {
        String texto = nombre(consulta);
        boolean porId = texto.matches("#\\s*\\d+");
        String id = porId ? digitos(texto).replaceFirst("^0+(?!$)", "") : "";
        String numero = texto.matches("[0-9()+. -]+") ? digitos(texto) : "";
        return lista.stream()
                .filter(e -> estado == Estado.TODOS || e.estado() == estado)
                .filter(e -> porId ? Integer.toString(e.id()).equals(id)
                        : e.indice.contains(texto) || !numero.isEmpty() && e.numeros.stream().anyMatch(n -> n.contains(numero)))
                .sorted(orden.comparador()).toList();
    }

    public record Resultado(List<Entrada> visibles, Entrada elegida, Estado estado, String busqueda) {
        public long conDeuda() { return visibles.stream().filter(e -> e.estado() == Estado.DEUDA).count(); }
    }

    /** Al volver de una cuenta, quitar solo los filtros que ocultan la ficha actualizada. */
    public static Resultado seleccionar(List<Entrada> lista, String busqueda, Estado estado, Orden orden,
                                        Integer preferido, boolean revelar) {
        if (revelar && preferido != null) {
            var cliente = lista.stream().filter(e -> e.id() == preferido).findFirst();
            if (cliente.isPresent()) {
                if (estado != cliente.get().estado()) estado = Estado.TODOS;
                if (filtrar(List.of(cliente.get()), busqueda, estado, orden).isEmpty()) busqueda = "";
            }
        }
        var visibles = filtrar(lista, busqueda, estado, orden);
        var elegida = visibles.stream().filter(e -> Objects.equals(e.id(), preferido)).findFirst()
                .orElse(visibles.isEmpty() ? null : visibles.get(0));
        return new Resultado(visibles, elegida, estado, busqueda);
    }
}
