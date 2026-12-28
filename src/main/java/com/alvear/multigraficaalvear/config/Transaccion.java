package com.alvear.multigraficaalvear.config;

import java.sql.Connection;
import java.sql.SQLException;

public final class Transaccion {
    private Transaccion() {}

    @FunctionalInterface
    public interface Operacion {
        void ejecutar() throws SQLException;
    }

    public static void ejecutar(Connection conexion, Operacion operacion) throws SQLException {
        if (!conexion.getAutoCommit()) {
            throw new SQLException("Ya hay una transacción activa.");
        }
        conexion.setAutoCommit(false);
        try {
            operacion.ejecutar();
            conexion.commit();
        } catch (SQLException | RuntimeException | Error error) {
            try {
                conexion.rollback();
            } catch (SQLException fallo) {
                // Activar autocommit tras un rollback fallido podría confirmar cambios parciales.
                error.addSuppressed(fallo);
                conexion.close();
            }
            throw error;
        } finally {
            if (!conexion.isClosed()) conexion.setAutoCommit(true);
        }
    }
}
