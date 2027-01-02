package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.models.DetalleVenta;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DetalleVentaDAO {

    private final FuenteConexion fuente;

    public DetalleVentaDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    DetalleVentaDAO(Connection connection) {
        this(() -> connection);
    }

    void insertar(int ventaId, DetalleVenta detalle) throws SQLException {
        var connection = fuente.obtener();
        String sql = "INSERT INTO detalle_ventas (venta_id, servicio_id, cantidad, precio_unitario) VALUES (?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, ventaId);
            stmt.setInt(2, detalle.getServicioId());
            stmt.setInt(3, detalle.getCantidad());
            stmt.setDouble(4, detalle.getPrecioUnitario());
            if (stmt.executeUpdate() != 1) throw new SQLException("No se pudo guardar el artículo.");
        }
    }

    public List<DetalleVenta> listarPorVenta(int ventaId) throws SQLException {
        var connection = fuente.obtener();
        List<DetalleVenta> detalles = new ArrayList<>();
        String sql = "SELECT d.id, d.venta_id, d.servicio_id, d.cantidad, d.precio_unitario, COALESCE(d.nombre_servicio, s.nombre, 'Servicio eliminado #' || d.servicio_id) AS nombre_servicio " +
                     "FROM detalle_ventas d " +
                     "LEFT JOIN servicios s ON d.servicio_id = s.id " +
                     "WHERE d.venta_id = ?";
                     
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, ventaId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    DetalleVenta detalle = new DetalleVenta();
                    detalle.setId(rs.getInt("id"));
                    detalle.setVentaId(rs.getInt("venta_id"));
                    detalle.setServicioId(rs.getInt("servicio_id"));
                    detalle.setCantidad(rs.getInt("cantidad"));
                    detalle.setPrecioUnitario(rs.getDouble("precio_unitario"));
                    detalle.setNombreServicio(rs.getString("nombre_servicio")); // Lo guardamos
                    detalles.add(detalle);
                }
            }
        }
        return detalles;
    }
}