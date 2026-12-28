package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;

import java.time.LocalDate;
import java.util.*;

import static com.alvear.multigraficaalvear.controllers.SelectorVenta.normal;

/** Los importes del resumen y las vistas previas se expresan siempre en centavos. */
record CuentaCliente(int id, String nombre, String indice, List<Venta> ventas, long deuda,
                     int pendientes, LocalDate masAntigua) {
    enum Orden {
        DEUDA("Mayor deuda"), NOMBRE("Nombre A a Z"), ANTIGUEDAD("Más antigua");
        private final String etiqueta;
        Orden(String etiqueta) { this.etiqueta = etiqueta; }
        @Override public String toString() { return etiqueta; }

        Comparator<CuentaCliente> comparador() {
            var porNombre = Comparator.comparing(CuentaCliente::indice).thenComparingInt(CuentaCliente::id);
            return switch (this) {
                case NOMBRE -> porNombre;
                case DEUDA -> Comparator.comparingLong(CuentaCliente::deuda).reversed().thenComparing(porNombre);
                case ANTIGUEDAD -> Comparator.comparing(CuentaCliente::masAntigua,
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(porNombre);
            };
        }
    }

    record Proyeccion(long recibido, long saldoVenta, long deudaCliente) {}

    static long pendiente(Venta v) {
        return Math.max(0, Importes.centavos(v.getMontoTotal()) - Importes.centavos(v.getMontoRecibido()));
    }

    Proyeccion proyectar(Venta v, double anterior, double nuevo) {
        if (v.getClienteId() != id) throw new IllegalArgumentException("La venta pertenece a otro cliente.");
        long cobrado = Importes.centavos(v.recibidoConCambio(anterior, nuevo));
        long saldo = Importes.centavos(v.getMontoTotal()) - cobrado;
        return new Proyeccion(cobrado, saldo, Math.addExact(deuda - pendiente(v), saldo));
    }

    String resumen() {
        if (ventas.isEmpty()) return "Sin ventas";
        if (pendientes == 0) return "Sin deuda";
        return pendientes == 1 ? "1 venta pendiente" : pendientes + " ventas pendientes";
    }

    static String detalle(Venta v) {
        return v.getDetalle() == null || v.getDetalle().isBlank()
                ? Objects.toString(v.getDescripcion(), "") : v.getDetalle();
    }

    static List<CuentaCliente> agrupar(List<Cliente> clientes, List<Venta> ventas) {
        Map<Integer, String> nombres = new HashMap<>();
        Map<Integer, List<Venta>> grupos = new HashMap<>();
        for (Cliente cliente : clientes) nombres.put(cliente.getId(), cliente.getNombreEmpresa());
        for (Venta v : ventas) {
            // Mantener ventas históricas aunque el cliente haya sido eliminado.
            nombres.putIfAbsent(v.getClienteId(), v.getNombreCliente());
            grupos.computeIfAbsent(v.getClienteId(), k -> new ArrayList<>()).add(v);
        }
        var repetidos = new HashSet<String>();
        var vistos = new HashSet<String>();
        for (String nombre : nombres.values()) {
            if (!vistos.add(normal(nombre))) repetidos.add(normal(nombre));
        }
        var cuentas = new ArrayList<CuentaCliente>();
        nombres.forEach((id, nombre) -> {
            String titulo = nombre == null || nombre.isBlank() ? "Sin nombre" : nombre.strip();
            if (repetidos.contains(normal(nombre))) titulo += " · #" + id;
            var lista = grupos.getOrDefault(id, new ArrayList<>());
            lista.sort(Comparator.comparing(Venta::getFecha).thenComparingInt(Venta::getId).reversed());
            long total = 0;
            int pendientes = 0;
            LocalDate antigua = null;
            for (Venta v : lista) {
                long debe = pendiente(v);
                if (debe == 0) continue;
                total = Math.addExact(total, debe);
                pendientes++;
                antigua = v.getFecha();
            }
            cuentas.add(new CuentaCliente(id, titulo, normal(titulo), List.copyOf(lista), total, pendientes, antigua));
        });
        return List.copyOf(cuentas);
    }

    /** Un número de venta se busca completo. Nunca asociar #1 con #10. */
    Venta buscarNumero(String busqueda) {
        String numero = busqueda.startsWith("#") ? busqueda.substring(1).strip() : busqueda;
        return ventas.stream().filter(v -> Integer.toString(v.getId()).equals(numero)).findFirst().orElse(null);
    }
}
