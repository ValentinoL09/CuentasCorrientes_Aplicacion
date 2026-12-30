package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.clientes.ReglasCliente;
import com.alvear.multigraficaalvear.clientes.RepositorioClientes;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.config.Transaccion;
import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.models.Venta;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.alvear.multigraficaalvear.models.FichaCliente.digitos;

public class ClienteDAO implements RepositorioClientes {
    private final FuenteConexion fuente;

    public ClienteDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    public ClienteDAO(Connection connection) {
        this(() -> connection);
    }

    private static Cliente leer(ResultSet rs) throws SQLException {
        return new Cliente(rs.getInt("id"), rs.getString("nombre_empresa"), rs.getString("encargado"),
                rs.getString("telefono"), rs.getString("telefono_alternativo"), rs.getString("cuit"),
                rs.getString("correo"));
    }

    @Override
    public List<Venta> ventas() throws SQLException {
        return new VentaDAO(fuente).obtenerTodas();
    }

    @Override
    public List<Cliente> listar() throws SQLException {
        var connection = fuente.obtener();
        List<Cliente> clientes = new ArrayList<>();
        try (var stmt = connection.prepareStatement("SELECT * FROM clientes ORDER BY nombre_empresa ASC");
             var rs = stmt.executeQuery()) {
            while (rs.next()) clientes.add(leer(rs));
        }
        return clientes;
    }

    public List<Cliente> obtenerTodos() {
        try {
            return listar();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo consultar el listado de clientes.", e);
        }
    }

    private FichaCliente buscar(Connection connection, int id) throws SQLException {
        try (var stmt = connection.prepareStatement("SELECT * FROM clientes WHERE id=?")) {
            stmt.setInt(1, id);
            try (var rs = stmt.executeQuery()) {
                return rs.next() ? FichaCliente.de(leer(rs)) : null;
            }
        }
    }

    private void verificarCuit(Connection connection, FichaCliente ficha) throws SQLException {
        String numero = digitos(ficha.cuit());
        if (numero.isEmpty()) return;
        // También se compara con los CUIT escritos sin guiones en las versiones anteriores.
        try (var stmt = connection.prepareStatement(
                "SELECT id, nombre_empresa, cuit FROM clientes WHERE id<>? AND cuit IS NOT NULL")) {
            stmt.setInt(1, ficha.id());
            try (var rs = stmt.executeQuery()) {
                while (rs.next()) {
                    if (numero.equals(digitos(rs.getString("cuit"))))
                        throw new IllegalArgumentException("Ese CUIT ya pertenece a " +
                                rs.getString("nombre_empresa") + " (#" + rs.getInt("id") + ").");
                }
            }
        }
    }

    /** La misma operación revierte un cambio intercambiando los dos estados.
     * Solo un alta nueva tiene id cero. Una restauración conserva su identificador. */
    @Override
    public FichaCliente aplicar(FichaCliente antes, FichaCliente despues) throws SQLException {
        if (antes == null && despues == null || antes != null && despues != null && antes.id() != despues.id())
            throw new IllegalArgumentException("La ficha no corresponde al cliente.");
        int id = antes != null ? antes.id() : despues.id();
        int[] asignado = {id};
        var connection = fuente.obtener();
        Transaccion.ejecutar(connection, () -> {
            if ((antes != null || id != 0) && !Objects.equals(antes, buscar(connection, id)))
                throw new IllegalArgumentException("La ficha cambió. Volvé a abrir Clientes para revisar los datos.");
            if (despues == null) {
                try (var stmt = connection.prepareStatement(
                        "DELETE FROM clientes WHERE id=? AND NOT EXISTS (SELECT 1 FROM ventas WHERE cliente_id=?)")) {
                    stmt.setInt(1, id);
                    stmt.setInt(2, id);
                    if (stmt.executeUpdate() != 1)
                        throw new IllegalArgumentException("No se puede eliminar un cliente con ventas asociadas.");
                }
                return;
            }
            if (antes == null || !Objects.equals(antes.cuit(), despues.cuit())) verificarCuit(connection, despues);
            String sql = antes == null
                    ? "INSERT INTO clientes(nombre_empresa,encargado,telefono,telefono_alternativo,cuit,correo,id) VALUES (?,?,?,?,?,?,?)"
                    : "UPDATE clientes SET nombre_empresa=?,encargado=?,telefono=?,telefono_alternativo=?,cuit=?,correo=? WHERE id=?";
            try (var stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, despues.nombre());
                stmt.setString(2, despues.encargado());
                stmt.setString(3, despues.telefono());
                stmt.setString(4, despues.alternativo());
                stmt.setString(5, despues.cuit());
                stmt.setString(6, despues.correo());
                if (antes == null && id == 0) stmt.setNull(7, Types.INTEGER);
                else stmt.setInt(7, id);
                if (stmt.executeUpdate() != 1) throw new SQLException("No se modificó la ficha.");
                if (antes == null && id == 0) {
                    try (var rs = stmt.getGeneratedKeys()) {
                        if (!rs.next()) throw new SQLException("No se pudo obtener el número de cliente.");
                        asignado[0] = rs.getInt(1);
                    }
                }
            }
        });
        return despues == null ? null : despues.conId(asignado[0]);
    }

    // Compatibilidad con los métodos de alta y edición del sistema original.
    public boolean insertar(Cliente cliente) {
        return escribir(cliente, null, true);
    }

    public boolean insertarConId(Cliente cliente) {
        return escribir(cliente, null, false);
    }

    public boolean actualizar(Cliente cliente) {
        try {
            var anterior = buscar(fuente.obtener(), cliente.getId());
            return anterior != null && escribir(cliente, anterior, false);
        } catch (SQLException e) {
            return false;
        }
    }

    private boolean escribir(Cliente cliente, FichaCliente anterior, boolean alta) {
        try {
            var ficha = ReglasCliente.validar(FichaCliente.de(cliente), anterior);
            var guardada = aplicar(anterior, alta ? ficha.conId(0) : ficha);
            cliente.setId(guardada.id());
            return true;
        } catch (IllegalArgumentException | SQLException e) {
            return false;
        }
    }

    public boolean eliminar(int id) {
        try {
            var anterior = buscar(fuente.obtener(), id);
            if (anterior == null) return false;
            aplicar(anterior, null);
            return true;
        } catch (IllegalArgumentException | SQLException e) {
            return false;
        }
    }
}
