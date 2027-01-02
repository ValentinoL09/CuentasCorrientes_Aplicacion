package com.alvear.multigraficaalvear.actualizacion;

import com.alvear.multigraficaalvear.respaldos.Comprobacion;
import com.alvear.multigraficaalvear.respaldos.Comprobacion.Entorno;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.IntConsumer;
import javax.net.ssl.HttpsURLConnection;
import static com.alvear.multigraficaalvear.actualizacion.Publicacion.*;
import static java.nio.file.StandardCopyOption.*;

/** Sin dependencias de JavaFX. Las operaciones de E/S se ejecutan fuera del hilo de la ventana. */
public final class Actualizador {
    private static final String RELEASES = "https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/";
    private static final Set<String> SERVIDORES = Set.of("github.com","release-assets.githubusercontent.com",
            "objects.githubusercontent.com","github-releases.githubusercontent.com");
    private static volatile boolean reinicio;
    private final Canal canal;
    private Publicacion comprobada;
    private final Path raiz;

    public record Oferta(Publicacion datos, byte[] ficha) {
        public Oferta { ficha = ficha.clone(); }
        @Override public byte[] ficha() { return ficha.clone(); }
    }

    public static final class FalloRespaldo extends IOException {
        FalloRespaldo(Exception e) { super("No se pudo verificar el respaldo.", e); }
    }

    public static String detalleRespaldo(Exception fallo) {
        Throwable causa = fallo.getCause();
        if (causa instanceof java.sql.SQLException && causa.getMessage() != null)
            return causa.getMessage();
        return "Revisá que la base esté disponible y que haya espacio y permisos para guardar la copia.";
    }

    public Actualizador(Path raiz, Canal canal) {
        this.raiz = raiz.toAbsolutePath().normalize();
        this.canal = Objects.requireNonNull(canal);
    }

    public static Actualizador instalado() throws Exception {
        Canal config = Canal.leer();
        if (config == null) return null;
        if (!config.version().equals(System.getProperty("mg.version")))
            throw new IOException("Usá Iniciar.cmd desde la carpeta completa.");
        var servicio = new Actualizador(Path.of("."), config);
        if (enPrueba()) servicio.protegerInicio();
        if (config.pruebaWeb() || enCasa()) BaseDePrueba.abrir(Path.of("."));
        if (!Files.isRegularFile(Path.of("multigrafica.db")) || Files.size(Path.of("multigrafica.db")) == 0)
            throw new IOException("Usá Iniciar.cmd desde la carpeta completa.");
        return servicio;
    }

    public static boolean enCasa() { return Files.isRegularFile(BaseDePrueba.CASA); }
    public String version() { return canal.version(); }
    public boolean demo() { return canal.demo(); }
    public boolean local() { return canal.local(); }
    public boolean pruebaWeb() { return canal.pruebaWeb(); }
    public Path respaldos() { return raiz.resolve("respaldos"); }
    public static boolean enPrueba() { return "prueba".equals(System.getProperty("mg.inicio")); }
    public static boolean recuperada() { return "recuperada".equals(System.getProperty("mg.inicio")); }
    public static void solicitarReinicio() { reinicio = true; }
    public static int codigoSalida() { return reinicio ? Iniciador.REINICIAR : 0; }

    public Optional<Oferta> buscar() throws Exception {
        byte[] ficha;
        try (var in = abrir("actualizacion.mg", null)) {
            ficha = in.readNBytes(MAX_FICHA + 1);
        }
        var publicacion = validar(ficha, canal);
        if (pruebaWeb() && !"1.0.1".equals(publicacion.version()))
            throw new IllegalArgumentException("Versión ajena a la prueba por Internet.");
        if (!publicacion.posteriorA(version())) return Optional.empty();
        return Optional.of(new Oferta(publicacion, ficha));
    }

    URI url(String version) {
        if (local()) throw new IllegalStateException("La prueba local no utiliza Internet.");
        String nombre = version == null ? "actualizacion.mg" : archivo(version);
        String ruta = pruebaWeb() ? "download/" + TAG_PRUEBA + "/"
                : version == null ? "latest/download/" : "download/v" + version + "/";
        return URI.create(RELEASES + ruta + nombre);
    }

    private InputStream abrir(String nombre, String version) throws IOException {
        if (local()) return Files.newInputStream(raiz.resolve("prueba").resolve(nombre));
        URI uri = url(version);
        for (int i = 0; i < 6; i++) {
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !SERVIDORES.contains(uri.getHost())
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443))
                throw new IOException("Origen de descarga no permitido.");
            var con = (HttpsURLConnection) uri.toURL().openConnection();
            con.setInstanceFollowRedirects(false);
            con.setUseCaches(false);
            con.setConnectTimeout(8000);
            con.setReadTimeout(15000);
            con.setRequestProperty("User-Agent", "Multigrafica-Windows");
            int codigo = con.getResponseCode();
            if (codigo == 200) return new BufferedInputStream(con.getInputStream()) {
                @Override public void close() throws IOException {
                    try { super.close(); } finally { con.disconnect(); }
                }
            };
            String destino = con.getHeaderField("Location");
            con.disconnect();
            if (codigo == 404) throw new FileNotFoundException(nombre);
            if (!Set.of(301,302,303,307,308).contains(codigo) || destino == null)
                throw new IOException("No se pudo descargar. Código HTTP " + codigo);
            uri = uri.resolve(destino);
        }
        throw new IOException("Demasiadas redirecciones.");
    }

    public Path preparar(Oferta oferta, IntConsumer progreso) throws Exception {
        var proxima = validar(oferta.ficha(), canal);
        if (!proxima.equals(oferta.datos()) || !proxima.posteriorA(version()))
            throw new IllegalArgumentException("Versión incorrecta.");
        var activa = leer(raiz.resolve(ACTUAL),canal);
        if (!activa.version().equals(version())) throw new IOException("Cambió la versión instalada.");
        var carpeta = raiz.resolve(CARPETA);
        var tmp = Files.createTempFile(carpeta, "descarga-", ".part");
        try {
            long hasta = System.nanoTime() + 10L * 60 * 1_000_000_000;
            try (var in = abrir(archivo(proxima.version()), proxima.version());
                 var out = Files.newOutputStream(tmp)) {
                byte[] buffer = new byte[65536];
                long total = 0;
                int previo = -1;
                for (int n; (n = in.read(buffer)) != -1;) {
                    total += n;
                    if (total > proxima.bytes() || System.nanoTime() > hasta)
                        throw new IOException("Descarga fuera de los límites previstos.");
                    out.write(buffer, 0, n);
                    int porcentaje = (int)(70 * total / proxima.bytes());
                    if (porcentaje != previo) progreso.accept(porcentaje);
                    previo = porcentaje;
                }
            }
            progreso.accept(74);
            proxima.comprobar(tmp);
            progreso.accept(82);
            Path copia = respaldar(version());
            progreso.accept(94);
            Files.move(tmp, raiz.resolve(proxima.destino()), ATOMIC_MOVE, REPLACE_EXISTING);
            var ficha = Files.createTempFile(carpeta, "ficha-", ".part");
            try {
                Files.write(ficha, oferta.ficha());
                Files.move(ficha, raiz.resolve(PENDIENTE), ATOMIC_MOVE, REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(ficha);
            }
            progreso.accept(100);
            return copia;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private Path respaldar(String origen) throws FalloRespaldo {
        try {
            boolean casa = Files.isRegularFile(raiz.resolve(BaseDePrueba.CASA));
            Entorno entorno = casa ? Entorno.CASA : pruebaWeb() ? Entorno.DEMO_WEB : Entorno.NORMAL;
            return Respaldo.crear(raiz.resolve("multigrafica.db"), respaldos(), origen,
                    copia -> Comprobacion.validarActualizacion(copia, entorno));
        } catch (Exception e) {
            throw new FalloRespaldo(e);
        }
    }

    // Las versiones anteriores solo verificaban la integridad física de su copia.
    // Se ejecuta antes de abrir la base en modo escritura o migrar sus tablas.
    void protegerInicio() throws Exception {
        comprobada = null;
        var anterior = leer(raiz.resolve(ACTUAL), canal);
        var nueva = leer(raiz.resolve(PENDIENTE), canal);
        if (!nueva.version().equals(version()) || !nueva.posteriorA(anterior.version()))
            throw new IOException("La actualización pendiente no corresponde a esta instalación.");
        respaldar(anterior.version());
        comprobada = nueva;
    }

    /** Punto de confirmación después de cargar la base y mostrar el menú nuevo. */
    public void confirmarInicio() throws Exception {
        if (!enPrueba()) return;
        Path siguiente = raiz.resolve(PENDIENTE);
        var p = leer(siguiente, canal);
        if (!p.equals(comprobada)) throw new IOException("La actualización no pasó el control de inicio.");
        Files.move(siguiente, raiz.resolve(ACTUAL), ATOMIC_MOVE, REPLACE_EXISTING);
    }
}
