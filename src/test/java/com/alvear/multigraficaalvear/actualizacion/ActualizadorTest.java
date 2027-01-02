package com.alvear.multigraficaalvear.actualizacion;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.util.jar.*;

import static com.alvear.multigraficaalvear.actualizacion.Publicacion.*;
import static org.junit.jupiter.api.Assertions.*;

class ActualizadorTest {
    @TempDir Path temporal;
    Path raiz, fuente, base, jar, actual, ficha;
    KeyPair par;
    Canal canal;
    Actualizador servicio;

    @BeforeEach void iniciar() throws Exception {
        raiz = Files.createDirectory(temporal.resolve("Gráfica de prueba"));
        fuente = Files.createDirectory(raiz.resolve("prueba"));
        Files.createDirectory(raiz.resolve(CARPETA));
        par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        canal = new Canal("demo","1.0.0",par.getPublic());
        servicio = new Actualizador(raiz,canal);
        base = raiz.resolve("multigrafica.db");
        try (var conn = DriverManager.getConnection("jdbc:sqlite:"+base)) {
            DatabaseInitializer.initializeDatabase(conn);
        }
        actual = raiz.resolve(CARPETA).resolve(archivo("1.0.0"));
        jar = fuente.resolve(archivo("1.0.1"));
        ficha = fuente.resolve("actualizacion.mg");
        Files.writeString(actual, "versión original");
        Files.writeString(jar, "versión nueva");
        firmarTodo();
    }

    private void firmarTodo() throws Exception {
        Files.write(raiz.resolve(ACTUAL), firmar(actual,"1.0.0"));
        Files.write(ficha, firmar(jar,"1.0.1"));
    }

    private byte[] firmar(Path archivo,String version) throws Exception {
        return FichaDemo.firmar(archivo, version, par);
    }

    @Test void comparaNumerosYBloqueaRetrocesos() throws Exception {
        assertTrue(validar(firmar(jar,"1.10.0"),canal).posteriorA("1.9.99"));
        assertFalse(validar(firmar(jar,"1.0.2"),canal).posteriorA("1.1.0"));
        for (String v : List.of("1.0.0","0.9.9")) {
            Files.write(ficha,firmar(jar,v));
            assertTrue(servicio.buscar().isEmpty());
        }
        for (String v : List.of("../../algo","1.0","1.0.01","1.3.2-beta","1.2.3/4","-1.2.3"))
            assertThrows(IllegalArgumentException.class,()->validar(firmar(jar,v),canal));
    }

    @Test void firmaInvalidaClaveExtrañaYCanalAjeno() throws Exception {
        var datos = Files.readAllBytes(ficha);
        assertThrows(IllegalArgumentException.class,()->validar(datos,new Canal("estable","1.0.0",canal.clave())));
        var ajena = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPublic();
        assertThrows(GeneralSecurityException.class,()->validar(datos,new Canal("demo","1.0.0",ajena)));
        datos[datos.length-1]^=1;
        Files.write(ficha,datos);
        assertThrows(GeneralSecurityException.class,servicio::buscar);
        assertFalse(Files.exists(raiz.resolve(PENDIENTE)));
    }

    @Test void descargaAlteradaOIncompletaNoSeActiva() throws Exception {
        var o = servicio.buscar().orElseThrow();
        var bytes = Files.readAllBytes(jar);
        bytes[0]^=1;
        Files.write(jar,bytes);
        assertThrows(SignatureException.class,()->servicio.preparar(o,i->{}));
        Files.writeString(jar,"parcial");
        assertThrows(SignatureException.class,()->servicio.preparar(o,i->{}));
        Files.delete(jar);
        assertThrows(IOException.class,()->servicio.preparar(o,i->{}));
        assertFalse(Files.exists(raiz.resolve(PENDIENTE)));
        assertFalse(Files.exists(servicio.respaldos()));
        assertEquals("versión original",Files.readString(actual));
        try(var archivos=Files.list(raiz.resolve(CARPETA))) {
            assertFalse(archivos.anyMatch(f->f.toString().endsWith(".part")));
        }
    }

    @Test void siFallaLaCopiaNoHayCambio() throws Exception {
        var o = servicio.buscar().orElseThrow();
        Files.writeString(servicio.respaldos(),"ocupado");
        assertThrows(Actualizador.FalloRespaldo.class,()->servicio.preparar(o,i->{}));
        assertFalse(Files.exists(raiz.resolve(PENDIENTE)));
        assertFalse(Files.exists(raiz.resolve(o.datos().destino())));
        assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
    }

    @Test void nuncaGeneraUnaBaseNuevaPorError() throws Exception {
        var o = servicio.buscar().orElseThrow();
        Files.delete(base);
        assertThrows(Actualizador.FalloRespaldo.class,()->servicio.preparar(o,i->{}));
        assertFalse(Files.exists(base));
        Files.writeString(base,"no es SQLite");
        assertThrows(Actualizador.FalloRespaldo.class,()->servicio.preparar(o,i->{}));
        assertEquals("no es SQLite", Files.readString(base));
    }

    @Test void copiaIncluyeWALYSeMantieneElOriginal() throws Exception {
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+base);var st=c.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("INSERT INTO clientes(nombre_empresa) VALUES ('Gráfica del Sur')");
            st.execute("INSERT INTO ventas(cliente_id,monto_total,monto_recibido,fecha) VALUES (1,10000,5500,'2026-12-28')");
            st.execute("INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES (1,3500,'2026-12-29')");
            var o=servicio.buscar().orElseThrow();
            var avance=new ArrayList<Integer>();
            Path copia=servicio.preparar(o,avance::add);
            assertEquals(100,avance.get(avance.size()-1));
            assertTrue(Files.isRegularFile(copia));
            assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
            assertEquals(o.datos(),leer(raiz.resolve(PENDIENTE),canal));
            for (Path archivo : List.of(copia,base)) {
                try(var leer=DriverManager.getConnection("jdbc:sqlite:"+archivo);var s=leer.createStatement();
                    var r=s.executeQuery("SELECT nombre_empresa, monto_total-monto_recibido, monto_pagado FROM clientes c JOIN ventas v ON c.id=v.cliente_id JOIN pagos_cuenta_corriente p ON v.id=p.venta_id")) {
                    assertTrue(r.next()); assertEquals("Gráfica del Sur",r.getString(1)); assertEquals(4500,r.getInt(2)); assertEquals(3500,r.getInt(3));
                }
            }
            assertNotEquals(copia,Respaldo.crear(base,servicio.respaldos(),"1.0.0"));
        }
    }

    private void sql(String... sentencias) throws Exception {
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + base); var st = c.createStatement()) {
            for (String sentencia : sentencias) st.execute(sentencia);
        }
    }

    private void venta() throws Exception {
        sql("INSERT INTO clientes(nombre_empresa) VALUES ('Taller Sur')",
            "INSERT INTO ventas(cliente_id,monto_total,monto_recibido,fecha) VALUES (1,100000,80000,'2026-12-28')",
            "INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado,fecha) VALUES (1,60000,'2026-12-28'),(1,20000,'2026-12-29')");
    }

    @Test void bloqueaPagosExcesivos() throws Exception {
        verificarBloqueo("UPDATE pagos_cuenta_corriente SET monto_pagado=50000 WHERE id=2");
    }

    @Test void bloqueaPagoAnterior() throws Exception {
        verificarBloqueo("UPDATE pagos_cuenta_corriente SET fecha='2026-12-27'");
    }

    @Test void bloqueaClienteInexistente() throws Exception {
        verificarBloqueo("UPDATE ventas SET cliente_id=44");
    }

    @Test void bloqueaCampoAjeno() throws Exception {
        verificarBloqueo("ALTER TABLE clientes ADD COLUMN desconocida TEXT");
    }

    @Test void bloqueaEsquemaIncompleto() throws Exception {
        verificarBloqueo("DROP TABLE auditoria");
    }

    @Test void bloqueaCantidadCero() throws Exception {
        verificarBloqueo("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,0,100000)");
    }

    @Test void bloqueaTotalIncoherente() throws Exception {
        verificarBloqueo("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,1,99999)");
    }

    private void verificarBloqueo(String cambio) throws Exception {
        venta();
        sql("PRAGMA foreign_keys=OFF","INSERT INTO servicios(nombre) VALUES('Lona')", cambio);
        var original = Files.readAllBytes(base);
        var oferta = servicio.buscar().orElseThrow();
        assertThrows(Actualizador.FalloRespaldo.class, () -> servicio.preparar(oferta, i -> {}));
        assertArrayEquals(original, Files.readAllBytes(base));
        assertFalse(Files.exists(raiz.resolve(PENDIENTE)));
        assertFalse(Files.exists(raiz.resolve(oferta.datos().destino())));
        assertEquals("1.0.0", leer(raiz.resolve(ACTUAL), canal).version());
        try (var archivos = Files.list(servicio.respaldos())) {
            assertEquals(0, archivos.count());
        }
    }

    @Test void noConfirmaUnaCandidataSinControlPrevio() throws Exception {
        venta();
        sql("UPDATE ventas SET monto_recibido=1");
        Files.copy(ficha, raiz.resolve(PENDIENTE));
        var nueva = new Actualizador(raiz, new Canal("demo","1.0.1",par.getPublic()));
        var anterior = System.setProperty("mg.inicio","prueba");
        try {
            assertThrows(IOException.class, nueva::confirmarInicio);
            assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
        } finally {
            if (anterior == null) System.clearProperty("mg.inicio");
            else System.setProperty("mg.inicio",anterior);
        }
    }

    private Actualizador candidata() throws Exception {
        Files.copy(ficha, raiz.resolve(PENDIENTE));
        return new Actualizador(raiz, new Canal("demo","1.0.1",par.getPublic()));
    }

    @Test void pruebaDesdeUnaVersionAnteriorBloqueaAntesDeMigrar() throws Exception {
        venta();
        sql("ALTER TABLE servicios DROP COLUMN icono", "UPDATE ventas SET monto_recibido=100");
        var copiaAntigua = Respaldo.crear(base,servicio.respaldos(),"1.0.0");
        var original = Files.readAllBytes(base);
        var nueva = candidata();
        var fallo = assertThrows(Actualizador.FalloRespaldo.class, nueva::protegerInicio);
        assertTrue(Actualizador.detalleRespaldo(fallo).contains("venta #1"));
        assertArrayEquals(original,Files.readAllBytes(base));
        assertTrue(Files.exists(copiaAntigua));
        assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
    }

    @Test void primerInicioProtegeLaBaseAnteriorYPermiteConfirmar() throws Exception {
        venta();
        sql("ALTER TABLE servicios DROP COLUMN icono","DROP TRIGGER guardar_nombre_servicio",
                "ALTER TABLE detalle_ventas DROP COLUMN nombre_servicio");
        var nueva = candidata();
        nueva.protegerInicio();
        Path copia;
        try (var archivos = Files.list(servicio.respaldos())) {
            copia = archivos.findFirst().orElseThrow();
        }
        assertTrue(copia.getFileName().toString().contains("_v1.0.0_"));
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + base)) {
            DatabaseInitializer.initializeDatabase(c);
        }
        var gestor = new com.alvear.multigraficaalvear.respaldos.GestorRespaldos(raiz,"1.0.1",false);
        gestor.importar(copia);
        sql("UPDATE ventas SET monto_total=200000");
        gestor.recuperar(gestor.revisar(copia));
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + base); var st = c.createStatement();
             var r = st.executeQuery("SELECT monto_total-monto_recibido, (SELECT count(*) FROM pagos_cuenta_corriente) FROM ventas")) {
            assertTrue(r.next());
            assertEquals(20000, r.getInt(1));
            assertEquals(2, r.getInt(2));
        }
        var anterior = System.setProperty("mg.inicio","prueba");
        try {
            nueva.confirmarInicio();
            assertEquals("1.0.1",leer(raiz.resolve(ACTUAL),canal).version());
        } finally {
            if (anterior == null) System.clearProperty("mg.inicio");
            else System.setProperty("mg.inicio",anterior);
        }
    }

    @Test void separaCasaDelNegocioAunqueLosImportesSeanValidos() throws Exception {
        venta();
        sql("CREATE TABLE prueba_internet(id TEXT PRIMARY KEY)","INSERT INTO prueba_internet VALUES('ensayo-casa')");
        var oferta = servicio.buscar().orElseThrow();
        assertThrows(Actualizador.FalloRespaldo.class, () -> servicio.preparar(oferta, i -> {}));
        Files.createFile(raiz.resolve(BaseDePrueba.CASA));
        assertTrue(Files.exists(servicio.preparar(oferta, i -> {})));
        sql("UPDATE prueba_internet SET id='demo-04'");
        var nueva = new Actualizador(raiz, new Canal("demo","1.0.1",par.getPublic()));
        assertThrows(Actualizador.FalloRespaldo.class,nueva::protegerInicio);
        com.alvear.multigraficaalvear.respaldos.Comprobacion.validarActualizacion(base,
                com.alvear.multigraficaalvear.respaldos.Comprobacion.Entorno.DEMO_WEB);
    }

    @Test void siNoPuedeCrearLaCopiaDeInicioConservaLaSeleccionAnterior() throws Exception {
        Files.writeString(servicio.respaldos(),"ocupado");
        var nueva = candidata();
        var fallo = assertThrows(Actualizador.FalloRespaldo.class,nueva::protegerInicio);
        assertTrue(Actualizador.detalleRespaldo(fallo).contains("permisos"));
        assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
    }

    private void crearJar(Path destino) throws Exception {
        var m = new Manifest();
        m.getMainAttributes().putValue("Manifest-Version","1.0");
        m.getMainAttributes().putValue("Main-Class",HijoPrueba.class.getName());
        String nombre = HijoPrueba.class.getName().replace('.','/') + ".class";
        try(var out=new JarOutputStream(Files.newOutputStream(destino),m);
            var in=HijoPrueba.class.getResourceAsStream("/"+nombre)) {
            out.putNextEntry(new JarEntry(nombre)); in.transferTo(out); out.closeEntry();
        }
    }

    private void prepararInicio() throws Exception {
        crearJar(actual);
        crearJar(jar);
        firmarTodo();
        servicio.preparar(servicio.buscar().orElseThrow(),i->{});
    }

    @Test void iniciaEnOtroProcesoYConfirmaLaVersion() throws Exception {
        prepararInicio();
        assertEquals(0,Iniciador.ejecutar(raiz,canal));
        assertEquals("1.0.1",leer(raiz.resolve(ACTUAL),canal).version());
        assertEquals("normal prueba ", Files.readString(raiz.resolve("registro")));
        assertTrue(Files.exists(actual));
    }

    @Test void siElNuevoProcesoFallaReabreElAnterior() throws Exception {
        prepararInicio();
        Files.createFile(raiz.resolve("fallar"));
        assertEquals(0,Iniciador.ejecutar(raiz,canal));
        assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
        assertEquals("normal prueba recuperada ",Files.readString(raiz.resolve("registro")));
    }
}

/** Proceso controlado para verificar la selección del JAR sin abrir JavaFX. */
class HijoPrueba {
    public static void main(String[] args) throws Exception {
        String estado = System.getProperty("mg.inicio");
        Files.writeString(Path.of("registro"),estado+" ",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        if ("normal".equals(estado)) System.exit(42);
        if ("prueba".equals(estado)) {
            if (Files.exists(Path.of("fallar"))) System.exit(1);
            Files.move(Path.of("programa/pendiente.mg"),Path.of("programa/actual.mg"),StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
