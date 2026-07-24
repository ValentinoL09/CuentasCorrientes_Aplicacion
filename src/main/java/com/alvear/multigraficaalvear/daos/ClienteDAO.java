package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.DatabaseConnection;
import com.alvear.multigraficaalvear.models.Cliente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ClienteDAO {

    private final Connection connection;

    public ClienteDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }

    public boolean insertar(Cliente cliente) {
        String sql = "INSERT INTO clientes (nombre_empresa, encargado, telefono, telefono_alternativo, cuit, correo) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, cliente.getNombreEmpresa());
            stmt.setString(2, cliente.getEncargado());
            stmt.setString(3, cliente.getTelefono());
            stmt.setString(4, cliente.getTelefonoAlternativo());
            
            // LÓGICA NUEVA: Si el CUIT está vacío, enviamos un NULL a la base de datos
            if (cliente.getCuit() == null || cliente.getCuit().isEmpty()) {
                stmt.setNull(5, java.sql.Types.VARCHAR);
            } else {
                stmt.setString(5, cliente.getCuit());
            }
            
            stmt.setString(6, cliente.getCorreo());
            
            int filasAfectadas = stmt.executeUpdate();
            return filasAfectadas > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL INSERTAR: " + e.getMessage());
            return false;
        }
    }

    public boolean actualizar(Cliente cliente) {
        String sql = "UPDATE clientes SET nombre_empresa = ?, encargado = ?, telefono = ?, telefono_alternativo = ?, cuit = ?, correo = ? WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, cliente.getNombreEmpresa());
            stmt.setString(2, cliente.getEncargado());
            stmt.setString(3, cliente.getTelefono());
            stmt.setString(4, cliente.getTelefonoAlternativo());
            
            // LÓGICA NUEVA: Lo mismo para cuando modificamos un cliente
            if (cliente.getCuit() == null || cliente.getCuit().isEmpty()) {
                stmt.setNull(5, java.sql.Types.VARCHAR);
            } else {
                stmt.setString(5, cliente.getCuit());
            }
            
            stmt.setString(6, cliente.getCorreo());
            stmt.setInt(7, cliente.getId());
            
            int filasAfectadas = stmt.executeUpdate();
            return filasAfectadas > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL ACTUALIZAR: " + e.getMessage());
            return false;
        }
    }

    public List<Cliente> obtenerTodos() {
        List<Cliente> clientes = new ArrayList<>();
        String sql = "SELECT * FROM clientes ORDER BY nombre_empresa ASC";
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                Cliente cliente = new Cliente();
                cliente.setId(rs.getInt("id"));
                cliente.setNombreEmpresa(rs.getString("nombre_empresa"));
                cliente.setEncargado(rs.getString("encargado"));
                cliente.setTelefono(rs.getString("telefono"));
                cliente.setTelefonoAlternativo(rs.getString("telefono_alternativo"));
                cliente.setCuit(rs.getString("cuit"));
                cliente.setCorreo(rs.getString("correo"));
                clientes.add(cliente);
            }
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL LISTAR: " + e.getMessage());
        }
        return clientes;
    }

    // AHORA DEVUELVE BOOLEAN
    public boolean eliminar(int id) {
        String sql = "DELETE FROM clientes WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            
            int filasAfectadas = stmt.executeUpdate();
            return filasAfectadas > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL ELIMINAR: " + e.getMessage());
            return false;
        }
    }
}