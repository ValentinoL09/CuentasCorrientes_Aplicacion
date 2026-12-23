package com.alvear.multigraficaalvear.actualizacion;

import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Objects;
import javax.swing.JOptionPane;
import static com.alvear.multigraficaalvear.actualizacion.Publicacion.*;

/** Proceso mínimo sin JavaFX ni JDBC. No reemplaza el JAR que está abierto en Windows. */
public final class Iniciador {
    static final int REINICIAR = 42;

    private Iniciador() {}

    public static void main(String[] args) {
        try {
            Path raiz = Path.of(Iniciador.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI()).toRealPath().getParent();
            try (var canal = FileChannel.open(raiz.resolve("programa/inicio.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var bloqueo = canal.tryLock()) {
                if (bloqueo == null) {
                    avisar("Multigráfica ya está abierta en esta carpeta.");
                    return;
                }
                var config = Objects.requireNonNull(Canal.leer());
                boolean primeraVez = config.pruebaWeb() && Files.isRegularFile(raiz.resolve(INICIALIZAR));
                if (primeraVez && Files.exists(raiz.resolve("multigrafica.db")))
                    throw new IllegalStateException("Extraé la demo en una carpeta vacía, separada de otras instalaciones.");
                if (!primeraVez && (!Files.isRegularFile(raiz.resolve("multigrafica.db"))
                        || Files.size(raiz.resolve("multigrafica.db")) == 0))
                    throw new IllegalStateException("Falta multigrafica.db o está vacía. Revisá la carpeta antes de continuar.");
                int resultado = ejecutar(raiz, config);
                if (resultado != 0) throw new IllegalStateException("El programa se cerró antes de terminar.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            avisar("No se pudo abrir Multigráfica. Revisá los archivos de la instalación.\n" + e.getMessage());
            System.exit(1);
        }
    }

    static int ejecutar(Path raiz, Canal canal) throws Exception {
        Path seleccion = raiz.resolve(ACTUAL);
        Publicacion instalada = leer(seleccion, canal);
        instalada.comprobar(raiz.resolve(instalada.destino()));
        int codigo = abrir(raiz, instalada, "normal");
        while (codigo == REINICIAR) {
            Publicacion candidata = null;
            try {
                candidata = leer(raiz.resolve(PENDIENTE), canal);
                if (!candidata.posteriorA(instalada.version()))
                    throw new IllegalStateException("La versión debe ser posterior a la instalada.");
                candidata.comprobar(raiz.resolve(candidata.destino()));
                Files.copy(seleccion, raiz.resolve(CARPETA.resolve("anterior.mg")), StandardCopyOption.REPLACE_EXISTING);
                codigo = abrir(raiz, candidata, "prueba");
            } catch (java.io.IOException | java.security.GeneralSecurityException |
                     IllegalArgumentException | IllegalStateException e) {
                e.printStackTrace();
            }
            // Si el proceso nuevo no confirmó el arranque, actual.mg sigue señalando al original.
            var activa = leer(seleccion, canal);
            if (activa.equals(instalada)) {
                instalada.comprobar(raiz.resolve(instalada.destino()));
                codigo = abrir(raiz, instalada, "recuperada");
            } else if (activa.equals(candidata)) {
                instalada = activa;
            } else {
                throw new IllegalStateException("Cambio inesperado de versión.");
            }
        }
        return codigo;
    }

    private static int abrir(Path raiz, Publicacion version, String estado) throws java.io.IOException, InterruptedException {
        boolean win = System.getProperty("os.name").startsWith("Windows");
        String java = Path.of(System.getProperty("java.home"), "bin", win ? "java.exe" : "java").toString();
        return new ProcessBuilder(java, "-Dmg.inicio=" + estado, "-Dmg.version=" + version.version(),
                "-jar", raiz.resolve(version.destino()).toString())
                .directory(raiz.toFile()).inheritIO().start().waitFor();
    }

    private static void avisar(String mensaje) {
        if (java.awt.GraphicsEnvironment.isHeadless()) System.err.println(mensaje);
        else JOptionPane.showMessageDialog(null, mensaje, "Multigráfica Alvear", JOptionPane.WARNING_MESSAGE);
    }
}
