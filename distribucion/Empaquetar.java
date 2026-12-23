import com.alvear.multigraficaalvear.actualizacion.Publicacion;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.jar.*;
import java.util.zip.*;

/**
 * Herramienta de distribución. Ejecutar con Java 17 o posterior y target/classes en el classpath.
 * La clave de la prueba local es efímera. Para producción se usa un PKCS12 externo.
 */
public class Empaquetar {
    private static final String PAQUETE = "com/alvear/multigraficaalvear/actualizacion/";
    private static final String CONFIG = PAQUETE + "canal.properties";

    public static void main(String[] args) throws Exception {
        if (args.length != 4 && args.length != 7)
            throw new IllegalArgumentException("demo o internet jarInicial jarNuevo destino | estable jar version novedades.prefs destino almacen.p12 alias");
        boolean web = "internet".equals(args[0]);
        boolean demo = "demo".equals(args[0]) || web;
        if (!(demo && args.length == 4 || "estable".equals(args[0]) && args.length == 7))
            throw new IllegalArgumentException("Revisá el canal y los argumentos.");
        KeyPair claves = demo ? KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
                : clavesExternas(Path.of(args[5]), args[6]);
        String version = demo ? "1.0.0" : args[2];
        Publicacion.validarVersion(version);
        Path destino = Files.createDirectory(Path.of(args[demo ? 3 : 4]));
        Path original = Path.of(args[1]);
        Properties notas = new Properties();
        if (web) {
            notas.setProperty("titulo.1", "Descarga desde GitHub");
            notas.setProperty("detalle.1", "Pasá de 1.0.0 a 1.0.1 sin volver a bajar el ZIP.");
            notas.setProperty("titulo.2", "Verificación de la descarga");
            notas.setProperty("detalle.2", "Se comprueban la firma y el contenido del paquete.");
            notas.setProperty("titulo.3", "Tus datos de prueba");
            notas.setProperty("detalle.3", "Al reiniciar, revisá tu venta y el saldo en el menú.");
        } else if (demo) {
            notas.setProperty("titulo.1", "Cambio de versión");
            notas.setProperty("detalle.1", "Pasá de 1.0.0 a 1.0.1 con un paquete local.");
            notas.setProperty("titulo.2", "Copia de seguridad");
            notas.setProperty("detalle.2", "Se verifica el respaldo antes de instalar.");
            notas.setProperty("titulo.3", "Reinicio del programa");
            notas.setProperty("detalle.3", "Al volver, revisá tu venta de prueba en el historial.");
        } else {
            try (var reader = Files.newBufferedReader(Path.of(args[3]))) { notas.load(reader); }
        }
        Path programa = Files.createDirectory(destino.resolve("programa"));
        var canal = new Publicacion.Canal(args[0], version, claves.getPublic());
        empaquetar(original, destino.resolve("Multigrafica.jar"), canal, true);
        preparar(original, programa, "actual.mg", canal, claves, notas);
        if (demo) {
            preparar(Path.of(args[2]), Files.createDirectory(destino.resolve(web ? "publicar" : "prueba")), "actualizacion.mg",
                    new Publicacion.Canal(args[0], "1.0.1", claves.getPublic()), claves, notas);
        }
        Files.writeString(destino.resolve("Iniciar.cmd"), String.join("\r\n",
                "@echo off","setlocal","pushd \"%~dp0\" || exit /b 1","java -jar \"Multigrafica.jar\"",
                "if errorlevel 1 (","    echo Revise el mensaje anterior y compruebe que usa Java 17 o posterior de 64 bits.",
                "    pause",")","popd","endlocal",""),StandardCharsets.US_ASCII);
        if (web) {
            Files.createFile(programa.resolve("inicializar-demo"));
            crearZip(destino);
        }
        if (!demo) {
            Path entrega = Files.createDirectory(destino.resolve("publicar"));
            String nombre = Publicacion.archivo(version);
            Files.copy(programa.resolve(nombre), entrega.resolve(nombre));
            Files.copy(programa.resolve("actual.mg"), entrega.resolve("actualizacion.mg"));
            System.out.println("Para el tag v" + version + " usar exclusivamente los dos archivos de publicar.");
        }
    }

    // Solo se incluyen estos archivos. Las bases, las claves y el JAR de destino no viajan en el ZIP.
    static void crearZip(Path destino) throws IOException {
        String nombre = "Multigrafica-Demo-04-Windows";
        try (var zip = new ZipOutputStream(Files.newOutputStream(
                destino.resolve("publicar").resolve(nombre + ".zip"), StandardOpenOption.CREATE_NEW))) {
            for (String f : List.of("Iniciar.cmd", "Multigrafica.jar", "programa/actual.mg",
                    "programa/inicializar-demo", "programa/Multigrafica-1.0.0.jar")) {
                zip.putNextEntry(new ZipEntry(nombre + "/" + f));
                Files.copy(destino.resolve(f), zip);
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry(nombre + "/LEEME.txt"));
            zip.write(0xef); zip.write(0xbb); zip.write(0xbf);
            zip.write(String.join("\r\n",
                    "MULTIGRÁFICA ALVEAR · Prueba por Internet para Windows",
                    "",
                    "1. Extraé todo en una carpeta nueva. No copies ninguna base de trabajo.",
                    "2. Ejecutá Iniciar.cmd con Java 17 o posterior de 64 bits y conexión a Internet.",
                    "3. Se crean dos clientes y dos servicios de ejemplo en esta PC. El saldo inicial es $0.",
                    "4. Registrá una venta a Taller Sur de una unidad de Etiquetas por $32.500. Ingresá 12000 como monto recibido.",
                    "5. Verificá el saldo de $20.500. En el menú elegí Nueva versión y luego Actualizar y reiniciar.",
                    "6. Confirmá la versión 1.0.1, el respaldo y el mismo saldo. Volvé a abrir el programa.",
                    "",
                    "Si la conexión falla, abrí Actualizaciones y volvé a buscar. La demo solo usa la publicación "
                            + Publicacion.TAG_PRUEBA + ". No la uses con datos reales.",
                    "").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    static KeyPair clavesExternas(Path almacen, String alias) throws Exception {
        if (System.console() == null) throw new IOException("Usá una consola interactiva.");
        char[] password = System.console().readPassword("Contraseña del almacén PKCS12: ");
        try (var in = Files.newInputStream(almacen)) {
            var ks = KeyStore.getInstance("PKCS12");
            ks.load(in, password);
            return new KeyPair(ks.getCertificate(alias).getPublicKey(), (PrivateKey)ks.getKey(alias,password));
        } finally {
            if (password != null) Arrays.fill(password, '\0');
        }
    }

    static void preparar(Path origen, Path carpeta, String ficha, Publicacion.Canal canal,
                         KeyPair claves, Properties notas) throws Exception {
        var binario = carpeta.resolve(Publicacion.archivo(canal.version()));
        empaquetar(origen, binario, canal, false);
        var p = new Properties();
        for (int i=1;i<=3;i++) {
            for (String campo : List.of("titulo.","detalle."))
                p.setProperty(campo+i, notas.getProperty(campo+i,""));
        }
        p.setProperty("formato", "Multigrafica-Windows-1");
        p.setProperty("canal", canal.tipo());
        p.setProperty("esquema", "1");
        p.setProperty("version", canal.version());
        p.setProperty("bytes", String.valueOf(Files.size(binario)));
        p.setProperty("sha256", Publicacion.sha256(binario));
        var texto = new StringWriter();
        p.store(texto,null);
        byte[] contenido = texto.toString().getBytes(StandardCharsets.UTF_8);
        var firma = Signature.getInstance("Ed25519");
        firma.initSign(claves.getPrivate());
        firma.update(contenido);
        var sobre = new ByteArrayOutputStream();
        sobre.write(firma.sign());
        sobre.write(contenido);
        byte[] datos = sobre.toByteArray();
        Publicacion.validar(datos,canal).comprobar(binario);
        Files.write(carpeta.resolve(ficha),datos,StandardOpenOption.CREATE_NEW);
    }

    static void empaquetar(Path origen, Path destino, Publicacion.Canal canal, boolean inicio) throws Exception {
        Manifest m = new Manifest();
        m.getMainAttributes().putValue("Manifest-Version","1.0");
        m.getMainAttributes().putValue("Main-Class", inicio ? "com.alvear.multigraficaalvear.actualizacion.Iniciador"
                : "com.alvear.multigraficaalvear.Launcher");
        m.getMainAttributes().putValue("Implementation-Version",canal.version());
        try (var jar = new JarFile(origen.toFile());
             var out = new JarOutputStream(Files.newOutputStream(destino,StandardOpenOption.CREATE_NEW),m)) {
            if (jar.getEntry(PAQUETE+"Iniciador.class") == null || jar.getEntry("org/sqlite/JDBC.class") == null
                    || jar.getEntry("javafx/application/Application.class") == null || jar.getEntry("glass.dll") == null)
                throw new IOException("Falta el programa o sus bibliotecas de Windows.");
            for (var it = jar.entries(); it.hasMoreElements();) {
                var e = it.nextElement();
                String n = e.getName();
                if (e.isDirectory() || n.equalsIgnoreCase("META-INF/MANIFEST.MF") || n.equals(CONFIG)) continue;
                if (inicio && !(n.startsWith(PAQUETE+"Publicacion") || n.equals(PAQUETE+"Iniciador.class"))) continue;
                if (n.toLowerCase(Locale.ROOT).matches(".*\\.(db|key|p12|pfx|pem|jks|sqlite|sqlite3)$"))
                    throw new IOException("Recurso privado inesperado en el JAR.");
                out.putNextEntry(new ZipEntry(n));
                try (var in = jar.getInputStream(e)) { in.transferTo(out); }
                out.closeEntry();
            }
            out.putNextEntry(new ZipEntry(CONFIG));
            var p = new Properties();
            p.setProperty("version",canal.version());
            p.setProperty("canal",canal.tipo());
            p.setProperty("clave",Base64.getEncoder().encodeToString(canal.clave().getEncoded()));
            p.store(out,null);
            out.closeEntry();
        }
    }
}
