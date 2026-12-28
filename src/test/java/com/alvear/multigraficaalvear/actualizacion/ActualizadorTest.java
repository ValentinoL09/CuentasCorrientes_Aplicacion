package com.alvear.multigraficaalvear.actualizacion;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.charset.StandardCharsets;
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
        byte[] texto = ("formato=Multigrafica-Windows-1\ncanal=demo\nesquema=1\nversion="+version
                +"\nbytes="+Files.size(archivo)+"\nsha256="+Publicacion.sha256(archivo)
                +"\ntitulo.1=Prueba\n").getBytes(StandardCharsets.UTF_8);
        Signature f = Signature.getInstance("Ed25519");
        f.initSign(par.getPrivate());
        f.update(texto);
        var contenido = new ByteArrayOutputStream();
        contenido.write(f.sign());
        contenido.write(texto);
        return contenido.toByteArray();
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
            st.execute("INSERT INTO ventas(cliente_id,monto_total,monto_recibido) VALUES (1,10000,2000)");
            st.execute("INSERT INTO pagos_cuenta_corriente(venta_id,monto_pagado) VALUES (1,3500)");
            var o=servicio.buscar().orElseThrow();
            var avance=new ArrayList<Integer>();
            Path copia=servicio.preparar(o,avance::add);
            assertEquals(100,avance.get(avance.size()-1));
            assertTrue(Files.isRegularFile(copia));
            assertEquals("1.0.0",leer(raiz.resolve(ACTUAL),canal).version());
            assertEquals(o.datos(),leer(raiz.resolve(PENDIENTE),canal));
            for (Path archivo : List.of(copia,base)) {
                try(var leer=DriverManager.getConnection("jdbc:sqlite:"+archivo);var s=leer.createStatement();
                    var r=s.executeQuery("SELECT nombre_empresa, monto_total-monto_recibido-monto_pagado FROM clientes c JOIN ventas v ON c.id=v.cliente_id JOIN pagos_cuenta_corriente p ON v.id=p.venta_id")) {
                    assertTrue(r.next()); assertEquals("Gráfica del Sur",r.getString(1)); assertEquals(4500,r.getInt(2));
                }
            }
            assertNotEquals(copia,Respaldo.crear(base,servicio.respaldos(),"1.0.0"));
        }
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
