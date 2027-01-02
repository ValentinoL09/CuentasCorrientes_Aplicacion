package com.alvear.multigraficaalvear.pagos;

import com.alvear.multigraficaalvear.models.Pago;

import java.sql.SQLException;
import java.util.List;

public interface RepositorioPagos extends ServicioPagos.Registro {
    List<Pago> obtenerPorVenta(int ventaId) throws SQLException;
}
