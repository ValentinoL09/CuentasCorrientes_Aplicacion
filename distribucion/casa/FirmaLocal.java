import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static java.nio.file.StandardOpenOption.*;

final class FirmaLocal {
    static final String ALIAS = "multigrafica";
    static final String ALMACEN = "multigrafica.p12";
    static final String PUBLICA = "publica.der";

    private FirmaLocal() {}

    static boolean existe(Path carpeta) {
        return Files.isRegularFile(carpeta.resolve(ALMACEN), LinkOption.NOFOLLOW_LINKS);
    }

    static void validar(char[] pass) {
        if (pass.length < 12 || pass.length > 96)
            throw new IllegalArgumentException("Usá entre 12 y 96 caracteres.");
        for (char c : pass)
            if (c < 32 || c > 126) throw new IllegalArgumentException("Usá letras sin tildes ni ñ, números o símbolos del teclado inglés.");
        if (pass[0]==' ' || pass[pass.length-1]==' ')
            throw new IllegalArgumentException("Quitá los espacios al principio y al final.");
    }

    static KeyPair cargar(Path carpeta, char[] pass, boolean nueva) throws Exception {
        validar(pass);
        Files.createDirectories(carpeta);
        Path almacen = carpeta.resolve(ALMACEN), publica = carpeta.resolve(PUBLICA);
        try (var canal = FileChannel.open(carpeta.resolve("firma.lock"),CREATE,WRITE);
             var lock = canal.tryLock()) {
            if (lock==null) throw new IOException("Ya hay una preparación en curso.");
            if (nueva) {
                if (Files.exists(almacen) || Files.exists(publica))
                    throw new IOException("Ya existe una firma o falta su archivo privado. No se reemplazó nada. Revisá tu copia de seguridad.");
                Path temporal = Files.createTempDirectory(carpeta,"crear-");
                Path archivo = temporal.resolve(ALMACEN);
                try {
                    generar(archivo,pass);
                    leer(archivo,pass);
                    Files.move(archivo,almacen);
                } finally {
                    Files.deleteIfExists(archivo);
                    Files.deleteIfExists(temporal);
                }
            }
            KeyPair claves = leer(almacen, pass);
            byte[] der = claves.getPublic().getEncoded();
            if (!Files.exists(publica)) Files.write(publica,der,CREATE_NEW);
            if (!Arrays.equals(der,Files.readAllBytes(publica)))
                throw new IOException("La firma no coincide con la clave pública guardada. Revisá la copia de seguridad.");
            return claves;
        }
    }

    /** Abre una copia local o extraíble en modo de lectura. Nunca genera ni importa claves. */
    static KeyPair paraPublicar(Path archivo, Path carpetaHabitual, char[] pass) throws Exception {
        validar(pass);
        if (!Files.isRegularFile(archivo) || !Files.isReadable(archivo))
            throw new IOException("No se puede abrir el archivo .p12. Buscá tu copia original o reconectá el dispositivo.");
        KeyPair par = leer(archivo, pass);
        byte[] publica = par.getPublic().getEncoded();
        for (Path dir : new LinkedHashSet<>(List.of(carpetaHabitual, archivo.toAbsolutePath().getParent()))) {
            Path referencia = dir.resolve(PUBLICA);
            if (Files.notExists(referencia, LinkOption.NOFOLLOW_LINKS)) continue;
            if (!Files.isRegularFile(referencia) || Files.size(referencia) != publica.length ||
                    !Arrays.equals(publica, Files.readAllBytes(referencia))) {
                throw new IOException("La firma elegida no coincide con publica.der. Seleccioná el archivo .p12 de la instalación original.");
            }
        }
        return par;
    }

    private static KeyPair leer(Path almacen, char[] pass) throws Exception {
        var ks = KeyStore.getInstance("PKCS12");
        try (var entrada = Files.newInputStream(almacen)) {
            ks.load(entrada,pass);
        } catch (IOException e) {
            throw new IOException("Revisá la contraseña de la firma y el archivo multigrafica.p12. No se reemplazó la clave.",e);
        }
        if (!ks.entryInstanceOf(ALIAS, KeyStore.PrivateKeyEntry.class) || ks.getCertificate(ALIAS) == null
                || !(ks.getCertificate(ALIAS).getPublicKey() instanceof java.security.interfaces.EdECPublicKey clave)
                || !"Ed25519".equalsIgnoreCase(clave.getParams().getName()))
            throw new IOException("Este archivo no contiene la firma de Multigráfica. Seleccioná la copia original.");
        return new KeyPair(clave,(PrivateKey)ks.getKey(ALIAS,pass));
    }

    private static void generar(Path ruta, char[] pass) throws Exception {
        String exe = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe":"keytool";
        Path keytool = Path.of(System.getProperty("java.home"),"bin",exe);
        if (!Files.isRegularFile(keytool))
            throw new IOException("Falta keytool. Instalá Temurin JDK 21 de 64 bits y volvé a abrir el asistente.");
        // La contraseña se escribe únicamente en la entrada estándar del proceso hijo.
        Process proceso = new ProcessBuilder(keytool.toString(),"-genkeypair","-alias",ALIAS,
                "-keyalg","Ed25519","-dname","CN=Multigrafica Alvear","-validity","7300",
                "-storetype","PKCS12","-keystore",ruta.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try {
            try (OutputStream out=proceso.getOutputStream()) {
                for (int i=0;i<2;i++) {
                    for (char c : pass) out.write(c);
                    out.write('\n');
                }
            }
            if (!proceso.waitFor(70,TimeUnit.SECONDS) || proceso.exitValue()!=0)
                throw new IOException("No se pudo crear la firma. Comprobá el acceso a la carpeta y que esté instalado el JDK 21.");
        } finally {
            if(proceso.isAlive()) proceso.destroyForcibly();
        }
    }
}
