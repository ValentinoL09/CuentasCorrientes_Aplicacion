package com.alvear.multigraficaalvear.models;

import com.alvear.multigraficaalvear.utils.Importes;

/** Importes en centavos. También representa el estado transitorio de un formulario inválido. */
public record CobroVenta(long total, long recibido) {
    public enum Estado { VACIA, SIN_PAGOS, PARCIAL, SALDADA, INVALIDA }

    public static CobroVenta desdeTexto(long total, String texto) {
        String importe = texto.strip();
        if (importe.isEmpty()) return new CobroVenta(total, 0);
        try {
            return new CobroVenta(total, Importes.validar(Importes.leer(importe)));
        } catch (IllegalArgumentException e) {
            return new CobroVenta(total, -1);
        }
    }

    public boolean valido() {
        return recibido >= 0 && recibido <= total;
    }

    public void validar() {
        if (!valido()) {
            throw new IllegalArgumentException("El monto recibido debe estar entre cero y el total de la venta.");
        }
    }

    public long saldo() {
        return Math.subtractExact(total, recibido);
    }

    public Estado estado() {
        if (!valido()) return Estado.INVALIDA;
        if (total == 0) return Estado.VACIA;
        if (recibido == total) return Estado.SALDADA;
        return recibido == 0 ? Estado.SIN_PAGOS : Estado.PARCIAL;
    }
}
