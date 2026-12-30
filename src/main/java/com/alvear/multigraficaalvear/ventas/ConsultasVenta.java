package com.alvear.multigraficaalvear.ventas;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.DetalleVenta;
import com.alvear.multigraficaalvear.models.Servicio;
import com.alvear.multigraficaalvear.models.Venta;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** Solo lecturas del formulario y del historial. Las altas pasan por ServicioVentas. */
public interface ConsultasVenta {
    List<Cliente> clientes() throws SQLException;
    List<Servicio> servicios() throws SQLException;
    Map<Integer, Long> saldosPorCliente() throws SQLException;
    List<Venta> historial() throws SQLException;
    List<DetalleVenta> detalles(int ventaId) throws SQLException;
}
