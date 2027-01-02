package com.alvear.multigraficaalvear.arquitectura;

import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/** Dependencias directas del código compilado. No inicia JavaFX ni abre SQLite. */
class ArquitecturaTest {
    private static final String RAIZ = "com.alvear.multigraficaalvear.";
    private static final Set<String> NEGOCIO = Set.of("ventas", "pagos", "caja", "clientes", "servicios");
    private static final Map<String, Set<String>> referencias = new TreeMap<>();

    @BeforeAll static void leerClases() throws Exception {
        referencias.clear();
        var salida = Path.of(Venta.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (var archivos = Files.walk(salida.resolve(RAIZ.replace('.', '/')))) {
            for (var archivo : archivos.filter(p -> p.toString().endsWith(".class")).toList()) {
                leer(archivo);
            }
        }
        assertTrue(referencias.containsKey(Venta.class.getName()), "No se encontró la salida de producción");
    }

    private static void leer(Path archivo) throws IOException {
        var clase = new ClassReader(Files.readAllBytes(archivo));
        var tipos = new TreeSet<String>();
        // ASM recorre firmas, anotaciones y cuerpos de métodos, incluidas las lambdas.
        var registro = new Remapper(Opcodes.ASM9) {
            @Override public String map(String nombre) {
                tipos.add(nombre.replace('/', '.'));
                return nombre;
            }
        };
        clase.accept(new ClassRemapper(new ClassNode(), registro), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        referencias.put(clase.getClassName().replace('/', '.'), tipos);
    }

    private static boolean pertenece(String tipo, String paquete) {
        return tipo.startsWith(RAIZ + paquete + ".");
    }

    private static boolean interfaz(String tipo) {
        return tipo.startsWith("javafx.") || tipo.startsWith("java.awt.") || tipo.startsWith("javax.swing.")
                || pertenece(tipo, "controllers") || tipo.equals(RAIZ + "utils.FormatoUtil");
    }

    private static boolean persistencia(String tipo) {
        // Los contratos actuales propagan SQLException sin exponer conexiones ni ejecutar SQL.
        return pertenece(tipo, "daos") || pertenece(tipo, "config") || tipo.startsWith("org.sqlite.")
                || tipo.startsWith("javax.sql.") || (tipo.startsWith("java.sql.") && !tipo.equals("java.sql.SQLException"));
    }

    private static void verificar(Set<String> paquetes, Predicate<String> prohibida) {
        var errores = new TreeSet<String>();
        for (var paquete : paquetes) {
            var clases = referencias.keySet().stream().filter(c -> pertenece(c, paquete)).toList();
            assertFalse(clases.isEmpty(), "Faltan clases para comprobar " + paquete);
            for (var origen : clases) {
                for (var destino : referencias.get(origen)) {
                    if (prohibida.test(destino)) errores.add(origen + " -> " + destino);
                }
            }
        }
        assertTrue(errores.isEmpty(), () -> "Dependencias no permitidas\n" + String.join("\n", errores));
    }

    @Test void elNegocioNoDependeDePantallas() {
        verificar(NEGOCIO, ArquitecturaTest::interfaz);
    }

    @Test void elNegocioUsaContratosSinAccederDirectamenteALaBase() {
        verificar(NEGOCIO, ArquitecturaTest::persistencia);
    }

    @Test void losControladoresNoConstruyenDaosNiEjecutanSql() {
        verificar(Set.of("controllers"), ArquitecturaTest::persistencia);
    }

    @Test void laPersistenciaNoDependeDeLasVistas() {
        verificar(Set.of("daos", "config"), ArquitecturaTest::interfaz);
    }

    @Test void losModelosSonIndependientesDePantallasPersistenciaYServicios() {
        verificar(Set.of("models"), tipo -> interfaz(tipo) || persistencia(tipo)
                || NEGOCIO.stream().anyMatch(paquete -> pertenece(tipo, paquete)));
    }
}
