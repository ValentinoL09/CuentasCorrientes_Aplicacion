package com.alvear.multigraficaalvear.models;

import com.alvear.multigraficaalvear.utils.Importes;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

public record ResumenInicio(long pendiente, int cantidadClientes, int cantidadVentas,
                            List<Deuda> deudas, List<Reciente> ultimas) {
    public record Deuda(int clienteId, String nombre, int ventas, long saldo) {}
    public record Reciente(int id, LocalDate fecha, String cliente, long total, long recibido) {
        public String estado() {
            if (recibido >= total) return "Saldada";
            return recibido > 0 ? "Pago parcial" : "Sin pagos";
        }
    }

    // Se recorre una única consulta, sin conservar en memoria todo el historial.
    public static final class Acumulador {
        private final HashMap<Integer, Deuda> porCliente = new HashMap<>();
        private final List<Reciente> recientes = new ArrayList<>();
        private long pendiente;
        private int ventas;

        public void agregar(int id, int clienteId, String nombre, String fecha, double total, double recibido) {
            long importe = Importes.centavos(total);
            long pago = Importes.centavos(recibido);
            if (recientes.size() < 5) {
                recientes.add(new Reciente(id, LocalDate.parse(fecha), nombre, importe, pago));
            }
            long saldo = importe - pago;
            if (saldo <= 0) return;
            pendiente = Math.addExact(pendiente, saldo);
            ventas++;
            porCliente.compute(clienteId, (clave, previo) -> previo == null
                    ? new Deuda(clienteId, nombre, 1, saldo)
                    : new Deuda(clienteId, nombre, previo.ventas() + 1, Math.addExact(previo.saldo(), saldo)));
        }

        public ResumenInicio resultado() {
            var mayores = porCliente.values().stream()
                    .sorted(Comparator.comparingLong(Deuda::saldo).reversed()
                            .thenComparing(Deuda::nombre, String.CASE_INSENSITIVE_ORDER)
                            .thenComparingInt(Deuda::clienteId))
                    .limit(4).toList();
            return new ResumenInicio(pendiente, porCliente.size(), ventas, mayores, List.copyOf(recientes));
        }
    }
}
