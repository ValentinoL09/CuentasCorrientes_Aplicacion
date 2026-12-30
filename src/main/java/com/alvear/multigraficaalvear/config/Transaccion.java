package com.alvear.multigraficaalvear.config;

import java.sql.Connection;
import java.sql.SQLException;

public final class Transaccion {
    private Transaccion() {}

    @FunctionalInterface
    public interface Operacion {
        void ejecutar() throws SQLException;
    }

    public static final class ResultadoIncierto extends SQLException {
        private ResultadoIncierto(Throwable causa) {
            super("No se pudo confirmar el resultado. Revisá los datos antes de repetir la operación.", causa);
        }
    }

    public static void ejecutar(Connection conexion, Operacion operacion) throws SQLException {
        if (!conexion.getAutoCommit()) throw new SQLException("Ya hay una transacción activa.");
        try {
            conexion.setAutoCommit(false);
        } catch (SQLException fallo) {
            DatabaseConnection.descartar(conexion, fallo);
            throw fallo;
        }
        try {
            operacion.ejecutar();
        } catch (SQLException | RuntimeException | Error error) {
            try {
                conexion.rollback();
            } catch (SQLException fallo) {
                // Activar autocommit después de un rollback fallido podría confirmar cambios parciales.
                error.addSuppressed(fallo);
                DatabaseConnection.descartar(conexion, error);
                if (error instanceof Error fatal) throw fatal;
                throw new ResultadoIncierto(error);
            }
            restablecer(conexion, error);
            throw error;
        }
        try {
            conexion.commit();
        } catch (SQLException error) {
            // Un fallo de comunicación no informa si el COMMIT llegó a ejecutarse.
            try {
                conexion.rollback();
            } catch (SQLException fallo) {
                error.addSuppressed(fallo);
            }
            DatabaseConnection.descartar(conexion, error);
            throw new ResultadoIncierto(error);
        }
        restablecer(conexion, null);
    }

    private static void restablecer(Connection conexion, Throwable causa) {
        try {
            conexion.setAutoCommit(true);
        } catch (SQLException fallo) {
            DatabaseConnection.descartar(conexion, fallo);
            if (causa != null) causa.addSuppressed(fallo);
            // El commit ya se confirmó. No comunicar un fallo de escritura al operador.
            else System.getLogger(Transaccion.class.getName()).log(System.Logger.Level.WARNING,
                    "Operación confirmada. Se descartó la conexión al restablecer el modo automático.", fallo);
        }
    }
}
