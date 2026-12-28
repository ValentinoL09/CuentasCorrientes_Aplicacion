package com.alvear.multigraficaalvear.models;

import com.alvear.multigraficaalvear.utils.Importes;
import java.util.Objects;

/** Estado inmutable del catálogo. Se conserva también el detalle de las bases anteriores. */
public record FichaServicio(int id, String nombre, String categoria, Double precio, String detalle, String icono) {
    public FichaServicio conIcono(String manual) {
        return new FichaServicio(id, nombre, categoria, precio, detalle, manual);
    }

    public long centavos() { return precio == null ? 0 : Importes.centavos(precio); }
    public boolean cotizar() { return centavos() <= 0; }
    public String grupo() { return categoria == null || categoria.isBlank() ? "Sin categoría" : categoria.strip(); }

    public FichaServicio conId(int nuevo) {
        return new FichaServicio(nuevo, nombre, categoria, precio, detalle, icono);
    }

    public FichaServicio conPrecio(long importe) {
        double valor = importe / 100.0;
        if (Importes.validar(valor) != importe || importe <= 0)
            throw new IllegalArgumentException("Revisá el precio de " + nombre + ".");
        return new FichaServicio(id, nombre, categoria, valor, detalle, icono);
    }

    public static FichaServicio editar(FichaServicio anterior, String nombre, String categoria,
                                       boolean cotizar, String precio) {
        nombre = Objects.toString(nombre, "").strip().replaceAll("\\s+", " ");
        if (nombre.isEmpty()) throw new IllegalArgumentException("Ingresá el nombre del servicio.");
        categoria = Objects.toString(categoria, "").strip();
        if (categoria.isEmpty()) categoria = null;
        var ficha = new FichaServicio(anterior == null ? 0 : anterior.id(), nombre, categoria,
                anterior != null && anterior.cotizar() ? anterior.precio() : null,
                anterior == null ? null : anterior.detalle(), anterior == null ? null : anterior.icono());
        if (cotizar) return ficha;
        try {
            double valor = Importes.leer(Objects.toString(precio, "").strip());
            return ficha.conPrecio(Importes.validar(valor));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Ingresá un precio positivo, por ejemplo 12.500,50, o marcá «A cotizar».");
        }
    }
}
