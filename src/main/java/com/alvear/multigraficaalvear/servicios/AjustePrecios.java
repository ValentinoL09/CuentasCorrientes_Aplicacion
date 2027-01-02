package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Edicion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;

public final class AjustePrecios {
    private AjustePrecios() {}

    public static BigDecimal porcentaje(String texto, boolean reducir) {
        String p = texto.strip();
        if (!p.matches("[0-9]{1,3}(,[0-9]{1,2})?"))
            throw new IllegalArgumentException("Usá hasta tres enteros y dos decimales, por ejemplo 12,5.");
        var valor = new BigDecimal(p.replace(',', '.'));
        if (valor.signum() <= 0 || reducir && valor.compareTo(BigDecimal.valueOf(100)) >= 0)
            throw new IllegalArgumentException(reducir ? "La reducción debe ser mayor a 0 y menor a 100 %." :
                    "Ingresá un porcentaje mayor a cero.");
        return reducir ? valor.negate() : valor;
    }

    /** Redondear una sola vez por servicio, al centavo más cercano. */
    static Cambio anticipar(Collection<FichaServicio> seleccion, BigDecimal porcentaje) {
        var cambios = new ArrayList<Edicion>();
        var factor = BigDecimal.ONE.add(porcentaje.movePointLeft(2));
        for (var f : seleccion) {
            if (f.cotizar()) throw new IllegalArgumentException("Los servicios a cotizar no se pueden ajustar.");
            long nuevo = BigDecimal.valueOf(f.centavos()).multiply(factor)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (nuevo == f.centavos()) continue;
            if (nuevo <= 0 || nuevo >= 1_000_000_000_000_000L)
                throw new IllegalArgumentException("El precio de «" + f.nombre() + "» quedaría fuera de rango.");
            cambios.add(new Edicion(f, f.conPrecio(nuevo)));
        }
        if (cambios.isEmpty()) throw new IllegalArgumentException("Este porcentaje no modifica los precios seleccionados.");
        String titulo = (porcentaje.signum() < 0 ? "Reducción" : "Aumento") + " del " +
                porcentaje.abs().stripTrailingZeros().toPlainString().replace('.', ',') + " %";
        return new Cambio(titulo, cambios);
    }
}
