package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.daos.ClienteDAO;
import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.models.Venta;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;

import static com.alvear.multigraficaalvear.controllers.SelectorVenta.normal;
import static com.alvear.multigraficaalvear.models.FichaCliente.digitos;

final class DirectorioClientes {
    enum Estado {
        TODOS("Todos"), DEUDA("Con deuda"), AL_DIA("Al día"), SIN_VENTAS("Sin ventas");
        final String titulo;
        Estado(String titulo) { this.titulo = titulo; }
    }

    enum Orden {
        ACTIVIDAD("Actividad reciente"), NOMBRE("Nombre de A a Z"), INVERSO("Nombre de Z a A"),
        DEUDA("Mayor deuda"), ALTAS("Últimos agregados");
        final String titulo;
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

    record Entrada(FichaCliente ficha, CuentaCliente cuenta, String indice, List<String> numeros) {
        Entrada(FichaCliente f, CuentaCliente cuenta) {
            this(f, cuenta, String.join("\n", cuenta.indice(), normal(f.encargado()), normal(f.correo())),
                    List.of(digitos(f.telefono()), digitos(f.alternativo()), digitos(f.cuit())));
        }
        int id() { return ficha.id(); }
        Venta ultima() { return cuenta.ventas().isEmpty() ? null : cuenta.ventas().get(0); }
        LocalDate fecha() { return ultima() == null ? LocalDate.MIN : ultima().getFecha(); }
        Estado estado() {
            return ultima() == null ? Estado.SIN_VENTAS : cuenta.deuda() > 0 ? Estado.DEUDA : Estado.AL_DIA;
        }
    }

    record Cambio(FichaCliente antes, FichaCliente despues) {
        FichaCliente cliente() { return antes == null ? despues : antes; }
        int id() { return cliente().id(); }
        String accion() { return antes == null ? "Alta" : despues == null ? "Eliminación" : "Edición"; }
        String descripcion() {
            if (antes == null) return "Se quitará el cliente que agregaste.";
            if (despues == null) return "Se recuperará la ficha eliminada con su número original.";
            return "Se recuperarán los datos anteriores de la ficha.";
        }
    }

    private final ClienteDAO dao;
    private final List<Cambio> historial = new ArrayList<>();
    DirectorioClientes(ClienteDAO dao) { this.dao = dao; }

    static List<Entrada> agrupar(List<Cliente> clientes, List<Venta> ventas) {
        var cuentas = new HashMap<Integer, CuentaCliente>();
        for (var cuenta : CuentaCliente.agrupar(clientes, ventas)) cuentas.put(cuenta.id(), cuenta);
        return clientes.stream().map(c -> new Entrada(FichaCliente.de(c), cuentas.get(c.getId()))).toList();
    }

    static List<Entrada> filtrar(List<Entrada> lista, String consulta, Estado estado, Orden orden) {
        String texto = normal(consulta);
        boolean porId = texto.matches("#\\s*\\d+");
        String id = porId ? digitos(texto).replaceFirst("^0+(?!$)", "") : "";
        String numero = texto.matches("[0-9()+. -]+") ? digitos(texto) : "";
        return lista.stream()
                .filter(e -> estado == Estado.TODOS || e.estado() == estado)
                .filter(e -> porId ? Integer.toString(e.id()).equals(id)
                        : e.indice.contains(texto) || !numero.isEmpty() && e.numeros.stream().anyMatch(n -> n.contains(numero)))
                .sorted(orden.comparador()).toList();
    }

    List<Cambio> cambios() { return List.copyOf(historial); }

    Cambio guardar(FichaCliente anterior, FichaCliente propuesta) throws SQLException {
        FichaCliente nueva = propuesta == null ? null : propuesta.validar(anterior);
        if (Objects.equals(anterior, nueva)) return null;
        var cambio = new Cambio(anterior, dao.aplicar(anterior, nueva));
        historial.add(0, cambio);
        if (historial.size() > 5) historial.remove(5);
        return cambio;
    }

    boolean esUltimo(Cambio cambio) {
        return historial.stream().filter(c -> c.id() == cambio.id()).findFirst().orElse(null) == cambio;
    }

    void deshacer(Cambio cambio) throws SQLException {
        if (!esUltimo(cambio)) throw new IllegalArgumentException("Deshacé primero el último cambio de este cliente.");
        dao.aplicar(cambio.despues, cambio.antes);
        historial.remove(cambio);
    }
}
