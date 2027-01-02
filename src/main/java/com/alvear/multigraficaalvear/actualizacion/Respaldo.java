package com.alvear.multigraficaalvear.actualizacion;

import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Usa una conexión independiente y guarda también los cambios confirmados en el WAL. */
public final class Respaldo {
    private Respaldo() {}

    public static Path crear(Path origen, Path carpeta, String version) throws Exception {
        return crear(origen, carpeta, version, Respaldo::comprobarIntegridad);
    }

    @FunctionalInterface
    interface Control { void verificar(Path copia) throws Exception; }

    static Path crear(Path origen, Path carpeta, String version, Control control) throws Exception {
        Publicacion.validarVersion(version);
        Path base = origen.toAbsolutePath().normalize();
        if (!Files.isRegularFile(base) || Files.size(base) == 0) throw new SQLException("Falta la base en uso.");
        Files.createDirectories(carpeta);
        String fecha = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        String nombre = "Multigrafica_" + fecha + "_v" + version + "_" + UUID.randomUUID().toString().substring(0,8);
        Path destino = carpeta.resolve(nombre + ".db");
        Path temp = Files.createTempFile(carpeta, "copia-", ".tmp");
        try {
            try (Connection db = soloLectura(base);
                 var consulta = db.prepareStatement("VACUUM INTO ?")) {
                consulta.setString(1, temp.toAbsolutePath().toString());
                consulta.execute();
            }
            control.verificar(temp);
            return Files.move(temp, destino, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void comprobarIntegridad(Path archivo) throws SQLException {
        try (Connection copia = soloLectura(archivo); Statement st = copia.createStatement()) {
            try (ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
                if (!rs.next() || !"ok".equals(rs.getString(1)) || rs.next())
                    throw new SQLException("La copia no pasó la comprobación de integridad.");
            }
            try (var rs = st.executeQuery("SELECT count(*) FROM sqlite_master WHERE type='table' " +
                    "AND name IN ('ventas','clientes','pagos_cuenta_corriente','servicios','detalle_ventas')")) {
                if (!rs.next() || rs.getInt(1) != 5) throw new SQLException("Faltan tablas en el respaldo.");
            }
        }
    }

    private static Connection soloLectura(Path archivo) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + archivo.toAbsolutePath().toUri().toASCIIString() + "?mode=ro");
    }
}
