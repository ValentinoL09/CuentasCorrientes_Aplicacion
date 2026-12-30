package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.models.TipoVenta;
import com.alvear.multigraficaalvear.ventas.TiposVenta;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TipoVentaDAO implements TiposVenta {

    private final FuenteConexion fuente;

    public TipoVentaDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    @Override public void insertar(TipoVenta tipoVenta) throws SQLException {
        String sql = "INSERT INTO tipos_venta (nombre) VALUES (?)";
        try (PreparedStatement stmt = fuente.obtener().prepareStatement(sql)) {
            stmt.setString(1, tipoVenta.getNombre());
            if (stmt.executeUpdate() != 1) throw new SQLException("No se modificó el tipo de venta.");
        }
    }

    @Override public List<TipoVenta> obtenerTodos() throws SQLException {
        List<TipoVenta> tipos = new ArrayList<>();
        String sql = "SELECT * FROM tipos_venta";
        try (PreparedStatement stmt = fuente.obtener().prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                TipoVenta tipo = new TipoVenta();
                tipo.setId(rs.getInt("id"));
                tipo.setNombre(rs.getString("nombre"));
                tipos.add(tipo);
            }
        }
        return tipos;
    }

    @Override public void actualizar(TipoVenta tipoVenta) throws SQLException {
        String sql = "UPDATE tipos_venta SET nombre = ? WHERE id = ?";
        try (PreparedStatement stmt = fuente.obtener().prepareStatement(sql)) {
            stmt.setString(1, tipoVenta.getNombre());
            stmt.setInt(2, tipoVenta.getId());
            if (stmt.executeUpdate() != 1) throw new SQLException("No se modificó el tipo de venta.");
        }
    }

    @Override public void eliminar(int id) throws SQLException {
        String sql = "DELETE FROM tipos_venta WHERE id = ?";
        try (PreparedStatement stmt = fuente.obtener().prepareStatement(sql)) {
            stmt.setInt(1, id);
            if (stmt.executeUpdate() != 1) throw new SQLException("No se modificó el tipo de venta.");
        }
    }
}
