package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.TipoVenta;

import java.sql.SQLException;
import java.util.List;

public interface TiposVenta {
    List<TipoVenta> obtenerTodos() throws SQLException;
    void insertar(TipoVenta tipo) throws SQLException;
    void actualizar(TipoVenta tipo) throws SQLException;
    void eliminar(int id) throws SQLException;
}
