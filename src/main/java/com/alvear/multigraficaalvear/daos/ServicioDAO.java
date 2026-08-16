package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.models.Servicio;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ServicioDAO {

    private final Connection connection;

    public ServicioDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }

    public boolean insertar(Servicio servicio) {
        // Se limpió el campo "detalle" que generaba error de parámetros
        String sql = "INSERT INTO servicios (nombre, categoria, precio_sugerido) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, servicio.getNombre());
            stmt.setString(2, servicio.getCategoria());
            stmt.setDouble(3, servicio.getPrecioSugerido());
            
            int filasAfectadas = stmt.executeUpdate();
            if (filasAfectadas > 0) {
                // Atrapamos el ID generado
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        servicio.setId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL INSERTAR SERVICIO: " + e.getMessage());
            return false;
        }
    }

    // MÉTODO NUEVO: Para restaurar un servicio borrado conservando su ID
    public boolean insertarConId(Servicio servicio) {
        String sql = "INSERT INTO servicios (id, nombre, categoria, precio_sugerido) VALUES (?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, servicio.getId());
            stmt.setString(2, servicio.getNombre());
            stmt.setString(3, servicio.getCategoria());
            stmt.setDouble(4, servicio.getPrecioSugerido());
            
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL RESTAURAR SERVICIO: " + e.getMessage());
            return false;
        }
    }

    public boolean actualizar(Servicio servicio) {
        String sql = "UPDATE servicios SET nombre = ?, categoria = ?, precio_sugerido = ? WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, servicio.getNombre());
            stmt.setString(2, servicio.getCategoria());
            stmt.setDouble(3, servicio.getPrecioSugerido());
            stmt.setInt(4, servicio.getId());
            
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL ACTUALIZAR SERVICIO: " + e.getMessage());
            return false;
        }
    }

    public boolean eliminar(int id) {
        String sql = "DELETE FROM servicios WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL ELIMINAR SERVICIO: " + e.getMessage());
            return false;
        }
    }

    public List<Servicio> listarTodos() {
        List<Servicio> servicios = new ArrayList<>();
        String sql = "SELECT * FROM servicios ORDER BY nombre ASC";
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                Servicio servicio = new Servicio();
                servicio.setId(rs.getInt("id"));
                servicio.setNombre(rs.getString("nombre"));
                servicio.setCategoria(rs.getString("categoria"));
                servicio.setPrecioSugerido(rs.getDouble("precio_sugerido"));
                servicios.add(servicio);
            }
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL LISTAR SERVICIOS: " + e.getMessage());
        }
        return servicios;
    }
}
