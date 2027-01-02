package com.alvear.multigraficaalvear.utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class TextoBusqueda {
    private static final Pattern MARCAS = Pattern.compile("\\p{M}");

    private static final Pattern ESPACIOS = Pattern.compile("[\\p{Z}\\s]+");

    private TextoBusqueda() {}

    /** Solo para comparar nombres. El texto de la ficha se conserva. */
    public static String nombre(String texto) {
        return ESPACIOS.matcher(normal(texto)).replaceAll(" ").strip();
    }

    public static String normal(String texto) {
        String descompuesto = Normalizer.normalize(texto == null ? "" : texto.strip(), Normalizer.Form.NFD);
        return MARCAS.matcher(descompuesto).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
