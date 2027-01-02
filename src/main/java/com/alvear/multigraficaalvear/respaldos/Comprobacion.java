package com.alvear.multigraficaalvear.respaldos;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;

/** Comprueba una instantánea independiente. Abre el respaldo en modo de solo lectura. */
public final class Comprobacion {
    private Comprobacion() {}

    static final List<String> TABLAS = List.of("clientes", "tipos_venta", "servicios", "ventas",
            "detalle_ventas", "pagos_cuenta_corriente", "auditoria");
    private static final Map<String,String> CAMPOS = Map.of(
            "clientes", "id nombre_empresa telefono cuit correo encargado telefono_alternativo detalle",
            "tipos_venta", "id nombre",
            "servicios", "id nombre categoria precio_sugerido detalle icono",
            "ventas", "id cliente_id tipo_venta_id descripcion monto_total monto_recibido fecha detalle",
            "detalle_ventas", "id venta_id servicio_id cantidad precio_unitario nombre_servicio",
            "pagos_cuenta_corriente", "id venta_id monto_pagado fecha",
            "auditoria", "id tabla_afectada registro_id tipo_operacion datos_anteriores fecha_hora");
    private static final Set<String> OPCIONALES = Set.of("servicios.icono","detalle_ventas.nombre_servicio",
            "clientes.encargado","clientes.telefono_alternativo","clientes.detalle","servicios.detalle","ventas.detalle");

    static Connection abrir(Path p, boolean lectura) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + p.toAbsolutePath().toUri().toASCIIString()
                + (lectura ? "?mode=ro" : "?mode=rw") + "&foreign_keys=on&busy_timeout=5000");
    }

    static String huella(Path p) throws Exception {
        var hash = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(p)) {
            var datos = new byte[65536];
            int n;
            while ((n = in.read(datos)) != -1) hash.update(datos,0,n);
        }
        return HexFormat.of().formatHex(hash.digest());
    }

    static String cambios(Path db) throws Exception {
        Path wal = Path.of(db + "-wal");
        return huella(db) + (Files.isRegularFile(wal) && Files.size(wal)>0 ? huella(wal) : "");
    }

    static void archivo(Path archivo) throws IOException {
        if (!Files.isRegularFile(archivo, LinkOption.NOFOLLOW_LINKS) || Files.size(archivo)==0)
            throw new IOException("La copia no está disponible o está vacía.");
        for (var sufijo : List.of("-wal", "-journal")) {
            var otro = Path.of(archivo + sufijo);
            if (Files.exists(otro) && Files.size(otro) != 0)
                throw new IOException("Elegí una copia cerrada y completa, no una base en uso.");
        }
    }

    static void verificar(Statement st) throws SQLException {
        try (var r = st.executeQuery("PRAGMA integrity_check")) {
            if (!r.next() || !"ok".equals(r.getString(1)) || r.next())
                throw new SQLException("La copia no pasó el control de integridad.");
        }
        try (var r = st.executeQuery("PRAGMA foreign_key_check")) {
            if (r.next()) throw new SQLException("Hay registros con referencias incompletas.");
        }
    }

    static List<String> campos(String tabla) { return List.of(CAMPOS.get(tabla).split(" ")); }

    static Set<String> columnas(Statement st,String tabla) throws SQLException {
        var nombres = new HashSet<String>();
        try (var r = st.executeQuery("PRAGMA table_xinfo(" + tabla + ")")) {
            while (r.next()) nombres.add(r.getString("name"));
        }
        return nombres;
    }

    static void esquema(Statement st, boolean prueba, boolean antiguo) throws SQLException {
        esquema(st, prueba ? Entorno.CASA : Entorno.NORMAL, antiguo);
    }

    public enum Entorno { NORMAL, CASA, DEMO_WEB }

    /** Admite los mismos campos históricos y advertencias que la recuperación. */
    public static void validarActualizacion(Path copia, Entorno entorno) throws Exception {
        archivo(copia);
        try (var db = abrir(copia, true); var st = db.createStatement()) {
            esquema(st, entorno, true);
            verificar(st);
            ValidadorRecuperacion.validar(st);
        }
    }

    private static void esquema(Statement st, Entorno entorno, boolean antiguo) throws SQLException {
        st.execute("PRAGMA trusted_schema=OFF");
        Set<String> tablas = new HashSet<>();
        try (var r = st.executeQuery("SELECT name,type,sql FROM sqlite_master WHERE type IN ('table','view','trigger')")) {
            while (r.next()) {
                String n=r.getString(1);
                if ("trigger".equals(r.getString(2)) && n.equals("guardar_nombre_servicio")) continue;
                if (!"table".equals(r.getString(2)) || r.getString(3).toUpperCase(Locale.ROOT).contains("VIRTUAL TABLE"))
                    throw new SQLException("Hay objetos no compatibles con esta versión.");
                if (!n.startsWith("sqlite_")) tablas.add(n);
            }
        }
        boolean prueba = entorno != Entorno.NORMAL;
        if (tablas.remove("prueba_internet") != prueba)
            throw new SQLException("No se pueden mezclar los datos del negocio y los de prueba.");
        if (prueba) try (var r=st.executeQuery("SELECT id FROM prueba_internet")) {
            String marca = entorno == Entorno.CASA ? "ensayo-casa" : "demo-04";
            if (!r.next() || !marca.equals(r.getString(1)) || r.next())
                throw new SQLException("La copia no corresponde a esta instalación de prueba.");
        }
        if (!tablas.equals(Set.copyOf(TABLAS))) throw new SQLException("Las tablas no corresponden a esta versión.");
        for (String tabla:TABLAS) {
            var columnas=columnas(st,tabla);
            for (String c:campos(tabla)) {
                if (columnas.remove(c)) continue;
                if (antiguo && OPCIONALES.contains(tabla+"."+c)) continue;
                if (antiguo && c.equals("nombre_empresa") && columnas.remove("nombre_cliente")) continue;
                throw new SQLException("La tabla " + tabla + " no es compatible.");
            }
            if (!columnas.isEmpty()) throw new SQLException("La copia tiene datos que esta versión no puede recuperar.");
        }
    }

    static GestorRespaldos.Totales totales(Statement st) throws SQLException {
        try (var r=st.executeQuery("""
                SELECT (SELECT count(*) FROM clientes), (SELECT count(*) FROM ventas),
                       (SELECT count(*) FROM pagos_cuenta_corriente), (SELECT count(*) FROM servicios)
                """)) {
            r.next();
            return new GestorRespaldos.Totales(r.getInt(1),r.getInt(2),r.getInt(3),r.getInt(4));
        }
    }

    static GestorRespaldos.Totales comprobar(Path archivo,boolean prueba) throws Exception {
        archivo(archivo);
        try (var c=abrir(archivo,true); var st=c.createStatement()) {
            esquema(st,prueba,true);
            verificar(st);
            return totales(st);
        }
    }

    static String validarParaRecuperar(Path archivo) throws SQLException {
        try (var db = abrir(archivo, true); var st = db.createStatement()) {
            st.execute("PRAGMA trusted_schema=OFF");
            return ValidadorRecuperacion.validar(st);
        }
    }
}
