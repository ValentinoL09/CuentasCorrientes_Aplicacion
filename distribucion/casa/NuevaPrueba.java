import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Crea una instalación independiente de la prueba original. Solo para la PC del titular. */
public final class NuevaPrueba {
    static final String FIRMA = "Multigrafica-Firma-Casa2";
    static final String ENTREGA = "Para-entregar";
    private NuevaPrueba() {}

    public static void main(String[] args) { Application.launch(Ventana.class, args); }

    static Path preparar(Path raiz, Path firma, char[] clave, boolean nueva) throws Exception {
        Path recursos = raiz.resolve("soporte");
        var datos = Firmar.version();
        for (String f : List.of("base.jar","Instalador.jar","Instalar.cmd","LEEME.txt","actualizacion.jar")) {
            var origen = recursos.resolve(f);
            if (!Files.isRegularFile(origen,LinkOption.NOFOLLOW_LINKS) ||
                    !Publicacion.sha256(origen).equals(datos.getProperty("archivo." + f)))
                throw new IOException("Revisá el ZIP y usá Extraer todo en una carpeta nueva.");
        }
        var claves = FirmaLocal.cargar(firma, clave, nueva);
        Path tmp = Files.createTempDirectory(raiz, "Preparando-");
        boolean listo = false;
        try {
            PrepararCasa.empaquetar(recursos, tmp, "Multigrafica-Casa2", claves);
            Firmar.empaquetar(recursos.resolve("actualizacion.jar"), tmp, datos, claves);
            Path salida = disponible(raiz, ENTREGA);
            Files.move(tmp, salida);
            listo = true;
            return salida;
        } finally {
            if (!listo) InstalacionCasa.limpiarTemporal(tmp);
        }
    }

    private static Path disponible(Path dir, String nombre) {
        Path p = dir.resolve(nombre);
        for (int i = 2; Files.exists(p,LinkOption.NOFOLLOW_LINKS); i++) p = dir.resolve(nombre + "-" + i);
        return p;
    }

    static Path respaldar(Path firma, Path dir, Path kit) throws IOException {
        Path lugar = dir.toRealPath();
        if (lugar.startsWith(kit.toRealPath()) || lugar.startsWith(firma.toRealPath()))
            throw new IOException("Elegí una carpeta privada fuera de este paquete y de la firma original.");
        Path copia = Files.createDirectory(disponible(lugar,"PRIVADO-Firma-Multigrafica-Casa2"));
        boolean verificada = false;
        try {
            for (String nombre : List.of(FirmaLocal.ALMACEN,FirmaLocal.PUBLICA)) {
                Path origen = firma.resolve(nombre);
                if (!Files.isRegularFile(origen, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Falta un archivo de la firma.");
                Path archivo = Files.copy(origen, copia.resolve(nombre));
                if (Files.mismatch(origen,archivo) != -1) throw new IOException("La copia no se pudo verificar.");
            }
            verificada = true;
            return copia;
        } finally {
            if (!verificada) {
                Files.deleteIfExists(copia.resolve(FirmaLocal.ALMACEN));
                Files.deleteIfExists(copia.resolve(FirmaLocal.PUBLICA));
                Files.deleteIfExists(copia);
            }
        }
    }

    public static final class Ventana extends Asistente {
        private final Path firma = usuario.resolve(FIRMA);
        @Override void presentar() {
            ventana.setTitle("Multigráfica · Preparar Casa 2");
            boolean nueva = !FirmaLocal.existe(firma);
            if (nueva && Files.exists(firma.resolve(FirmaLocal.PUBLICA))) {
                encabezado("TU PC", "Falta el archivo de Casa 2", "Revisá tu copia privada de Casa 2. La carpeta de firma se conserva intacta.");
                acciones(boton("Cerrar", false, Platform::exit), boton("Ver carpeta", true, ()->mostrarCarpeta(firma)));
                return;
            }
            encabezado("01   /   TU PC", nueva ? "Prepará una segunda prueba" : "Volvé a preparar Casa 2",
                    nueva ? "Se creará una firma nueva para Casa 2. Tu hermano conservará su instalación anterior."
                            : "Encontramos la firma de Casa 2. Se usará la misma para los dos archivos.");
            var clave = campo(nueva ? "Creá una contraseña para Casa 2" : "Contraseña de Casa 2", "clave");
            var repetir = nueva ? campo("Repetí la contraseña", "repetir") : null;
            if (nueva) cuerpo.getChildren().add(texto("Entre 12 y 96 caracteres. Usá letras sin tildes ni ñ, números o símbolos.",12,SUAVE,false));
            nota("Se prepararán dos ZIP","El instalador 1.0.0 para tu hermano y la actualización 1.0.1 del historial de ventas. La publicación queda pendiente.");
            var crear = boton(nueva ? "Crear firma y preparar" : "Preparar los dos ZIP",true,()->{
                if (ocupado) return;
                char[] pass = clave.getText().toCharArray();
                boolean igual = !nueva || clave.getText().equals(repetir.getText());
                clave.clear();
                if (nueva) repetir.clear();
                try {
                    FirmaLocal.validar(pass);
                    if (!igual) throw new IllegalArgumentException("Las contraseñas no coinciden.");
                } catch (IllegalArgumentException e) {
                    Arrays.fill(pass, '\0');aviso(e.getMessage());clave.requestFocus();return;
                }
                trabajar("Preparando los dos archivos…", ()->{
                    try { return preparar(carpeta, firma, pass, nueva); }
                    finally { Arrays.fill(pass,'\0'); }
                },this::listo);
            });
            crear.setId("crear");
            if (nueva) clave.setOnAction(e -> repetir.requestFocus());
            (nueva ? repetir : clave).setOnAction(e -> crear.fire());
            acciones(boton("Cancelar",false,Platform::exit),crear);
        }
        private PasswordField campo(String titulo, String id) {
            var campo = new PasswordField();
            campo.setId(id);
            campo.setAccessibleText(titulo);
            campo.setStyle("-fx-padding:9 12;-fx-background-radius:8;-fx-border-radius:8;-fx-border-color:#cfbfed;-fx-background-color:white;");
            cuerpo.getChildren().add(new VBox(5,texto(titulo,13,TINTA,true),campo));
            return campo;
        }
        private void listo(Path carpetaZip) {
            encabezado("01   /   TU PC","Los dos ZIP están listos","Guardá una copia privada de tu firma en otro dispositivo. Conservá la contraseña por separado.");
            nota("Para tu hermano","Multigrafica-Casa2-1.0.0.zip");
            nota("Para revisar y publicar","Multigrafica-Publicar-1.0.1.zip");
            var estado = texto("Tu firma queda en %LOCALAPPDATA%\\" + FIRMA + ". Nunca compartas el archivo .p12.",12,SUAVE,false);
            cuerpo.getChildren().add(estado);
            var guardar = boton("Guardar copia privada",true,()->{
                var selector = new DirectoryChooser();
                selector.setTitle("Elegí una ubicación privada fuera de la carpeta de entrega");
                var directorio = selector.showDialog(ventana);
                if (directorio == null) return;
                trabajar("Comprobando tu respaldo…",()-> respaldar(firma,directorio.toPath(),carpeta), ruta->{
                    estado.setText("Copia privada verificada en " + ruta + ". Guardala para las próximas versiones.");
                    acciones(boton("Ver firma",false,()->mostrarCarpeta(firma)),boton("Ver los ZIP",true,()->mostrarCarpeta(carpetaZip)));
                });
            });
            guardar.setId("respaldar");
            acciones(boton("Ver firma",false,()->mostrarCarpeta(firma)),boton("Ver los ZIP",false,()->mostrarCarpeta(carpetaZip)),guardar);
        }
    }
}
