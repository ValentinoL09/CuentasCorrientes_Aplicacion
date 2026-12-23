package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.config.Transaccion;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.models.ResumenInicio;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

public class VentaDAO {
    private final Connection connection;

    public VentaDAO() {
        this(DatabaseConnection.getInstance().getConnection());
    }

    VentaDAO(Connection connection) {
        this.connection = connection;
    }

    public static double calcularTotal(List<DetalleVenta> detalles) {
        long suma = 0;
        for (DetalleVenta detalle : detalles) {
            long precio = Importes.validar(detalle.getPrecioUnitario());
            if (detalle.getCantidad() <= 0 || precio <= 0) {
                throw new IllegalArgumentException("La cantidad y el precio deben ser mayores a cero.");
            }
            try {
                suma = Math.addExact(suma, Math.multiplyExact(precio, detalle.getCantidad()));
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("El total de la venta es demasiado grande.");
            }
        }
        Importes.validar(suma / 100.0);
        return suma / 100.0;
    }

    public void registrar(Venta venta, List<DetalleVenta> detalles) throws SQLException {
        if (venta.getFecha() == null || venta.getFecha().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Seleccione una fecha de venta hasta hoy.");
        }
        if (detalles.isEmpty() || calcularTotal(detalles) != venta.getMontoTotal()) {
            throw new IllegalArgumentException("Verifique los artículos y el total de la venta.");
        }
        if (Importes.validar(venta.getMontoRecibido()) < 0 || venta.getMontoRecibido() > venta.getMontoTotal()) {
            throw new IllegalArgumentException("El monto recibido debe estar entre cero y el total de la venta.");
        }
        Transaccion.ejecutar(connection, () -> {
            int id = insertar(venta);
            DetalleVentaDAO detalleDAO = new DetalleVentaDAO(connection);
            for (DetalleVenta detalle : detalles) detalleDAO.insertar(id, detalle);
            if (venta.getMontoRecibido() > 0) {
                new PagoDAO(connection).insertarMovimiento(new Pago(id, venta.getMontoRecibido(), venta.getFecha()));
            }
        });
    }

    private int insertar(Venta venta) throws SQLException {
        String sql = """
                INSERT INTO ventas (cliente_id, descripcion, monto_total, monto_recibido, fecha, detalle)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, venta.getClienteId());
            stmt.setString(2, venta.getDescripcion());
            stmt.setDouble(3, venta.getMontoTotal());
            stmt.setDouble(4, venta.getMontoRecibido());
            stmt.setString(5, venta.getFecha().toString());
            stmt.setString(6, venta.getDetalle());
            if (stmt.executeUpdate() != 1) throw new SQLException("No se pudo guardar la venta.");
            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
                throw new SQLException("No se obtuvo el número de venta.");
            }
        }
    }

    /** Saldos de todo el catálogo, sin limitar a los cuatro clientes del menú. */
    public Map<Integer, Long> saldosPorCliente() throws SQLException {
        Map<Integer, Long> saldos = new HashMap<>();
        String sql = "SELECT cliente_id, monto_total, monto_recibido FROM ventas WHERE monto_total > COALESCE(monto_recibido,0)";
        try (PreparedStatement stmt = connection.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                long saldo = Importes.centavos(rs.getDouble(2)) - Importes.centavos(rs.getDouble(3));
                if (saldo > 0) saldos.merge(rs.getInt(1), saldo, Math::addExact);
            }
        }
        return saldos;
    }

    public ResumenInicio resumenInicio() throws SQLException {
        String sql = """
                SELECT v.id, v.cliente_id, v.fecha, v.monto_total, v.monto_recibido,
                       CASE WHEN repetidos.nombre IS NOT NULL THEN c.nombre_empresa || ' · #' || c.id
                            ELSE COALESCE(c.nombre_empresa, 'Cliente eliminado #' || v.cliente_id, 'Sin cliente')
                       END AS nombre
                FROM ventas v LEFT JOIN clientes c ON c.id = v.cliente_id
                LEFT JOIN (SELECT nombre_empresa AS nombre FROM clientes
                           GROUP BY nombre_empresa HAVING COUNT(*) > 1) repetidos
                       ON c.nombre_empresa = repetidos.nombre
                ORDER BY v.fecha DESC, v.id DESC
                """;
        var resumen = new ResumenInicio.Acumulador();
        try (PreparedStatement stmt = connection.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                resumen.agregar(rs.getInt("id"), rs.getInt("cliente_id"), rs.getString("nombre"),
                        rs.getString("fecha"), rs.getDouble("monto_total"), rs.getDouble("monto_recibido"));
            }
        }
        return resumen.resultado();
    }

    public List<Venta> obtenerTodas() throws SQLException {
        return consultar(null);
    }

    public List<Venta> obtenerPorCliente(int clienteId) throws SQLException {
        return consultar(clienteId);
    }

    private List<Venta> consultar(Integer clienteId) throws SQLException {
        List<Venta> ventas = new ArrayList<>();
        // No ocultar ventas antiguas si ya se eliminó al cliente.
        String sql = """
                SELECT v.*, COALESCE(c.nombre_empresa, 'Cliente eliminado #' || v.cliente_id, 'Sin cliente') AS nombre_cliente
                FROM ventas v LEFT JOIN clientes c ON v.cliente_id = c.id
                """ + (clienteId == null ? "" : "WHERE v.cliente_id = ? ") + "ORDER BY v.id DESC";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            if (clienteId != null) stmt.setInt(1, clienteId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Venta venta = new Venta(rs.getInt("id"), rs.getInt("cliente_id"), rs.getString("descripcion"),
                            rs.getDouble("monto_total"), rs.getDouble("monto_recibido"),
                            LocalDate.parse(rs.getString("fecha")), rs.getString("detalle"));
                    venta.setNombreCliente(rs.getString("nombre_cliente"));
                    ventas.add(venta);
                }
            }
        }
        return ventas;
    }
}
