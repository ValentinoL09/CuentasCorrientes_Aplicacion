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
        // Le pedimos a SQLite que nos devuelva el ID generado
        try (PreparedStatement stmt = connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, cliente.getNombreEmpresa());
            stmt.setString(2, cliente.getEncargado());
            stmt.setString(3, cliente.getTelefono());
            stmt.setString(4, cliente.getTelefonoAlternativo());
            if (cliente.getCuit() == null || cliente.getCuit().isEmpty()) {
                stmt.setNull(5, java.sql.Types.VARCHAR);
            } else {
                stmt.setString(5, cliente.getCuit());
            }
            stmt.setString(6, cliente.getCorreo());
            
            int filasAfectadas = stmt.executeUpdate();
            if (filasAfectadas > 0) {
                // Atrapamos el ID y se lo guardamos al cliente en memoria
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        cliente.setId(rs.getInt(1));
                    }
                }
                return true;
            }
            return false;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL INSERTAR: " + e.getMessage());
            return false;
        }
    }

    // MÉTODO NUEVO: Para restaurar un cliente borrado conservando su ID
    public boolean insertarConId(Cliente cliente) {
        String sql = "INSERT INTO clientes (id, nombre_empresa, encargado, telefono, telefono_alternativo, cuit, correo) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, cliente.getId());
            stmt.setString(2, cliente.getNombreEmpresa());
            stmt.setString(3, cliente.getEncargado());
            stmt.setString(4, cliente.getTelefono());
            stmt.setString(5, cliente.getTelefonoAlternativo());
            if (cliente.getCuit() == null || cliente.getCuit().isEmpty()) {
                stmt.setNull(6, java.sql.Types.VARCHAR);
            } else {
                stmt.setString(6, cliente.getCuit());
            }
            stmt.setString(7, cliente.getCorreo());
            
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL RESTAURAR: " + e.getMessage());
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
            if (cliente.getCuit() == null || cliente.getCuit().isEmpty()) {
                stmt.setNull(5, java.sql.Types.VARCHAR);
            } else {
                stmt.setString(5, cliente.getCuit());
            }
            stmt.setString(6, cliente.getCorreo());
            stmt.setInt(7, cliente.getId());
            
            return stmt.executeUpdate() > 0;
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

    public boolean eliminar(int id) {
        String sql = "DELETE FROM clientes WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("ERROR SQL AL ELIMINAR: " + e.getMessage());
            return false;
        }
    }
}