package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.config.Transaccion;
import com.alvear.multigraficaalvear.models.FichaServicio;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class ServicioDAO implements RepositorioServicios {
    private final FuenteConexion fuente;

    public ServicioDAO(FuenteConexion fuente) {
        this.fuente = fuente;
    }

    public ServicioDAO(Connection connection) {
        this(() -> connection);
    }

    private static FichaServicio leer(ResultSet rs) throws SQLException {
        double precio = rs.getDouble("precio_sugerido");
        Double importe = rs.wasNull() ? null : precio;
        return new FichaServicio(rs.getInt("id"), rs.getString("nombre"), rs.getString("categoria"),
                importe, rs.getString("detalle"), rs.getString("icono"));
    }

    private List<FichaServicio> listar(Connection connection) throws SQLException {
        var lista = new ArrayList<FichaServicio>();
        try (var p = connection.prepareStatement("SELECT * FROM servicios ORDER BY nombre, id");
             var r = p.executeQuery()) {
            while (r.next()) lista.add(leer(r));
        }
        return lista;
    }

    public List<Servicio> listarTodos() throws SQLException {
        return listar(fuente.obtener()).stream().map(f -> new Servicio(f.id(), f.nombre(), f.categoria(),
                f.precio() == null ? 0 : f.precio(), f.icono())).toList();
    }

    /** Un servicio repetido en distintos renglones de una venta cuenta una sola vez. */
    @Override
    public List<Entrada> catalogo() throws SQLException {
        var connection = fuente.obtener();
        String sql = """
                WITH usos AS (
                    SELECT d.servicio_id, v.id, v.fecha, c.nombre_empresa,
                           MIN(d.precio_unitario) AS minimo, MAX(d.precio_unitario) AS maximo,
                           COUNT(*) OVER (PARTITION BY d.servicio_id) AS cantidad,
                           ROW_NUMBER() OVER (PARTITION BY d.servicio_id ORDER BY v.fecha DESC, v.id DESC) AS fila
                    FROM detalle_ventas d JOIN ventas v ON d.venta_id = v.id
                    LEFT JOIN clientes c ON v.cliente_id = c.id
                    GROUP BY d.servicio_id, v.id
                ) SELECT * FROM usos WHERE fila <= 3 ORDER BY servicio_id, fila
                """;
        Map<Integer, Integer> cantidades = new HashMap<>();
        Map<Integer, List<Uso>> ventas = new HashMap<>();
        try (var p = connection.prepareStatement(sql); var r = p.executeQuery()) {
            while (r.next()) {
                int id = r.getInt("servicio_id");
                cantidades.put(id, r.getInt("cantidad"));
                String fecha = r.getString("fecha");
                ventas.computeIfAbsent(id, k -> new ArrayList<>()).add(new Uso(r.getInt("id"),
                        fecha == null || fecha.isBlank() ? null : LocalDate.parse(fecha),
                        Objects.toString(r.getString("nombre_empresa"), "Sin cliente"),
                        Importes.centavos(r.getDouble("minimo")), Importes.centavos(r.getDouble("maximo"))));
            }
        }
        return listar(connection).stream().map(f -> new Entrada(f, cantidades.getOrDefault(f.id(), 0),
                List.copyOf(ventas.getOrDefault(f.id(), List.of())))).toList();
    }

    private FichaServicio buscar(Connection connection, int id) throws SQLException {
        try (var p = connection.prepareStatement("SELECT * FROM servicios WHERE id=?")) {
            p.setInt(1, id);
            try (var r = p.executeQuery()) { return r.next() ? leer(r) : null; }
        }
    }

    /** Se vuelve a verificar cada fila dentro de la transacción, incluso al deshacer. */
    @Override
    public List<Edicion> aplicar(List<Edicion> cambios) throws SQLException {
        if (cambios.isEmpty()) throw new IllegalArgumentException("No hay cambios para guardar.");
        var guardados = new ArrayList<Edicion>();
        var connection = fuente.obtener();
        Transaccion.ejecutar(connection, () -> {
            var ids = new HashSet<Integer>();
            for (var c : cambios) {
                if (!ids.add(c.id())) throw new IllegalArgumentException("Se repitió un servicio.");
                if (c.id() != 0 && !Objects.equals(c.antes(), buscar(connection, c.id())))
                    throw new IllegalArgumentException("El catálogo cambió. Volvé a abrir Servicios antes de continuar.");
                guardados.add(escribir(connection, c));
            }
        });
        return List.copyOf(guardados);
    }

    private Edicion escribir(Connection connection, Edicion cambio) throws SQLException {
        var f = cambio.despues();
        if (f == null) {
            try (var p = connection.prepareStatement(
                    "DELETE FROM servicios WHERE id=? AND NOT EXISTS (SELECT 1 FROM detalle_ventas WHERE servicio_id=?)")) {
                p.setInt(1, cambio.id());
                p.setInt(2, cambio.id());
                if (p.executeUpdate() != 1)
                    throw new IllegalArgumentException("No se puede eliminar un servicio con ventas asociadas.");
            }
            return cambio;
        }
        if (f.nombre() == null || f.nombre().isBlank()) throw new IllegalArgumentException("Falta el nombre del servicio.");
        if (f.precio() != null && Importes.validar(f.precio()) < 0)
            throw new IllegalArgumentException("El precio no puede ser negativo.");
        boolean alta = cambio.antes() == null;
        String sql = alta
                ? "INSERT INTO servicios(nombre,categoria,precio_sugerido,detalle,icono,id) VALUES(?,?,?,?,?,?)"
                : "UPDATE servicios SET nombre=?,categoria=?,precio_sugerido=?,detalle=?,icono=? WHERE id=?";
        try (var p = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1, f.nombre());
            p.setString(2, f.categoria());
            if (f.precio() == null) p.setNull(3, Types.REAL); else p.setDouble(3, f.precio());
            p.setString(4, f.detalle());
            p.setString(5, f.icono());
            if (alta && f.id() == 0) p.setNull(6, Types.INTEGER); else p.setInt(6, f.id());
            if (p.executeUpdate() != 1) throw new SQLException("No se pudo guardar el servicio.");
            if (alta && f.id() == 0) {
                try (var keys = p.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Falta el número de servicio.");
                    f = f.conId(keys.getInt(1));
                }
            }
        }
        return new Edicion(cambio.antes(), f);
    }

    // Métodos del catálogo original, para los consumidores que usan el modelo mutable.
    public boolean insertar(Servicio s) { return guardar(s, true, 0); }
    public boolean insertarConId(Servicio s) { return guardar(s, true, s.getId()); }
    public boolean actualizar(Servicio s) { return guardar(s, false, s.getId()); }

    private boolean guardar(Servicio s, boolean alta, int id) {
        try {
            var antes = alta ? null : buscar(fuente.obtener(), id);
            if (!alta && antes == null) return false;
            var f = new FichaServicio(id, s.getNombre(), s.getCategoria(), s.getPrecioSugerido(),
                    antes == null ? null : antes.detalle(), antes == null ? s.getIcono() : antes.icono());
            s.setId(aplicar(List.of(new Edicion(antes, f))).get(0).id());
            return true;
        } catch (SQLException | IllegalArgumentException e) { return false; }
    }

    public boolean eliminar(int id) {
        try {
            aplicar(List.of(new Edicion(buscar(fuente.obtener(), id), null)));
            return true;
        } catch (SQLException | IllegalArgumentException e) { return false; }
    }
}
