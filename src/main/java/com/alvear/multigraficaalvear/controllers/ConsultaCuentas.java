package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.utils.TextoBusqueda;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Conserva la lista completa para que el total y los borradores no dependan del filtro. */
record ConsultaCuentas(List<CuentaCliente> cuentas) {
    record Resultado(List<CuentaCliente> visibles, CuentaCliente elegida, Integer ventaId) {}

    ConsultaCuentas {
        cuentas = List.copyOf(cuentas);
    }

    long total() {
        long suma = 0;
        for (var cuenta : cuentas) suma = Math.addExact(suma, cuenta.deuda());
        return suma;
    }

    Optional<CuentaCliente> porCliente(int id) {
        return cuentas.stream().filter(c -> c.id() == id).findFirst();
    }

    Optional<CuentaCliente> porVenta(int id) {
        return cuentas.stream().filter(c -> c.ventas().stream().anyMatch(v -> v.getId() == id)).findFirst();
    }

    Resultado filtrar(String busqueda, boolean soloDeuda, CuentaCliente.Orden orden,
                      Integer clienteId, Integer ventaId, boolean buscarVenta) {
        String texto = TextoBusqueda.nombre(busqueda);
        boolean numero = texto.matches("#?\\s*\\d+");
        var visibles = cuentas.stream()
                .filter(c -> !soloDeuda || c.deuda() > 0)
                .filter(c -> c.indice().contains(texto) || (numero && c.buscarNumero(texto) != null))
                .sorted(orden.comparador()).toList();
        if (buscarVenta && numero) {
            for (var cuenta : visibles) {
                var venta = cuenta.buscarNumero(texto);
                if (venta != null) return new Resultado(visibles, cuenta, venta.getId());
            }
        }
        var elegida = visibles.stream().filter(c -> Objects.equals(c.id(), clienteId))
                .findFirst().orElse(visibles.isEmpty() ? null : visibles.get(0));
        return new Resultado(visibles, elegida, ventaId);
    }
}
