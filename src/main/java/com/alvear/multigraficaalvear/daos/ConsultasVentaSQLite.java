package com.alvear.multigraficaalvear.daos;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.ventas.ConsultasVenta;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public record ConsultasVentaSQLite(ClienteDAO directorio, ServicioDAO catalogo, VentaDAO ventas,
                                   DetalleVentaDAO articulos) implements ConsultasVenta {
    @Override public List<Cliente> clientes() throws SQLException { return directorio.listar(); }
    @Override public List<Servicio> servicios() throws SQLException { return catalogo.listarTodos(); }
    @Override public Map<Integer, Long> saldosPorCliente() throws SQLException { return ventas.saldosPorCliente(); }
    @Override public List<Venta> historial() throws SQLException { return ventas.obtenerTodas(); }
    @Override public List<DetalleVenta> detalles(int ventaId) throws SQLException { return articulos.listarPorVenta(ventaId); }
}
