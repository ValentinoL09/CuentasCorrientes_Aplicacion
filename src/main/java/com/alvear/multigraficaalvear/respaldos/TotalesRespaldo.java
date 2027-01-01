package com.alvear.multigraficaalvear.respaldos;

import com.alvear.multigraficaalvear.utils.Importes;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.sql.Statement;

/** Se ejecuta después de validar cantidades, precios e importes individuales. */
final class TotalesRespaldo {
    private TotalesRespaldo() {}

    private static BigDecimal redondear(BigDecimal monto) {
        return monto.setScale(2, RoundingMode.HALF_UP);
    }

    static String validar(Statement st) throws SQLException {
        int sinDetalle = 0;
        long primera = 0;
        try (var r = st.executeQuery("""
                SELECT v.id, v.monto_total, d.venta_id, d.cantidad, d.precio_unitario
                FROM ventas v LEFT JOIN detalle_ventas d ON d.venta_id = v.id
                ORDER BY v.id, d.id
                """)) {
            boolean hay = r.next();
            while (hay) {
                long id = r.getLong("id");
                if (r.getObject("venta_id") == null) {
                    if (sinDetalle++ == 0) primera = id;
                    hay = r.next();
                    continue;
                }
                var registrado = redondear(BigDecimal.valueOf(r.getDouble("monto_total")));
                var exacto = BigDecimal.ZERO;
                var porLinea = BigDecimal.ZERO;
                var porUnidad = BigDecimal.ZERO;
                do {
                    var precio = BigDecimal.valueOf(r.getDouble("precio_unitario"));
                    var cantidad = BigDecimal.valueOf(r.getInt("cantidad"));
                    var subtotal = precio.multiply(cantidad);
                    exacto = exacto.add(subtotal);
                    porLinea = porLinea.add(redondear(subtotal));
                    porUnidad = porUnidad.add(redondear(precio).multiply(cantidad));
                    hay = r.next();
                } while (hay && r.getLong("id") == id);
                // Una misma regla para toda la venta. Sin tolerancia arbitraria en centavos.
                if (!registrado.equals(redondear(exacto)) && !registrado.equals(porLinea)
                        && !registrado.equals(porUnidad)) {
                    throw new SQLException("El total de la venta #" + id + " es $"
                            + Importes.formato(registrado.doubleValue()) + " y sus artículos suman $"
                            + Importes.formato(redondear(exacto).doubleValue()) + ".");
                }
            }
        }
        if (sinDetalle == 0) return "";
        return (sinDetalle == 1 ? "La venta #" + primera + " no tiene artículos." :
                "Hay " + sinDetalle + " ventas sin artículos, desde la #" + primera + ".")
                + " Revisá los importes con los comprobantes originales.";
    }
}
