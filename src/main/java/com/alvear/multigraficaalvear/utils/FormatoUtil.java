package com.alvear.multigraficaalvear.utils;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;

public class FormatoUtil {

    // Método estático para que cualquier pantalla le ponga los puntos al TextField
    public static void aplicarFormatoNumerico(TextField textField) {
        textField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue.isEmpty()) return;
            String numeroPuro = newValue.replace(".", "");

            if (!numeroPuro.matches("\\d*")) {
                textField.setText(oldValue);
                return;
            }

            try {
                long numero = Long.parseLong(numeroPuro);
                DecimalFormatSymbols simbolos = new DecimalFormatSymbols();
                simbolos.setGroupingSeparator('.');
                DecimalFormat formato = new DecimalFormat("#,###", simbolos);

                String textoFormateado = formato.format(numero);

                if (!newValue.equals(textoFormateado)) {
                    textField.setText(textoFormateado);
                    textField.positionCaret(textoFormateado.length());
                }
            } catch (NumberFormatException e) {
                textField.setText(oldValue);
            }
        });
    }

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

    public static <T> void configurarColumnaDinero(TableColumn<T, Double> columna) {
        columna.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double valor, boolean vacia) {
                super.updateItem(valor, vacia);
                setText(vacia || valor == null ? null : "$ " + Importes.formato(valor));
            }
        });
    }

    // Método estático para aplicar formato de mayúscula en la primera letra de cada palabra
    public static void aplicarFormatoMayusculas(TextField textField) {
        textField.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal) { // Cuando pierde el foco
                String texto = textField.getText();
                if (texto != null && !texto.isEmpty()) {
                    String[] palabras = texto.split(" ");
                    StringBuilder textoFormateado = new StringBuilder();
                    
                    for (String palabra : palabras) {
                        if (!palabra.isEmpty()) {
                            textoFormateado.append(Character.toUpperCase(palabra.charAt(0)))
                                           .append(palabra.substring(1).toLowerCase())
                                           .append(" ");
                        }
                    }
                    textField.setText(textoFormateado.toString().trim());
                }
            }
        });
    }
}