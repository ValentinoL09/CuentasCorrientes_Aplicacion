package com.alvear.multigraficaalvear.pagos;

import com.alvear.multigraficaalvear.models.CobroVenta;
import com.alvear.multigraficaalvear.models.Pago;
import com.alvear.multigraficaalvear.models.Venta;
import com.alvear.multigraficaalvear.utils.Importes;

import java.sql.SQLException;
import java.util.OptionalDouble;

public final class ServicioPagos {
    /** Cada operación debe retornar únicamente después de confirmar la transacción. */
    public interface Registro {
        void registrar(Venta venta, Pago pago) throws SQLException;
        CobroVenta corregirMonto(Venta venta, Pago pago, double monto) throws SQLException;
    }

    private final Registro registro;
    private final GestorBorradores borradores;

    public ServicioPagos(Registro registro, GestorBorradores borradores) {
        this.registro = registro;
        this.borradores = borradores;
    }

    /** Un importe vacío indica que el operador canceló el diálogo. */
    public boolean confirmar(Venta venta, Pago pago, OptionalDouble importe) throws SQLException {
        if (importe.isEmpty()) return false;
        if (pago.getId() > 0) {
            var cobro = registro.corregirMonto(venta, pago, importe.getAsDouble());
            // Una corrección parcial no consume el pago nuevo que se estaba escribiendo.
            if (cobro.saldo() == 0) borradores.limpiar(venta.getId());
        } else {
            if (Importes.validar(pago.getMontoPagado()) != Importes.validar(importe.getAsDouble())) {
                throw new IllegalArgumentException("El importe cambió. Revisá el pago antes de continuar.");
            }
            registro.registrar(venta, pago);
            borradores.limpiar(venta.getId());
        }
        return true;
    }
}
