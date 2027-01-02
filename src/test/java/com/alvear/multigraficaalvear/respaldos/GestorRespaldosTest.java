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
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
import static com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;

class GestorRespaldosTest {
    @Test void conservaTipoHistoricoYVinculoAlRecuperar() throws Exception {
        sql("INSERT INTO tipos_venta(id,nombre) VALUES(42,'Mostrador')");
        sql("UPDATE ventas SET tipo_venta_id=42 WHERE id=1");
        var respaldo = crear();
        sql("UPDATE ventas SET tipo_venta_id=NULL");
        sql("DELETE FROM tipos_venta");
        var anterior = g.recuperar(g.revisar(respaldo.local()));
        assertEquals("Mostrador", leer("SELECT t.nombre FROM ventas v JOIN tipos_venta t ON t.id=v.tipo_venta_id WHERE v.id=1"));
        assertEquals("42", leer("SELECT tipo_venta_id FROM ventas WHERE id=1"));
        g.recuperar(g.revisar(anterior.local()));
        assertNull(leer("SELECT tipo_venta_id FROM ventas WHERE id=1"));
        assertEquals("0", leer("SELECT count(*) FROM tipos_venta"));
    }

    @Test void bloqueaUnaDiferenciaInclusoSiElPrecioTieneTresDecimales() throws Exception {
        rechazaCopia(candidata("UPDATE detalle_ventas SET cantidad=2,precio_unitario=50.125",
                "UPDATE ventas SET monto_total=100.27"),"venta #1");
    }

    @Test void redondeoPorRenglonOAlFinal() throws Exception {
        var c=candidata("UPDATE detalle_ventas SET cantidad=3,precio_unitario=25.125",
                "INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,3,25.125)",
                "UPDATE ventas SET monto_total=150.76");
        assertEquals("",g.revisar(c.local()).advertencia());
        g.recuperar(g.revisar(c.local()));
        sql("UPDATE ventas SET monto_total=150.75");
        assertEquals("",g.revisar(crear().local()).advertencia());
    }

    @Test void noSePuedeOmitirElAvisoEnLaRevision() throws Exception {
        var c=candidata("DELETE FROM detalle_ventas",
                "INSERT INTO ventas(fecha,monto_total) VALUES('2025-01-02',20)");
        var r=g.revisar(c.local());
        assertTrue(r.advertencia().contains("2 ventas"));
        var omitida=new Revision(r.archivo(),r.hash(),r.huellaActual(),r.actual(),r.copia(),"");
        byte[] antes=Files.readAllBytes(archivo);
        assertThrows(IOException.class,()->g.recuperar(omitida));
        assertArrayEquals(antes,Files.readAllBytes(archivo));
    }

    @Test void totalIncoherenteNoDesplazaLaAutomaticaApta() throws Exception {
        g.configurar(Frecuencia.CIERRE,7,carpeta,null);
        g.programar(false,true);
        Path anterior=g.panel().protegida();
        sql("UPDATE detalle_ventas SET cantidad=2");
        for(int i=0;i<8;i++) { nuevo(); g.programar(false,true); }
        var panel=aLas(10).consultar();
        assertTrue(panel.bloqueada(panel.copias().get(0)));
        assertEquals(anterior,panel.protegida());
        assertTrue(Files.exists(anterior));
    }

    @Test void rechazaDiferenciaDeUnCentavoSinRedondeo() throws Exception {
        rechazaCopia(candidata("UPDATE ventas SET monto_total=532.76"), "venta #1", "532,76", "532,75");
    }

    @Test void noUsaPrecioActualParaReconstruirUnaVenta() throws Exception {
        var c = candidata("UPDATE servicios SET precio_sugerido=900");
        g.recuperar(g.revisar(c.local()));
        assertEquals("532.75",leer("SELECT precio_unitario FROM detalle_ventas"));
    }

    @Test void recalculaTodosLosRenglonesYAdmiteRedondeoHistorico() throws Exception {
        var c = candidata("UPDATE detalle_ventas SET cantidad=2,precio_unitario=50.125",
                "INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,1,1)",
                "UPDATE ventas SET monto_total=101.26");
        g.recuperar(g.revisar(c.local()));
        assertEquals("101.26",leer("SELECT monto_total FROM ventas"));
        assertEquals("50.125",leer("SELECT precio_unitario FROM detalle_ventas WHERE id=1"));
    }

    @Test void rechazaCantidadQueDesbordaElSubtotal() throws Exception {
        rechazaCopia(candidata("UPDATE detalle_ventas SET cantidad=2147483647,precio_unitario=9999999999999"),
                "venta #1");
    }

    @TestFactory Stream<DynamicTest> referenciasEnEsquemaAntiguo() {
        return Stream.of(
                List.of("ventas","cliente_id=999","venta #1","cliente #999"),
                List.of("ventas","tipo_venta_id=999","venta #1","tipo de venta #999"),
                List.of("detalle_ventas","venta_id=999","detalle #1","venta #999"),
                List.of("detalle_ventas","servicio_id=999","detalle #1","servicio #999"),
                List.of("detalle_ventas","servicio_id=NULL","detalle #1","servicio"),
                List.of("detalle_ventas","venta_id=NULL","detalle #1","venta")
        ).map(datos -> DynamicTest.dynamicTest(datos.get(1), () -> {
            String tabla=datos.get(0);
            var c=candidata("PRAGMA foreign_keys=OFF","CREATE TABLE antigua AS SELECT * FROM "+tabla,
                    "DROP TABLE "+tabla, "ALTER TABLE antigua RENAME TO "+tabla,
                    "CREATE UNIQUE INDEX id_historico ON "+tabla+"(id)",
                    "UPDATE "+tabla+" SET "+datos.get(1));
            rechazaCopia(c,datos.get(2),datos.get(3));
        }));
    }

    @Test void ventaSinArticulosNoDesplazaLaCopiaCompleta() throws Exception {
        g.configurar(Frecuencia.CIERRE,7,carpeta,null);
        g.programar(false,true);
        var protegida = g.panel().protegida();
        sql("DELETE FROM detalle_ventas");
        for(int i=0;i<9;i++) {
            nuevo();
            g.programar(false,true);
        }
        var panel=aLas(12).consultar();
        assertEquals(protegida,panel.protegida());
        assertTrue(Files.exists(protegida));
        assertEquals(8,panel.copias().size());
        assertTrue(panel.aviso().contains("advertencias"));
        var ultima=panel.copias().get(0);
        assertFalse(panel.bloqueada(ultima));
        g.recuperar(g.revisar(ultima.local()));
        assertEquals("0",leer("SELECT count(*) FROM detalle_ventas"));
    }
    @TestFactory Stream<DynamicTest> cantidadesInvalidas() {
        return Stream.of("0", "-1", "1.25", "2147483648", "'texto'", "NULL").map(valor ->
                DynamicTest.dynamicTest("cantidad " + valor, () -> rechazaCopia(candidata(
                        "CREATE TABLE detalles AS SELECT * FROM detalle_ventas",
                        "DROP TABLE detalle_ventas", "ALTER TABLE detalles RENAME TO detalle_ventas",
                        "UPDATE detalle_ventas SET cantidad=" + valor), "cantidad", "detalle #1", "venta #1")));
    }

    @Test void conservaLaUltimaAptaConSiete() throws Exception { comprobarRotacion(7); }
    @Test void conservaLaUltimaAptaConQuince() throws Exception { comprobarRotacion(15); }
    @Test void conservaLaUltimaAptaConTreinta() throws Exception { comprobarRotacion(30); }

    @Test void sinAutomaticaAptaSuspendeLaLimpiezaYLoInforma() throws Exception {
        g.configurar(Frecuencia.CIERRE,7,carpeta,null);
        sql("UPDATE detalle_ventas SET cantidad=-1");
        for (int i=0;i<9;i++) {
            nuevo();
            g.programar(false,true);
        }
        var historial = aLas(10).consultar();
        assertEquals(9,historial.copias().size());
        assertNull(historial.protegida());
        assertTrue(historial.aviso().contains("No hay una automática apta"));
        assertTrue(historial.copias().stream().allMatch(historial::bloqueada));
    }

    private void comprobarRotacion(int limite) throws Exception {
        g.configurar(Frecuencia.CIERRE,limite,carpeta,null);
        g.programar(false,true);
        var sana=g.panel().copias().get(0);
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=80");
        for(int i=1;i<=limite+2;i++) {
            nuevo();
            g=aLas(i);
            g.programar(false,true);
        }
        assertTrue(Files.exists(sana.local()));
        assertEquals(limite+1,g.panel().copias().size());
        assertEquals(sana.local(),g.panel().protegida());
        assertTrue(g.panel().aviso().contains("recuperación"));
        g.recuperar(g.revisar(sana.local()));
        assertEquals("40.25",leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        nuevo();
        g.programar(false,true);
        assertFalse(Files.exists(sana.local()));
        assertEquals(limite,g.panel().copias().stream().filter(c->c.tipo()==Tipo.AUTOMATICA).count());
        assertTrue(g.panel().aviso().isEmpty());
    }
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
        sql("UPDATE ventas SET monto_recibido=123.75");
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
        sql("UPDATE ventas SET monto_recibido=120.75");
        Path anterior=Respaldo.crear(archivo,carpeta,"1.0.2");
        try(var copia=DriverManager.getConnection("jdbc:sqlite:"+anterior);var st=copia.createStatement()) {
            st.execute("DROP TRIGGER IF EXISTS guardar_nombre_servicio");
            st.execute("ALTER TABLE detalle_ventas DROP COLUMN nombre_servicio");
            st.execute("ALTER TABLE servicios DROP COLUMN icono");
        }
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=202");
        sql("UPDATE ventas SET monto_recibido=202");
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

    private Copia candidata(String... cambios) throws Exception {
        Path origen = Respaldo.crear(archivo, carpeta, "1.1.0");
        try (var copia = DriverManager.getConnection("jdbc:sqlite:" + origen);
             var st = copia.createStatement()) {
            for (String cambio : cambios) st.executeUpdate(cambio);
        }
        return g.importar(origen);
    }

    private void rechazaCopia(Copia copia, String... motivos) throws Exception {
        // La base activa tiene datos distintos. La comparación binaria incluye IDs,
        // movimientos, secuencias y auditoría en esta base temporal sin WAL.
        nuevo();
        sql("INSERT INTO auditoria(tabla_afectada,registro_id,tipo_operacion) VALUES('ventas',1,'ALTA')");
        byte[] activa = Files.readAllBytes(archivo);
        byte[] origen = Files.readAllBytes(copia.local());

        var error = assertThrows(SQLException.class, () -> g.revisar(copia.local()));
        for (String motivo : motivos) assertTrue(error.getMessage().contains(motivo), error::getMessage);

        // Simular una revisión ya confirmada, con huellas y recuentos correctos,
        // para exigir el mismo control sobre el temporal que se va a trasladar.
        Revision actual = g.revisar(g.manual(carpeta.resolve("actual-" + UUID.randomUUID())).local());
        var revision = new Revision(copia.local(), copia.hash(), actual.huellaActual(), actual.actual(), copia.totales(), "");
        var definitivo = assertThrows(SQLException.class, () -> g.recuperar(revision));
        assertEquals(error.getMessage(), definitivo.getMessage());
        assertArrayEquals(activa, Files.readAllBytes(archivo));
        assertArrayEquals(origen, Files.readAllBytes(copia.local()));
        assertTrue(g.panel().copias().stream().noneMatch(c -> c.tipo() == Tipo.PREVIA));
        assertTrue(g.verificarCopia(copia.local()).error().isEmpty());
    }

    private Copia pagosExcesivos() throws Exception {
        return candidata("UPDATE ventas SET monto_total=100000, monto_recibido=60000",
                "UPDATE pagos_cuenta_corriente SET monto_pagado=50000",
                "INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES(1,30000,'2026-12-23')");
    }

    @Test void rechazaPagosQueSuperanElRecibidoAntesDeConfirmar() throws Exception {
        rechazaCopia(pagosExcesivos(), "venta #1", "pagos", "60.000");
    }

    @Test void fechaBinariaEnVenta() throws Exception {
        var copia = candidata("UPDATE ventas SET fecha = CAST(fecha AS BLOB)");
        rechazaCopia(copia, "venta #1", "fecha", "texto");
    }

    @Test void fechaBinariaEnPago() throws Exception {
        var copia = candidata("UPDATE pagos_cuenta_corriente SET fecha = CAST(fecha AS BLOB)");
        rechazaCopia(copia, "venta #1", "pago #1", "fecha", "texto");
    }

    @Test void fechaImposibleEnVentaSinPagos() throws Exception {
        rechazaCopia(candidata("INSERT INTO ventas(fecha,monto_total,monto_recibido) VALUES('2026-02-30',10,0)"),
                "venta #2", "fecha", "2026-02-30");
    }

    @Test void fechaImposibleEnPago() throws Exception {
        rechazaCopia(candidata("UPDATE pagos_cuenta_corriente SET fecha='2025-02-29'"),
                "venta #1", "pago #1", "fecha", "2025-02-29");
    }

    @Test void fechaAusenteEnVentaOPago() throws Exception {
        for (String valor : List.of("NULL", "''")) {
            rechazaCopia(candidata("UPDATE ventas SET fecha=" + valor), "venta #1", "fecha");
            rechazaCopia(candidata("UPDATE pagos_cuenta_corriente SET fecha=" + valor), "pago #1", "fecha");
        }
    }

    @Test void fechaDePagoAnteriorALaVenta() throws Exception {
        rechazaCopia(candidata("UPDATE pagos_cuenta_corriente SET fecha='2026-12-21'"),
                "venta #1", "pago #1", "anterior");
    }

    @Test void fechaBisiestaValida() throws Exception {
        var copia = candidata("UPDATE ventas SET fecha='2024-02-29'",
                "UPDATE pagos_cuenta_corriente SET fecha='2024-02-29'");
        g.recuperar(g.revisar(copia.local()));
        assertEquals("2024-02-29", leer("SELECT fecha FROM ventas"));
        assertEquals("2024-02-29", leer("SELECT fecha FROM pagos_cuenta_corriente"));
    }

    @Test void conservaNulosHistoricosYCerosNumericos() throws Exception {
        var copia = candidata("UPDATE ventas SET monto_recibido=NULL",
                "UPDATE pagos_cuenta_corriente SET monto_pagado=0",
                "UPDATE servicios SET precio_sugerido=NULL",
                "INSERT INTO ventas(fecha,monto_total,monto_recibido) VALUES('2025-01-01',0,0)");
        g.recuperar(g.revisar(copia.local()));
        assertEquals("null", leer("SELECT typeof(monto_recibido) FROM ventas WHERE id=1"));
        assertEquals("null", leer("SELECT typeof(precio_sugerido) FROM servicios"));
        assertEquals("0.0", leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        assertEquals("0.0", leer("SELECT monto_recibido FROM ventas WHERE id=2"));
    }

    @Test void resguardaBaseInconsistenteSinRepetirCopiasYPermiteRecuperarUnaSana() throws Exception {
        var sana = crear();
        sql("UPDATE pagos_cuenta_corriente SET monto_pagado=80");
        var manual = g.manual(carpeta.resolve("revisar.db"));
        g.programar(true, false);
        g = aLas(2);
        g.programar(false, false);
        var panel = g.panel();
        assertEquals(1, panel.copias().stream().filter(c -> c.tipo() == Tipo.AUTOMATICA).count());
        assertTrue(panel.aviso().contains("No hay una automática apta"));
        assertThrows(SQLException.class, () -> g.revisar(manual.local()));
        var previa = g.recuperar(g.revisar(sana.local()));
        assertEquals("40.25", leer("SELECT monto_pagado FROM pagos_cuenta_corriente"));
        assertEquals(Tipo.PREVIA, previa.tipo());
        assertThrows(SQLException.class, () -> g.revisar(previa.local()));
        assertTrue(g.verificarCopia(previa.local()).error().isEmpty());
    }

    @TestFactory List<DynamicTest> importesInvalidosAntesDeConvertir() {
        var casos = new ArrayList<DynamicTest>();
        for (String valor : List.of("'texto'", "'12pesos'", "X'3030'", "-0.001", "-1", "1e13", "1e999")) {
            casos.add(importeInvalido("ventas", "monto_total", valor, "venta #1", "total"));
            casos.add(importeInvalido("ventas", "monto_recibido", valor, "venta #1", "recibido"));
            casos.add(importeInvalido("pagos_cuenta_corriente", "monto_pagado", valor, "pago #1", "pagado"));
            casos.add(importeInvalido("detalle_ventas", "precio_unitario", valor, "detalle #1", "precio unitario"));
            casos.add(importeInvalido("servicios", "precio_sugerido", valor, "servicio #1", "precio sugerido"));
        }
        casos.add(importeInvalido("ventas", "monto_total", "NULL", "venta #1", "total"));
        casos.add(importeInvalido("pagos_cuenta_corriente", "monto_pagado", "NULL", "pago #1", "pagado"));
        return casos;
    }

    private DynamicTest importeInvalido(String tabla, String campo, String valor, String registro, String motivo) {
        return DynamicTest.dynamicTest(tabla + "." + campo + " = " + valor, () -> {
            var copia = candidata("UPDATE " + tabla + " SET " + campo + "=" + valor);
            rechazaCopia(copia, registro, motivo, "inválido");
        });
    }

    @Test void precioUnitarioNuloEnEsquemaSinRestriccion() throws Exception {
        var copia = candidata("CREATE TABLE detalles AS SELECT * FROM detalle_ventas",
                "DROP TABLE detalle_ventas", "ALTER TABLE detalles RENAME TO detalle_ventas",
                "UPDATE detalle_ventas SET precio_unitario=NULL");
        rechazaCopia(copia, "detalle #1", "precio unitario");
    }

    @Test void recibidoMayorAlTotalPorUnCentavo() throws Exception {
        rechazaCopia(candidata("UPDATE ventas SET monto_recibido=532.76"),
                "venta #1", "recibido", "total");
    }

    @Test void recibidoNuloNoJustificaPagosPositivos() throws Exception {
        rechazaCopia(candidata("UPDATE ventas SET monto_recibido=NULL"), "venta #1", "pagos", "recibido");
    }

    @Test void pagosEnCentavosQueCoincidenConElTotal() throws Exception {
        var copia = candidata("UPDATE ventas SET monto_total=0.30,monto_recibido=0.30",
                "UPDATE detalle_ventas SET precio_unitario=0.30",
                "UPDATE pagos_cuenta_corriente SET monto_pagado=0.10",
                "INSERT INTO pagos_cuenta_corriente(venta_id,fecha,monto_pagado) VALUES(1,'2026-12-22',0.20)");
        g.recuperar(g.revisar(copia.local()));
        assertEquals("2", leer("SELECT count(*) FROM pagos_cuenta_corriente"));
    }

    @Test void pagoSinVentaAsignada() throws Exception {
        rechazaCopia(candidata("UPDATE pagos_cuenta_corriente SET venta_id=NULL"), "pago #1", "venta");
    }

    private Copia pagoSinRestricciones(String cambio) throws Exception {
        return candidata("CREATE TABLE movimientos AS SELECT * FROM pagos_cuenta_corriente",
                "DROP TABLE pagos_cuenta_corriente",
                "ALTER TABLE movimientos RENAME TO pagos_cuenta_corriente", cambio);
    }

    @Test void pagoSinVentaEnEsquemaSinClaveForanea() throws Exception {
        var copia = pagoSinRestricciones("UPDATE pagos_cuenta_corriente SET venta_id=999");
        rechazaCopia(copia, "pago #1", "venta");
    }

    @Test void pagoSinIdentificadorNoSeConfundeConVentaSinPagos() throws Exception {
        var copia = pagoSinRestricciones("UPDATE pagos_cuenta_corriente SET id=NULL, monto_pagado='texto'");
        rechazaCopia(copia, "venta #1", "pago", "identificador");
    }
}
