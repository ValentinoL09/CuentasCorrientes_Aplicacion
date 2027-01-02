package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import java.util.OptionalLong;

/** La cantidad pertenece a la ficha mostrada, independientemente del filtro del lote. */
public final class CalculadoraServicio {
    private FichaServicio ficha;

    /** Indica si hay que volver a una unidad. */
    public boolean mostrar(FichaServicio nueva) {
        boolean cambio = ficha == null || ficha.id() != nueva.id();
        ficha = nueva;
        return cambio;
    }

    public OptionalLong estimar(int unidades) {
        if (ficha == null || ficha.cotizar() || unidades <= 0) return OptionalLong.empty();
        long precio = ficha.centavos();
        if (precio > 999_999_999_999_999L / unidades) return OptionalLong.empty();
        return OptionalLong.of(precio * unidades);
    }
}
