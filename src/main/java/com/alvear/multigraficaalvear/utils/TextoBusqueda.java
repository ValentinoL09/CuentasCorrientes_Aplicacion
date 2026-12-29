package com.alvear.multigraficaalvear.utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class TextoBusqueda {
    private static final Pattern MARCAS = Pattern.compile("\\p{M}");

    private TextoBusqueda() {}

    public static String normal(String texto) {
        String descompuesto = Normalizer.normalize(texto == null ? "" : texto.strip(), Normalizer.Form.NFD);
        return MARCAS.matcher(descompuesto).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
