package com.alvear.multigraficaalvear.config;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteOpenMode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Connection;
import java.sql.SQLException;

/** Una sesión para las operaciones secuenciales del hilo de JavaFX. */
public final class DatabaseConnection implements FuenteConexion, AutoCloseable {
    private final Path archivo;
    private final Object identidad;
    private Connection conexion;
    private boolean cerrada;

    private DatabaseConnection(Path archivo, Connection conexion, Object identidad) {
        this.archivo = archivo;
        this.conexion = conexion;
        this.identidad = identidad;
    }

    public static DatabaseConnection abrir(Path ruta, boolean permitirCrear) throws SQLException {
        var archivo = ruta.toAbsolutePath().normalize();
        if (!permitirCrear) identificar(archivo);
        var inicial = conectar(archivo, permitirCrear);
        try {
            DatabaseInitializer.initializeDatabase(inicial);
            return new DatabaseConnection(archivo, inicial, identificar(archivo));
        } catch (SQLException | RuntimeException | Error error) {
            descartar(inicial, error);
            throw error;
        }
    }

    private static Connection conectar(Path archivo, boolean crear) throws SQLException {
        var opciones = new SQLiteConfig();
        opciones.enforceForeignKeys(true);
        if (!crear) opciones.resetOpenMode(SQLiteOpenMode.CREATE);
        return opciones.createConnection("jdbc:sqlite:" + archivo.toUri().toASCIIString());
    }

    private static Object identificar(Path archivo) throws SQLException {
        try {
            var datos = Files.readAttributes(archivo, BasicFileAttributes.class);
            if (!datos.isRegularFile() || datos.size() == 0) throw new SQLException("Base de datos no disponible.");
            return datos.fileKey();
        } catch (IOException | SecurityException error) {
            throw new SQLException("No se pudo acceder a la base de datos.", error);
        }
    }

    @Override public Connection obtener() throws SQLException {
        if (cerrada) throw new SQLException("La sesión ya terminó.");
        var actual = identificar(archivo);
        if (identidad != null && !identidad.equals(actual))
            throw new SQLException("El archivo de datos cambió. Cerrá el programa y revisá la base.");
        if (!conexion.isClosed()) {
            if (!conexion.getAutoCommit()) throw new SQLException("Ya hay una transacción activa.");
            if (conexion.isValid(1)) return conexion;
            conexion.close();
        }
        // Reabrir antes de empezar. Nunca ejecutar otra vez una operación que ya empezó.
        var nueva = conectar(archivo, false);
        try (var st = nueva.createStatement()) {
            // En algunos sistemas de archivos no hay fileKey. No migrar ni crear tablas al reconectar.
            st.executeQuery("""
                    SELECT c.nombre_empresa, s.nombre, v.monto_recibido, d.venta_id, p.monto_pagado
                    FROM clientes c, servicios s, ventas v, detalle_ventas d, pagos_cuenta_corriente p
                    LIMIT 0
                    """).close();
        } catch (SQLException error) {
            descartar(nueva, error);
            throw error;
        }
        conexion = nueva;
        return conexion;
    }

    static void descartar(Connection conexion, Throwable causa) {
        try {
            conexion.close();
        } catch (SQLException fallo) {
            causa.addSuppressed(fallo);
        }
    }

    @Override public void close() throws SQLException {
        cerrada = true;
        conexion.close();
    }
}
