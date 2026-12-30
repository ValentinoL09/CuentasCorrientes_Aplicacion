package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.caja.Cierre;
import com.alvear.multigraficaalvear.caja.Cierre.Abono;
import com.alvear.multigraficaalvear.caja.Cierre.Resumen;
import com.alvear.multigraficaalvear.caja.PeriodoCaja;
import com.alvear.multigraficaalvear.caja.RepositorioCaja;
import com.alvear.multigraficaalvear.caja.ServicioCaja;
import com.alvear.multigraficaalvear.caja.VentaConPagos;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.function.Consumer;

public class CajaDAO implements RepositorioCaja {
    private final FuenteConexion fuente;

    public CajaDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    CajaDAO(Connection connection) {
        this(() -> connection);
    }

    // Los accesos por fechas conservan el cálculo único que usa la pantalla.
    public Resumen calcular(LocalDate inicio, LocalDate fin) throws SQLException {
        return consultar(inicio, fin).resumen();
    }

    public Cierre consultar(LocalDate inicio, LocalDate fin) throws SQLException {
        return new ServicioCaja(this).consultar(new PeriodoCaja(inicio, fin));
    }

    // Una lectura para la tabla, las tarjetas y el detalle. También necesitamos los abonos
    // posteriores al cierre para identificar anticipos históricos sin duplicar importes.
    private static final String CONSULTA = """
            WITH relevantes AS (
                SELECT id FROM ventas WHERE fecha BETWEEN ? AND ?
                UNION
                SELECT venta_id FROM pagos_cuenta_corriente WHERE fecha BETWEEN ? AND ?
            )
            SELECT r.id, v.cliente_id, v.fecha, v.monto_total, v.monto_recibido,
                   COALESCE(NULLIF(TRIM(c.nombre_empresa), ''), 'Cliente #' || v.cliente_id, 'Sin cliente') AS cliente,
                   COALESCE(NULLIF(TRIM(v.detalle), ''), v.descripcion, '') AS detalle,
                   p.id AS pago, p.fecha AS fecha_pago, p.monto_pagado
            FROM relevantes r
            LEFT JOIN ventas v ON v.id = r.id
            LEFT JOIN clientes c ON c.id = v.cliente_id
            LEFT JOIN pagos_cuenta_corriente p ON p.venta_id = r.id
            ORDER BY r.id DESC, p.fecha, p.id
            """;

    @Override
    public void leer(PeriodoCaja periodo, Consumer<VentaConPagos> destino) throws SQLException {
        var connection = fuente.obtener();
        try (var stmt = connection.prepareStatement(CONSULTA)) {
            stmt.setString(1, periodo.inicio().toString());
            stmt.setString(2, periodo.fin().toString());
            stmt.setString(3, periodo.inicio().toString());
            stmt.setString(4, periodo.fin().toString());
            try (var rs = stmt.executeQuery()) {
                boolean hayFila = rs.next();
                while (hayFila) {
                    int id = rs.getInt("id");
                    int clienteId = rs.getInt("cliente_id");
                    String nombre = rs.getString("cliente");
                    String detalle = rs.getString("detalle");
                    LocalDate fecha = fecha(rs, "fecha", id);
                    long total = Importes.centavos(rs.getDouble("monto_total"));
                    long recibido = Importes.centavos(rs.getDouble("monto_recibido"));
                    var pagos = new ArrayList<Abono>();
                    do {
                        if (rs.getObject("pago") != null) {
                            pagos.add(new Abono(rs.getInt("pago"), fecha(rs, "fecha_pago", id),
                                    Importes.centavos(rs.getDouble("monto_pagado")), false));
                        }
                        hayFila = rs.next();
                    } while (hayFila && rs.getInt("id") == id);
                    destino.accept(new VentaConPagos(id, clienteId, nombre, detalle, fecha, total, recibido, pagos));
                }
            }
        }
    }

    private static LocalDate fecha(ResultSet rs, String campo, int id) throws SQLException {
        String valor = rs.getString(campo);
        if (valor == null) throw inconsistente(id);
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException ex) {
            throw inconsistente(id);
        }
    }

    private static SQLException inconsistente(int id) {
        return new SQLException("Revisá los importes y las fechas de la venta #" + id + " y sus pagos.");
    }
}
