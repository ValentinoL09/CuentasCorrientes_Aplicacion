package com.alvear.multigraficaalvear.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Importes {
    private Importes() {}

    // SQLite conserva las columnas REAL de las instalaciones anteriores.
    // Operamos en centavos y convertimos solo en los límites con los modelos existentes.
    public static long centavos(double valor) {
        if (!Double.isFinite(valor) || Math.abs(valor) >= 10_000_000_000_000L) {
            throw new IllegalArgumentException("El importe está fuera de rango.");
        }
        return BigDecimal.valueOf(valor).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public static long validar(double valor) {
        long centavos = centavos(valor);
        if (centavos / 100.0 != valor) {
            throw new IllegalArgumentException("El importe admite hasta dos decimales.");
        }
        return centavos;
    }

    public static double leer(String texto) {
        if (texto == null || !texto.matches("(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{1,2})?")) {
            throw new NumberFormatException("Ingrese el importe con coma decimal, por ejemplo 1.250,50.");
        }
        BigDecimal valor = new BigDecimal(texto.replace(".", "").replace(',', '.'));
        if (valor.precision() - valor.scale() > 13) throw new NumberFormatException("Importe demasiado grande.");
        return valor.doubleValue();
    }

    public static String formato(double valor) {
        DecimalFormatSymbols simbolos = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-AR"));
        simbolos.setDecimalSeparator(',');
        simbolos.setGroupingSeparator('.');
        return new DecimalFormat("#,##0.##", simbolos).format(valor);
    }
}
