package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;

/** Indiza cada venta una vez al abrir el historial, sin consultar la base en cada pulsación. */
record EntradaHistorial(Venta venta, String texto, Estado estado) {
    enum Estado {
        SIN_PAGOS("Sin pagos", "sin-pagos"), PARCIAL("Pago parcial", "parcial"),
        SALDADA("Saldada", "saldada"), VACIA("Sin artículos", "sin-pagos"),
        INVALIDA("Revisar monto", "invalido");

        final String etiqueta, estilo;
        Estado(String etiqueta, String estilo) {
            this.etiqueta = etiqueta;
            this.estilo = estilo;
        }
        static Estado calcular(long total, long pago) {
            if (pago < 0 || pago > total) return INVALIDA;
            if (total == 0) return VACIA;
            if (pago == total) return SALDADA;
            return pago == 0 ? SIN_PAGOS : PARCIAL;
        }
    }

    static EntradaHistorial de(Venta v) {
        String indice = "#" + v.getId() + "\n" + SelectorVenta.normal(v.getNombreCliente())
                + "\n" + SelectorVenta.normal(v.getDetalle());
        return new EntradaHistorial(v, indice,
                Estado.calcular(Importes.centavos(v.getMontoTotal()), Importes.centavos(v.getMontoRecibido())));
    }

    boolean coincide(String busquedaNormalizada, Estado filtro) {
        return (filtro == null || filtro == estado) && texto.contains(busquedaNormalizada);
    }
}
