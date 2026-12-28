import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import java.nio.file.*;
import java.util.Arrays;
import java.util.Objects;

/**
 * Verificación independiente del canal estable. Usar las clases compiladas del proyecto
 * y el JAR previamente comprobado por SHA-256 para leer la configuración de la entrega.
 * No instala, no abre la base y no necesita la clave privada.
 */
public final class VerificarEntrega {
    public static void main(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3)
            throw new IllegalArgumentException("Indicá directorio, versión y, para probar Internet, versión anterior.");
        Path dir = Path.of(args[0]);
        var canal = Objects.requireNonNull(Publicacion.Canal.leer(), "Falta la configuración de distribución");
        if (canal.demo() || !canal.version().equals(args[1]))
            throw new IllegalStateException("La versión o el canal no coinciden.");
        byte[] ficha = Files.readAllBytes(dir.resolve("actualizacion.mg"));
        var entrega = Publicacion.validar(ficha, canal);
        if (!entrega.version().equals(canal.version())) throw new IllegalStateException("Versión firmada incorrecta.");
        entrega.comprobar(dir.resolve(Publicacion.archivo(canal.version())));
        System.out.println("Firma y contenido verificados para la versión " + entrega.version());
        if (args.length == 3) {
            var anterior = new Publicacion.Canal("estable", args[2], canal.clave());
            var oferta = new Actualizador(dir, anterior).buscar().orElseThrow();
            if (!Arrays.equals(oferta.ficha(), ficha) || !oferta.datos().equals(entrega))
                throw new IllegalStateException("La última entrega pública no coincide con la versión firmada.");
            if (new Actualizador(dir, canal).buscar().isPresent())
                throw new IllegalStateException("Se ofreció otra actualización inesperada.");
            System.out.println("Consulta pública correcta desde " + args[2] + " y " + canal.version());
        }
    }
}
