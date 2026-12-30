package com.alvear.multigraficaalvear.config;

import java.sql.Connection;
import java.sql.SQLException;

/** Presta una conexión al comienzo de una operación. El dueño controla su ciclo de vida. */
@FunctionalInterface
public interface FuenteConexion {
    Connection obtener() throws SQLException;
}
