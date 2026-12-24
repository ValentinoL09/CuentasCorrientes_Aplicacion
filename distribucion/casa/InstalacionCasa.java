import com.alvear.multigraficaalvear.actualizacion.BaseDePrueba;
import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.sql.DriverManager;
import java.sql.SQLException;
import com.alvear.multigraficaalvear.actualizacion.Respaldo;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

final class InstalacionCasa {
    private InstalacionCasa() {}

    static void limpiarTemporal(Path directorio) throws IOException {
        try (var rutas = Files.walk(directorio)) {
            for (Path p : rutas.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }

    static void verificar(Path raiz, Publicacion.Canal canal, boolean nueva) throws Exception {
        Path programa = raiz.resolve("programa");
        if (canal == null || canal.demo()) throw new IOException("Se necesita la distribución para casa.");
        if (!nueva && (!Files.isRegularFile(programa.resolve("ensayo-casa")) ||
                !Files.isRegularFile(raiz.resolve("multigrafica.db"),LinkOption.NOFOLLOW_LINKS)))
            throw new IOException("La carpeta de destino ya existe y no es una prueba válida. No se modificaron sus datos.");
        Properties config=new Properties();
        try (var arranque = new JarFile(raiz.resolve("Multigrafica.jar").toFile());
             var in = arranque.getInputStream(arranque.getJarEntry(
                     "com/alvear/multigraficaalvear/actualizacion/canal.properties"))) {
            config.load(in);
        }
        if (!canal.tipo().equals(config.getProperty("canal")) ||
                !Arrays.equals(canal.clave().getEncoded(),Base64.getDecoder().decode(config.getProperty("clave"))))
            throw new IOException("El iniciador usa otra firma. Se conservó la instalación anterior.");
        var datos=Publicacion.validar(Files.readAllBytes(programa.resolve("actual.mg")),canal);
        if (nueva && !datos.version().equals(canal.version())) throw new IOException("La versión inicial no coincide.");
        datos.comprobar(programa.resolve(Publicacion.archivo(datos.version())));
    }

    static boolean instalar(Path carpeta,Path destino,Publicacion.Canal canal) throws Exception {
        return instalar(carpeta, destino, canal, null);
    }

    static boolean instalar(Path carpeta, Path destino, Publicacion.Canal canal, Path anterior) throws Exception {
        if (Files.exists(destino,LinkOption.NOFOLLOW_LINKS)) {
            verificar(destino,canal,false);
            if (anterior != null) comprobarPrueba(destino);
            return false;
        }
        Path raiz=carpeta.resolve("soporte/aplicacion");
        verificar(raiz,canal,true);
        Files.createDirectories(destino.getParent());
        Path tmp=Files.createTempDirectory(destino.getParent(),"Multigrafica-Preparando-");
        boolean transferido=false;
        try {
            Files.createDirectory(tmp.resolve("programa"));
            for(String nombre:List.of("Multigrafica.jar","programa/actual.mg","programa/"+Publicacion.archivo(canal.version())))
                Files.copy(raiz.resolve(nombre),tmp.resolve(nombre));
            verificar(tmp,canal,true);
            if (anterior == null) BaseDePrueba.crearEnCasa(tmp);
            else copiarPrueba(anterior, tmp);
            Files.writeString(tmp.resolve("Iniciar.cmd"),String.join("\r\n",
                    "@echo off","setlocal","pushd \"%~dp0\" || exit /b 1","java -jar \"Multigrafica.jar\"",
                    "if errorlevel 1 pause","popd","endlocal",""),StandardCharsets.US_ASCII,StandardOpenOption.CREATE_NEW);
            Files.move(tmp,destino);
            transferido=true;
            return true;
        } finally {
            if (!transferido) limpiarTemporal(tmp);
        }
    }

    private static void comprobarPrueba(Path dir) throws IOException {
        var db = dir.resolve("multigrafica.db");
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(dir.resolve("programa/ensayo-casa"), LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(db, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("No se encontró la prueba en casa. Usá el mismo usuario de Windows que instaló la 1.0.0.");
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath().normalize().toUri().toASCIIString() + "?mode=ro");
             var st = conexion.createStatement();
             var r = st.executeQuery("SELECT id FROM prueba_internet")) {
            if (!r.next() || !"ensayo-casa".equals(r.getString(1)) || r.next())
                throw new IOException("La base no corresponde a esta prueba en casa. Se canceló la copia.");
        } catch (SQLException e) {
            throw new IOException("No se pudo verificar la base de la prueba en casa. Se canceló la copia.", e);
        }
    }

    private static void copiarPrueba(Path anterior, Path tmp) throws Exception {
        // No se sustituye ningún archivo de la instalación anterior.
        Path candado = anterior.resolve("programa/inicio.lock");
        if (!Files.isRegularFile(candado, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("No se encontró la prueba inicial. Abrí la 1.0.0 en la PC de prueba, comprobá la venta y cerrala con Salir.");
        String aviso = "Cerrá la primera instalación de Multigráfica con Salir y volvé a intentarlo.";
        try (var canal = FileChannel.open(candado, StandardOpenOption.READ);
             var lock = canal.tryLock(0L, Long.MAX_VALUE, true)) {
            if (lock == null) throw new IOException(aviso);
            comprobarPrueba(anterior);
            var base = anterior.resolve("multigrafica.db");
            Path copia = Respaldo.crear(base, tmp.resolve("respaldo-inicial"), "1.0.0");
            Files.copy(copia, tmp.resolve("multigrafica.db"));
            Files.createFile(tmp.resolve("programa/ensayo-casa"));
            comprobarPrueba(tmp);
        } catch (OverlappingFileLockException e) {
            throw new IOException(aviso, e);
        } catch (SQLException e) {
            throw new IOException("No se pudo verificar el respaldo. Se conservó la instalación original.", e);
        }
    }

    static Path javaGrafico() {
        return Path.of(System.getProperty("java.home"),"bin","javaw.exe");
    }

    static void abrir(Path destino) throws Exception {
        new ProcessBuilder(javaGrafico().toString(),"-jar","Multigrafica.jar")
                .directory(destino.toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }

    // Opcional. La instalación funciona también desde Iniciar.cmd si el escritorio está restringido.
    static boolean atajo(Path destino) {
        return atajo(destino, false);
    }

    static boolean atajo(Path destino, boolean segunda) {
        try {
            Path shell=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe");
            String comando = "$ErrorActionPreference='Stop'; " +
                    "$d=[Environment]::GetFolderPath('DesktopDirectory'); " +
                    "$ruta=Join-Path $d $env:MG_ATAJO; " +
                    "if(Test-Path -LiteralPath $ruta){exit 2}; " +
                    "$w=New-Object -ComObject WScript.Shell; $s=$w.CreateShortcut($ruta); " +
                    "$s.TargetPath=$env:MG_JAVA; $s.WorkingDirectory=$env:MG_DESTINO; " +
                    "$s.Arguments='-jar Multigrafica.jar'; $s.Description='Multigrafica - Prueba en casa'; " +
                    "$s.Save(); if(!(Test-Path -LiteralPath $ruta)){exit 3}";
            var pb = new ProcessBuilder(shell.toString(),"-NoLogo","-NoProfile","-NonInteractive","-Command",comando);
            pb.environment().put("MG_ATAJO",segunda ? "Multigrafica - Casa 2.lnk" : "Multigrafica - Casa.lnk");
            pb.environment().put("MG_DESTINO",destino.toString());
            pb.environment().put("MG_JAVA",javaGrafico().toString());
            Process proceso=pb.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!proceso.waitFor(15,TimeUnit.SECONDS)) { proceso.destroy(); return false; }
            return proceso.exitValue()==0;
        } catch (Exception e) { return false; }
    }
}
