package com.alvear.multigraficaalvear.actualizacion;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import java.io.IOException;
import java.nio.file.*;
import java.sql.*;

/** La demo de Internet genera sus propios ejemplos. Nunca importa una base de trabajo. */
public final class BaseDePrueba {
    static final Path CASA = Publicacion.CARPETA.resolve("ensayo-casa");
    private BaseDePrueba() {}

    /** Solo el instalador la invoca sobre su directorio temporal y vacío. */
    public static void crearEnCasa(Path raiz) throws Exception {
        Files.createFile(raiz.resolve(CASA));
        Files.createFile(raiz.resolve(Publicacion.INICIALIZAR));
        abrir(raiz);
    }

    static void abrir(Path raiz) throws Exception {
        String entorno = Files.isRegularFile(raiz.resolve(CASA)) ? "ensayo-casa" : "demo-04";
        Path marca = raiz.resolve(Publicacion.INICIALIZAR);
        Path base = raiz.resolve("multigrafica.db");
        if (Files.isRegularFile(marca, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.exists(base, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("La demo necesita una carpeta nueva.");
            Path temporal = Files.createTempFile(raiz, "ejemplo-", ".tmp");
            try {
                try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + temporal.toAbsolutePath().normalize())) {
                    DatabaseInitializer.initializeDatabase(db);
                    try (var st = db.createStatement()) {
                        st.execute("CREATE TABLE prueba_internet (id TEXT PRIMARY KEY)");
                        try (var marcaBase = db.prepareStatement("INSERT INTO prueba_internet VALUES (?)")) {
                            marcaBase.setString(1, entorno);
                            marcaBase.executeUpdate();
                        }
                        st.execute("INSERT INTO clientes(nombre_empresa) VALUES ('Taller Sur'), ('Estudio Lago')");
                        st.execute("INSERT INTO servicios(nombre,categoria,precio_sugerido) VALUES " +
                                "('Etiquetas','Impresión',32500), ('Calcomanías','Impresión',23000)");
                    }
                }
                // Sin reemplazo, incluso si apareció una base durante la creación.
                Files.move(temporal, base);
                Files.delete(marca);
            } finally {
                Files.deleteIfExists(temporal);
            }
        }
        if (!Files.isRegularFile(base, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Falta la base de esta prueba.");
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + base.toAbsolutePath().normalize().toUri().toASCIIString() + "?mode=ro");
             var st = c.createStatement();
             var rs = st.executeQuery("SELECT id FROM prueba_internet")) {
            if (!rs.next() || !entorno.equals(rs.getString(1))) throw new SQLException("La base no corresponde a esta demo.");
        } catch (SQLException e) {
            throw new IOException("Usá la demo en una carpeta separada, con su propia base de ejemplo.", e);
        }
    }
}
