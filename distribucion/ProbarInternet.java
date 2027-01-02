import com.alvear.multigraficaalvear.actualizacion.Actualizador;
import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import java.nio.file.*;
import java.sql.DriverManager;
import java.util.Objects;

/** Prueba el canal público con el JAR de la demo extraída en un directorio temporal. */
public class ProbarInternet {
    public static void main(String[] args) throws Exception {
        if (!Files.isRegularFile(Path.of("programa/inicializar-demo")) || Files.exists(Path.of("multigrafica.db")))
            throw new IllegalStateException("Extraé el ZIP en una carpeta nueva para cada prueba.");
        if (!Objects.requireNonNull(Publicacion.Canal.leer()).pruebaWeb())
            throw new IllegalStateException("Esta prueba solo admite el canal de Internet de la demo.");
        var app = Objects.requireNonNull(Actualizador.instalado());
        try (var db = DriverManager.getConnection("jdbc:sqlite:multigrafica.db"); var st = db.createStatement()) {
            st.executeUpdate("INSERT INTO ventas(cliente_id, monto_total, monto_recibido, fecha) VALUES (1,32500,12000,'2026-12-28')");
        }
        var oferta = app.buscar().orElseThrow();
        Path respaldo = app.preparar(oferta, p -> {});
        var jar = Path.of("programa", Publicacion.archivo(oferta.datos().version()));
        oferta.datos().comprobar(jar);
        for (var ruta : new Path[]{Path.of("multigrafica.db"), respaldo}) {
            try (var db = DriverManager.getConnection("jdbc:sqlite:" + ruta); var st = db.createStatement();
                 var rs = st.executeQuery("SELECT SUM(monto_total-monto_recibido) FROM ventas")) {
                if (!rs.next() || rs.getInt(1)!=20500) throw new IllegalStateException("Saldo incorrecto.");
            }
        }
        System.out.println("Descarga, firma y respaldo comprobados. Saldo de prueba correcto.");
    }
}
