package com.alvear.multigraficaalvear.actualizacion;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

/** Contrato compartido entre el programa, el iniciador y el empaquetador. */
public record Publicacion(String version, long bytes, String hash, List<Cambio> cambios) {
    public record Cambio(String titulo, String detalle) {}
    static final int MAX_FICHA = 16 * 1024;
    static final long MAX_JAR = 150L * 1024 * 1024;
    static final Path CARPETA = Path.of("programa");
    static final Path ACTUAL = CARPETA.resolve("actual.mg");
    static final Path PENDIENTE = CARPETA.resolve("pendiente.mg");

    public static final String TAG_PRUEBA = "v1.0.1-prueba.1";
    static final Path INICIALIZAR = CARPETA.resolve("inicializar-demo");

    public record Canal(String tipo, String version, PublicKey clave) {
        public Canal {
            exigir(Set.of("demo", "internet", "estable").contains(tipo));
            validarVersion(version);
            Objects.requireNonNull(clave);
        }

        public boolean pruebaWeb() { return "internet".equals(tipo); }
        public boolean local() { return "demo".equals(tipo); }
        public boolean demo() { return !"estable".equals(tipo); }

        public static Canal leer() throws Exception {
            try (var in = Publicacion.class.getResourceAsStream("canal.properties")) {
                if (in == null) return null;  // Ejecución desde el IDE.
                var p = new Properties();
                p.load(in);
                var clave = KeyFactory.getInstance("Ed25519").generatePublic(
                        new X509EncodedKeySpec(Base64.getDecoder().decode(p.getProperty("clave"))));
                String tipo = p.getProperty("canal");
                String version = p.getProperty("version");
                return new Canal(tipo, version, clave);
            }
        }
    }

    public static void validarVersion(String v) {
        exigir(v != null && v.matches("(?:0|[1-9][0-9]{0,5})(?:\\.(?:0|[1-9][0-9]{0,5})){2}"));
    }

    public boolean posteriorA(String actual) {
        validarVersion(actual);
        String[] a = version.split("\\."), b = actual.split("\\.");
        for (int i = 0; i < 3; i++) {
            int comparacion = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
            if (comparacion != 0) return comparacion > 0;
        }
        return false;
    }

    public static String archivo(String v) {
        validarVersion(v);
        return "Multigrafica-" + v + ".jar";
    }

    Path destino() { return CARPETA.resolve(archivo(version)); }

    // Los primeros 64 bytes son la firma Ed25519 del resto del archivo, sin recodificar.
    public static Publicacion validar(byte[] datos, Canal canal) throws IOException, GeneralSecurityException {
        exigir(datos.length > 64 && datos.length <= MAX_FICHA);
        var firma = Signature.getInstance("Ed25519");
        firma.initVerify(canal.clave());
        firma.update(datos, 64, datos.length - 64);
        if (!firma.verify(datos, 0, 64)) throw new SignatureException("Firma incorrecta");
        var p = new Properties();
        p.load(new StringReader(new String(datos, 64, datos.length - 64, StandardCharsets.UTF_8)));
        exigir("Multigrafica-Windows-1".equals(p.getProperty("formato")));
        exigir(canal.tipo().equals(p.getProperty("canal")));
        exigir("1".equals(p.getProperty("esquema")));
        String v = p.getProperty("version");
        validarVersion(v);
        long n = Long.parseLong(p.getProperty("bytes"));
        String hash = p.getProperty("sha256", "");
        exigir(n > 0 && n <= MAX_JAR && hash.matches("[0-9a-f]{64}"));
        var cambios = new ArrayList<Cambio>();
        for (int i = 1; i <= 3; i++) {
            String titulo = p.getProperty("titulo." + i, "").strip();
            String detalle = p.getProperty("detalle." + i, "").strip();
            if (titulo.isBlank() && detalle.isBlank()) continue;
            exigir(!titulo.isBlank() && titulo.length() <= 55 && detalle.length() <= 145);
            cambios.add(new Cambio(titulo, detalle));
        }
        exigir(!cambios.isEmpty());
        return new Publicacion(v, n, hash, List.copyOf(cambios));
    }

    static Publicacion leer(Path ruta, Canal canal) throws Exception {
        try (var in = Files.newInputStream(ruta)) {
            return validar(in.readNBytes(MAX_FICHA + 1), canal);
        }
    }

    public static String sha256(Path archivo) throws IOException, GeneralSecurityException {
        var md = MessageDigest.getInstance("SHA-256");
        try (var entrada = new DigestInputStream(Files.newInputStream(archivo), md)) {
            entrada.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(md.digest());
    }

    public void comprobar(Path ruta) throws IOException, GeneralSecurityException {
        if (!Files.isRegularFile(ruta, LinkOption.NOFOLLOW_LINKS)
                || Files.size(ruta) != bytes || !hash.equals(sha256(ruta)))
            throw new SignatureException("El programa no coincide con la versión firmada.");
    }

    private static void exigir(boolean condicion) {
        if (!condicion) throw new IllegalArgumentException("Ficha de actualización incompatible.");
    }
}
