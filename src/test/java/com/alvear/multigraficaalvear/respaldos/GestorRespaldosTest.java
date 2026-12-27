package com.alvear.multigraficaalvear.respaldos;

import com.alvear.multigraficaalvear.actualizacion.Respaldo;
import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.IOException;
import java.sql.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;

class GestorRespaldosTest {
    @TempDir Path raiz;
    Path archivo, carpeta, usb;
    Connection db;
    GestorRespaldos g;
    private final Instant ahora=Instant.parse("2026-12-25T16:00:00Z");

    private GestorRespaldos aLas(int horas) throws Exception {
        return new GestorRespaldos(raiz,"1.1.0",false,Clock.fixed(ahora.plusSeconds(horas*3600L),ZoneOffset.UTC));
    }

    @BeforeEach void preparar() throws Exception {
        archivo=raiz.resolve("multigrafica.db");
        carpeta=Files.createDirectory(raiz.resolve("Mis copias á"));
        usb=Files.createDirectory(raiz.resolve("USB"));
        db=DriverManager.getConnection("jdbc:sqlite:"+archivo);
        DatabaseInitializer.initializeDatabase(db);
        sql("INSERT INTO clientes(nombre_empresa) VALUES('A')");
        sql("INSERT INTO ventas(cliente_id,fecha,monto_total,monto_recibido) VALUES(1,'2026-12-22',532.75,40.25)");
        sql("INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES(1,40.25,'2026-12-22')");
        sql("INSERT INTO servicios(nombre,precio_sugerido,icono) VALUES('Lona',532.75,'bandera')");
        sql("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,1,532.75)");
        g=aLas(0);
    }

    @AfterEach void cerrar() throws Exception { db.close(); }
    void sql(String q) throws Exception { try (var s=db.createStatement()) { s.execute(q); } }
    String leer(String q) throws Exception {
        try (var s=db.createStatement(); var r=s.executeQuery(q)) { assertTrue(r.next());return r.getString(1); }
    }
    Copia crear() throws Exception { return g.manual(carpeta.resolve("copia.db")); }
    void nuevo() throws Exception { sql("INSERT INTO clientes(nombre_empresa) VALUES('B')"); }

    @Test void alCerrarPeriodicidadYReinicio() throws Exception {
        g.programar(true,false);
        g.programar(false,true);
        assertEquals(1,g.panel().copias().size());
        nuevo();
        aLas(1).programar(false,false);
        assertEquals(1,aLas(1).panel().copias().size());
        aLas(2).programar(false,false);
        assertEquals(2,aLas(2).panel().copias().size());
        nuevo(); aLas(2).programar(false,true);
        assertEquals(3,aLas(2).panel().copias().size());
        nuevo(); aLas(3).programar(true,false);
        assertEquals(4,aLas(3).panel().copias().size());
    }

    @Test void manualSinSobrescribir() throws Exception {
        var c=crear();
        assertEquals(new Totales(1,1,1,1),c.totales());
        assertThrows(IOException.class,this::crear);
        assertThrows(IOException.class,()->g.manual(archivo));
        g.configurar(Frecuencia.MANUAL,7,carpeta,null);
        nuevo();g.programar(true,true);
        assertEquals(1,g.panel().copias().size());
        assertEquals(c,aLas(1).verificarCopia(c.local()));
    }

    @Test void pendriveAusenteOtroDispositivoYReconexion() throws Exception {
        g.configurar(Frecuencia.CIERRE,15,carpeta,usb);
        var fuera=Files.move(usb,raiz.resolve("fuera"));
        var c=crear();
        assertTrue(c.pendiente());
        Files.createDirectory(usb);
        Files.writeString(usb.resolve(".multigrafica-destino"),UUID.randomUUID().toString());
        g=aLas(1);
        g.sincronizar();
        assertFalse(Files.exists(c.usb()));
        assertEquals(1,g.panel().pendientes());
        Files.move(usb,raiz.resolve("otro"));Files.move(fuera,usb);
        g.sincronizar();
        assertEquals(0,g.panel().pendientes());
        assertEquals(-1L,Files.mismatch(c.local(),c.usb()));
    }

    @Test void noReemplazarCopiaExternaNiEliminarPendientes() throws Exception {
        g.configurar(Frecuencia.AMBAS,7,carpeta,usb);
        Files.writeString(usb.resolve("copia.db"),"otro");
        var c=crear();
        assertTrue(c.pendiente());
        assertEquals("otro",Files.readString(c.usb()));
        Files.move(usb,raiz.resolve("fuera"));
        for(int i=0;i<9;i++){nuevo();g.programar(false,true);}
        assertEquals(10,g.panel().pendientes());
    }

    @Test void rotacionSoloAutomaticasPropias() throws Exception {
        g.configurar(Frecuencia.CIERRE,7,carpeta,null);
        var m=crear();
        Path otro=Files.writeString(carpeta.resolve("Multigrafica_Auto_otra.db"),"test");
        Path actualizacion=Respaldo.crear(archivo,raiz.resolve("respaldos"),"1.0.5");
        g.programar(true,false);
        for(int i=0;i<10;i++){nuevo();g.programar(false,true);}
        assertEquals(7L,g.panel().copias().stream().filter(c->c.tipo()==Tipo.AUTOMATICA).count());
        assertEquals(9,g.panel().copias().size());
        assertTrue(Files.exists(m.local())&&Files.exists(otro)&&Files.exists(actualizacion));
    }

    @Test void recuperacionConResguardoYVueltaAtras() throws Exception {
        var c=crear();nuevo();
        sql("UPDATE servicios SET nombre='Nuevo',icono=NULL");
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=123.75");
        var r=g.revisar(c.local());
        assertEquals(2,r.actual().clientes());
        Copia previa=g.recuperar(r);
        assertEquals(Tipo.PREVIA,previa.tipo());
        assertEquals("1",leer("SELECT count(*) FROM clientes"));
        assertEquals("bandera",leer("SELECT icono FROM servicios"));
        assertEquals("40.25",leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        g.recuperar(g.revisar(previa.local()));
        assertEquals("2",leer("SELECT count(*) FROM clientes"));
        assertEquals("123.75",leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        nuevo();assertEquals("3",leer("SELECT max(id) FROM clientes"));
    }

    @Test void copiaAlteradaTrasLaVistaPrevia() throws Exception {
        var c=crear();nuevo();var r=g.revisar(c.local());
        Files.writeString(c.local(),"incorrecta");
        assertThrows(IOException.class,()->g.recuperar(r));
        assertThrows(IOException.class,()->g.verificarCopia(c.local()));
        assertFalse(g.panel().copias().get(0).error().isBlank());
        assertEquals("2",leer("SELECT count(*) FROM clientes"));
    }

    @Test void sinResguardoNoHayReemplazo() throws Exception {
        var c=crear();nuevo();var r=g.revisar(c.local());
        Files.writeString(raiz.resolve("respaldos/antes-de-recuperar"),"ocupado");
        assertThrows(IOException.class,()->g.recuperar(r));
        assertEquals("2",leer("SELECT count(*) FROM clientes"));
    }

    @Test void datosActualesCambiaron() throws Exception {
        var r=g.revisar(crear().local());
        sql("UPDATE clientes SET nombre_empresa='Modificado'");
        assertThrows(IOException.class,()->g.recuperar(r));
        assertEquals("Modificado",leer("SELECT nombre_empresa FROM clientes"));
    }

    @Test void pruebaYNegocioSeparados() throws Exception {
        var otra=new GestorRespaldos(raiz,"1.1.0",true);
        var c=crear();
        assertThrows(SQLException.class,()->otra.importar(c.local()));
        sql("CREATE TABLE prueba_internet(id TEXT PRIMARY KEY)");
        sql("INSERT INTO prueba_internet VALUES('ensayo-casa')");
        assertThrows(SQLException.class,()->g.revisar(c.local()));
        assertThrows(IOException.class,()->g.importar(archivo));
    }

    @Test void fallaDuranteLaTransaccionNoDejaDatosParciales() throws Exception {
        var c=crear();
        sql("DELETE FROM pagos_cuenta_corriente");
        sql("INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES(1,333,'2026-12-23')");
        sql("CREATE UNIQUE INDEX control ON clientes(nombre_empresa)");
        Path original=Files.copy(c.local(),carpeta.resolve("otra.db"));
        try(var otro=DriverManager.getConnection("jdbc:sqlite:"+original);var st=otro.createStatement()) {
            st.execute("INSERT INTO clientes(nombre_empresa) VALUES('A')");
        }
        var importada=g.importar(original);
        var revision=g.revisar(importada.local());
        assertThrows(SQLException.class,()->g.recuperar(revision));
        assertEquals("1",leer("SELECT count(*) FROM clientes"));
        assertEquals("333.0",leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        assertEquals("bandera",leer("SELECT icono FROM servicios"));
    }

    @Test void copiaAnteriorConservaPagosConWal() throws Exception {
        sql("PRAGMA journal_mode=WAL");
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=120.75");
        Path anterior=Respaldo.crear(archivo,carpeta,"1.0.2");
        try(var copia=DriverManager.getConnection("jdbc:sqlite:"+anterior);var st=copia.createStatement()) {
            st.execute("DROP TRIGGER IF EXISTS guardar_nombre_servicio");
            st.execute("ALTER TABLE detalle_ventas DROP COLUMN nombre_servicio");
            st.execute("ALTER TABLE servicios DROP COLUMN icono");
        }
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=202");
        var importada=g.importar(anterior);
        g.recuperar(g.revisar(importada.local()));
        assertEquals("120.75",leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        assertEquals("Lona",leer("SELECT nombre_servicio FROM detalle_ventas"));
    }

    @Test void desconectarLaCarpetaLocalUsaLaDeEmergencia() throws Exception {
        g.configurar(Frecuencia.AMBAS,7,carpeta,null);
        Files.move(carpeta,raiz.resolve("fuera"));
        g.programar(true,false);
        var p=g.panel();
        assertFalse(p.aviso().isEmpty());
        assertTrue(p.copias().get(0).local().startsWith(raiz.resolve("respaldos/automaticas")));
        assertFalse(Files.exists(carpeta));
        g.configurar(Frecuencia.CIERRE,7,p.copias().get(0).local().getParent(),null);
        assertTrue(g.panel().aviso().isEmpty());
    }

    @Test void cambioDeLetraConservaLasPendientes() throws Exception {
        g.configurar(Frecuencia.AMBAS,7,carpeta,usb);
        Path nueva=Files.move(usb,raiz.resolve("otra letra"));
        var c=crear();
        Files.createDirectory(usb);
        g.configurar(Frecuencia.CIERRE,7,carpeta,usb);
        assertFalse(Files.exists(c.usb()));
        assertFalse(g.panel().conectado());
        g.configurar(Frecuencia.CIERRE,7,carpeta,nueva);
        assertTrue(g.panel().conectado());
        assertEquals(0,g.panel().pendientes());
        assertEquals(-1L,Files.mismatch(c.local(),nueva.resolve("copia.db")));
    }

    @Test void historialDeCopiaMovidaYVerificacionAlVolver() throws Exception {
        var c=crear();
        var otra=Files.move(c.local(),carpeta.resolve("otra.db"));
        assertFalse(g.consultar().copias().get(0).error().isEmpty());
        Files.move(otra,c.local());
        assertEquals(c,g.verificarCopia(c.local()));
    }

    @Test void trasladoDelProgramaNoEnviaNiBorraDesdeElOriginal() throws Exception {
        g.configurar(Frecuencia.AMBAS,7,carpeta,usb);
        g.programar(true,false);
        Path copia=g.panel().copias().get(0).local();
        var nueva=Files.createDirectory(raiz.resolve("segunda pc"));
        Files.copy(archivo,nueva.resolve("multigrafica.db"));
        Files.createDirectory(nueva.resolve("respaldos"));
        Files.copy(raiz.resolve("respaldos/registro.properties"),nueva.resolve("respaldos/registro.properties"));
        var otro=new GestorRespaldos(nueva,"1.1.0",false);
        assertNull(otro.panel().opciones().usb());
        assertTrue(otro.panel().opciones().carpeta().startsWith(nueva));
        assertTrue(otro.panel().copias().isEmpty());
        otro.programar(true,false);
        assertTrue(otro.panel().copias().get(0).local().startsWith(nueva));
        assertTrue(Files.isRegularFile(copia));
    }

    @Test void sinCambiosNoRepiteCadaRevision() throws Exception {
        g.programar(true,false);
        aLas(2).programar(false,false);
        assertEquals(1,aLas(2).panel().copias().size());
        nuevo();
        aLas(3).programar(false,false);
        assertEquals(1,aLas(3).panel().copias().size());
        aLas(4).programar(false,false);
        assertEquals(2,aLas(4).panel().copias().size());
    }
}
