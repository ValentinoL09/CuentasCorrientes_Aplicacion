package com.alvear.multigraficaalvear.utils;

import javafx.scene.control.TextField;

public final class FormatoUtil {
    private FormatoUtil() {}

    public static void aplicarFormatoImporte(TextField campo) {
        campo.focusedProperty().addListener((obs, anterior, enfocado) -> {
            if (campo.getText().isBlank()) return;
            try {
                String importe = Importes.formato(obtenerValor(campo));
                campo.setText(enfocado ? importe.replace(".", "") : importe);
            } catch (NumberFormatException e) {
                // Mantener el texto inválido para que el usuario lo corrija.
            }
        });
    }

    public static double obtenerValor(TextField campo) {
        return Importes.leer(campo.getText().trim());
    }
}
