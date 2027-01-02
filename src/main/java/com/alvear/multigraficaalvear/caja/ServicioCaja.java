package com.alvear.multigraficaalvear.caja;

import java.sql.SQLException;
import java.time.LocalDate;

public final class ServicioCaja {
    private final RepositorioCaja repositorio;

    public ServicioCaja(RepositorioCaja repositorio) {
        this.repositorio = repositorio;
    }

    public Cierre consultar(PeriodoCaja periodo) throws SQLException {
        if (!PeriodoCaja.valido(periodo.inicio(), periodo.fin(), LocalDate.now())) {
            throw new IllegalArgumentException("Elegí un período válido hasta hoy.");
        }
        var calculadora = new CalculadoraCierre(periodo);
        try {
            repositorio.leer(periodo, calculadora::agregar);
            return calculadora.cerrar();
        } catch (ArithmeticException e) {
            throw new SQLException("El total supera el límite permitido. Elegí un período más corto.", e);
        } catch (IllegalArgumentException e) {
            throw new SQLException(e.getMessage(), e);
        }
    }
}
