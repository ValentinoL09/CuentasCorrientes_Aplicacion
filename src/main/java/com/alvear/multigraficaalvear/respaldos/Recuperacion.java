package com.alvear.multigraficaalvear.respaldos;

import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static com.alvear.multigraficaalvear.respaldos.Comprobacion.*;
import static com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;

/** Copia los datos a la base abierta usando el esquema de la aplicación. */
final class Recuperacion {
    private Recuperacion() {}
    interface Proteccion { Copia crear() throws Exception; }

    static Copia aplicar(Path activa, Revision revision, boolean prueba, Proteccion antes) throws Exception {
        Path tmp = Files.createTempFile(activa.getParent(),"recuperar-",".tmp");
        try {
            archivo(revision.archivo());
            Files.copy(revision.archivo(),tmp,StandardCopyOption.REPLACE_EXISTING);
            if (!huella(tmp).equals(revision.hash())) throw new IOException("La copia cambió. Volvé a revisarla.");
            if (!comprobar(tmp,prueba).equals(revision.copia()))
                throw new IOException("Los datos de la copia cambiaron.");
            String advertencia = validarParaRecuperar(tmp);
            if (!advertencia.equals(revision.advertencia()))
                throw new IOException("Cambió el diagnóstico. Volvé a revisar la copia.");
            try (var origen=abrir(tmp,true); var destino=abrir(activa,false);
                 var leer=origen.createStatement(); var escribir=destino.createStatement()) {
                leer.execute("PRAGMA trusted_schema=OFF");
                escribir.execute("BEGIN IMMEDIATE");
                try {
                    esquema(escribir,prueba,false);
                    if (!revision.huellaActual().equals(cambios(activa)))
                        throw new IOException("Los datos actuales cambiaron. Revisá la comparación de nuevo.");
                    Copia resguardo=antes.crear();
                    if (!resguardo.totales().equals(revision.actual()))
                        throw new IOException("No se pudo confirmar la copia de seguridad previa.");
                    for (int i=TABLAS.size()-1;i>=0;i--) escribir.executeUpdate("DELETE FROM "+TABLAS.get(i));
                    for (String t:TABLAS) trasladar(leer,destino,t);
                    // Conservar también los identificadores de los registros que ya fueron borrados.
                    try (var seq=destino.prepareStatement("UPDATE sqlite_sequence SET seq=max(seq,?) WHERE name=?");
                         var alta=destino.prepareStatement("INSERT INTO sqlite_sequence(name,seq) VALUES(?,?)");
                         var rs=leer.executeQuery("SELECT name,seq FROM sqlite_sequence")) {
                        while (rs.next()) {
                            String tabla=rs.getString(1);
                            if (!TABLAS.contains(tabla)) continue;
                            long valor=rs.getLong(2);
                            seq.setLong(1,valor); seq.setString(2,tabla);
                            if (seq.executeUpdate()==0) {
                                alta.setString(1,tabla); alta.setLong(2,valor); alta.executeUpdate();
                            }
                        }
                    }
                    verificar(escribir);
                    if (!totales(escribir).equals(revision.copia()))
                        throw new IOException("El recuento no coincide. Se canceló la recuperación.");
                    escribir.execute("COMMIT");
                    return resguardo;
                } catch (Exception ex) {
                    try { escribir.execute("ROLLBACK"); } catch (SQLException fallo) { ex.addSuppressed(fallo); }
                    throw ex;
                }
            }
        } finally {
            try { Files.deleteIfExists(tmp); } catch (IOException e) { tmp.toFile().deleteOnExit(); }
        }
    }

    private static void trasladar(Statement origen,Connection destino,String tabla) throws SQLException {
        var presentes=columnas(origen,tabla);
        var columnas=campos(tabla);
        var consulta=new ArrayList<String>();
        for (String c:columnas) {
            if (presentes.contains(c)) consulta.add(c);
            else if (c.equals("nombre_empresa")) consulta.add("nombre_cliente");
            else if (c.equals("nombre_servicio")) consulta.add("(SELECT nombre FROM servicios WHERE id=servicio_id)");
            else consulta.add("NULL");
        }
        var sql="INSERT INTO "+tabla+"("+String.join(",",columnas)+") VALUES("+
                String.join(",", Collections.nCopies(columnas.size(),"?"))+")";
        try (var datos=origen.executeQuery("SELECT "+String.join(",",consulta)+" FROM "+tabla);
             var guardar=destino.prepareStatement(sql)) {
            int n=0;
            while (datos.next()) {
                for (int i=1;i<=columnas.size();i++) guardar.setObject(i,datos.getObject(i));
                guardar.addBatch();
                if (++n%500==0) guardar.executeBatch();
            }
            if (n%500!=0) guardar.executeBatch();
        }
    }
}
