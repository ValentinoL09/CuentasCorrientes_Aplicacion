package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Venta;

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
            return de(new CobroVenta(total, pago));
        }

        static Estado de(CobroVenta cobro) {
            return switch (cobro.estado()) {
                case VACIA -> VACIA;
                case SIN_PAGOS -> SIN_PAGOS;
                case PARCIAL -> PARCIAL;
                case SALDADA -> SALDADA;
                case INVALIDA -> INVALIDA;
            };
        }
    }

    static EntradaHistorial de(Venta v) {
        String indice = "#" + v.getId() + "\n" + SelectorVenta.normal(v.getNombreCliente())
                + "\n" + SelectorVenta.normal(v.getDetalle());
        return new EntradaHistorial(v, indice, Estado.de(v.cobro()));
    }

    boolean coincide(String busquedaNormalizada, Estado filtro) {
        return (filtro == null || filtro == estado) && texto.contains(busquedaNormalizada);
    }
}
