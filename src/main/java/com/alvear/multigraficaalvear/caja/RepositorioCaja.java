package com.alvear.multigraficaalvear.caja;

import java.sql.SQLException;
import java.util.function.Consumer;

@FunctionalInterface
public interface RepositorioCaja {
    /** Lee una vez cada venta relevante con todos sus pagos ordenados por fecha e ID. */
    void leer(PeriodoCaja periodo, Consumer<VentaConPagos> destino) throws SQLException;
}
