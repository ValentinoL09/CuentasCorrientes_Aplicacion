import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.stage.FileChooser;
import javafx.scene.layout.VBox;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Solo para la PC del titular. No crea una firma, no instala y no publica en la red. */
public final class Firmar {
    private Firmar() {}
    public static void main(String[] args) {
        Application.launch(Ventana.class, args);
    }

    static Properties version() throws IOException {
        var notas = new Properties();
        try (var entrada = Firmar.class.getResourceAsStream("/version.properties")) {
            if (entrada == null) throw new IOException("Falta la información de la versión.");
            notas.load(new InputStreamReader(entrada, StandardCharsets.UTF_8));
        }
        Publicacion.validarVersion(notas.getProperty("version"));
        return notas;
    }

    static Path preparar(Path carpeta, Path habitual, Path archivoFirma, char[] clave) throws Exception {
        var notas = version();
        var claves = FirmaLocal.paraPublicar(archivoFirma, habitual, clave);
        return empaquetar(carpeta.resolve("soporte/base.jar"), carpeta.resolve("Para-publicar"), notas, claves);
    }

    static Path empaquetar(Path base, Path destino, Properties notas, java.security.KeyPair claves) throws Exception {
        var version = notas.getProperty("version");
        if (!Publicacion.sha256(base).equals(notas.getProperty("base.sha256")))
            throw new IOException("El programa no coincide con esta versión. Extraé de nuevo el paquete completo.");
        var canal = new Publicacion.Canal("estable", version, claves.getPublic());
        Files.createDirectories(destino);
        var tmp = Files.createTempDirectory(destino,"preparando-");
        try {
            Empaquetar.preparar(base, tmp, "actualizacion.mg", canal, claves, notas);
            Path salida = tmp.resolve("resultado.zip");
            try (var zip = new ZipOutputStream(Files.newOutputStream(salida, StandardOpenOption.CREATE_NEW))) {
                zip.setLevel(1);
                for (String nombre : List.of("actualizacion.mg", Publicacion.archivo(version))) {
                    zip.putNextEntry(new ZipEntry(nombre));
                    Files.copy(tmp.resolve(nombre), zip);
                    zip.closeEntry();
                }
            }
            String nombre = "Multigrafica-Publicar-" + version;
            Path archivo = destino.resolve(nombre + ".zip");
            for (int n = 2; Files.exists(archivo); n++) archivo = destino.resolve(nombre + "-" + n + ".zip");
            return Files.move(salida, archivo);
        } finally {
            InstalacionCasa.limpiarTemporal(tmp);
        }
    }

    public static final class Ventana extends Asistente {
        private final Path habitual = usuario.resolve(Files.isDirectory(usuario.resolve("Multigrafica-Firma-Casa2"))
                ? "Multigrafica-Firma-Casa2" : "Multigrafica-Firma");
        private final PasswordField campo = new PasswordField();
        private final Label ubicacion = texto("", 12, SUAVE, false);
        private Button firmar;
        private Path archivoFirma;

        void elegir(Path archivo) {
            if (ocupado) return;
            campo.clear();
            error.setVisible(false);
            archivoFirma = archivo;
            boolean disponible = archivo != null && Files.isRegularFile(archivo) && Files.isReadable(archivo);
            if (disponible) {
                ubicacion.setText(archivo.toString());
            } else if (archivo != null) {
                ubicacion.setText("No se pudo leer el archivo. Verificá que siga conectado el dispositivo.");
            } else if (Files.isRegularFile(habitual.resolve(FirmaLocal.PUBLICA))) {
                ubicacion.setText("Encontré la clave pública. Elegí el archivo multigrafica.p12 de tu copia de seguridad.");
            } else {
                ubicacion.setText("Buscá multigrafica.p12 en tu copia de seguridad o en el usuario de Windows que preparó la versión 1.0.0.");
            }
            campo.setDisable(!disponible);
            firmar.setDisable(!disponible);
            if (disponible) campo.requestFocus();
        }

        private void buscar() {
            FileChooser dialogo = new FileChooser();
            dialogo.setTitle("Elegí tu archivo original multigrafica.p12");
            dialogo.getExtensionFilters().add(new FileChooser.ExtensionFilter("Firma de Multigráfica (*.p12)", "*.p12"));
            if (Files.isDirectory(habitual)) dialogo.setInitialDirectory(habitual.toFile());
            File seleccionado = dialogo.showOpenDialog(ventana);
            if (seleccionado != null) elegir(seleccionado.toPath());
        }

        @Override void presentar() {
            ventana.setTitle("Multigráfica Alvear · Firma de actualización");
            Properties datos;
            try { datos = version(); }
            catch (Exception e) {
                encabezado("TU PC", "No se pudo leer la versión", "Extraé el ZIP completo y volvé a abrir Firmar.cmd.");
                acciones(boton("Cerrar", false, Platform::exit));
                return;
            }
            encabezado("TU PC   /   CANAL ESTABLE", "Firmá la versión " + datos.getProperty("version"),
                    "Usá la firma con la que preparaste el instalador 1.0.0. El archivo se lee en esta PC y queda en su ubicación original.");
            Button buscar = boton("Elegir archivo .p12", false, this::buscar);
            buscar.setId("buscarFirma");
            ubicacion.setId("ubicacion");
            cuerpo.getChildren().add(new VBox(6, buscar, ubicacion));
            campo.setId("clave");
            campo.setStyle("-fx-padding:9 12;-fx-background-radius:8;-fx-border-radius:8;-fx-border-color:#cfbfed;-fx-background-color:white;");
            campo.setAccessibleText("Contraseña de tu firma");
            cuerpo.getChildren().add(new VBox(5,texto("Contraseña de tu firma",13,TINTA,true),campo));
            firmar = boton("Firmar actualización", true, () -> {
                if (ocupado || firmar.isDisabled()) return;
                Path archivo = archivoFirma;
                char[] pass = campo.getText().toCharArray();
                campo.clear();
                trabajar("Preparando la actualización…", () -> {
                    try { return preparar(carpeta, habitual, archivo, pass); }
                    finally { Arrays.fill(pass, '\0'); }
                }, this::listo);
            });
            firmar.setId("firmar");
            campo.setOnAction(e -> firmar.fire());
            List<String> cambios = new ArrayList<>();
            for (int n = 1; n <= 3; n++) {
                if (datos.containsKey("titulo." + n)) cambios.add(datos.getProperty("titulo." + n));
            }
            nota("Novedades de esta versión", String.join("  ·  ", cambios));
            acciones(boton("Cancelar",false,Platform::exit),firmar);
            Path original = habitual.resolve(FirmaLocal.ALMACEN);
            elegir(Files.isRegularFile(original) ? original : null);
        }

        private void listo(Path archivo) {
            encabezado("TU PC   /   FIRMA COMPLETA", "Actualización firmada", "El archivo está listo para revisar. Todavía no se publicó en GitHub.");
            nota(archivo.getFileName().toString(), "Compartí solo este ZIP. Contiene el programa y la ficha que verifica la actualización. Tu clave privada queda en tu PC.");
            nota("En la PC de prueba", "Dejá instalada la 1.0.0. Cuando se publique la nueva versión, tu hermano podrá usar el botón Actualizaciones.");
            acciones(boton("Cerrar",false,Platform::exit), boton("Ver ZIP firmado",true,()->mostrarCarpeta(archivo.getParent())));
        }
    }
}
