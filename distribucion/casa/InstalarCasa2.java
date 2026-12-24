import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import javafx.application.Application;
import javafx.application.Platform;
import java.nio.file.*;

public final class InstalarCasa2 {
    private InstalarCasa2() {}
    public static void main(String[] args) { Application.launch(Ventana.class,args); }

    public static final class Ventana extends Asistente {
        private final Path original = usuario.resolve("Multigrafica-Casa");
        private final Path destino = usuario.resolve("Multigrafica-Casa2");
        private record Resultado(boolean nueva,boolean atajo) {}

        @Override void presentar() {
            ventana.setTitle("Multigráfica · Instalar Casa 2");
            boolean instalada = Files.exists(destino, LinkOption.NOFOLLOW_LINKS);
            encabezado("02   /   PC DE TU HERMANO", instalada ? "Casa 2 ya existe" : "Instalá Casa 2",
                    instalada ? "Se verificará la instalación sin reemplazar los datos ni repetir la copia."
                              : "Primero cerrá Multigráfica con Salir. Se instalará otra copia de la versión 1.0.0 en una carpeta independiente.");
            nota("Datos de prueba",instalada ? "La venta de prueba y cualquier cambio posterior se conservan."
                    : "Se comprobará la base de la primera prueba y se copiará su contenido a Casa 2. La instalación anterior queda intacta.");
            nota("Carpeta de Casa 2",destino.toString());
            var iniciar = boton(instalada ? "Verificar Casa 2" : "Instalar y copiar datos",true,()->{
                trabajar("Verificando la prueba en casa…",()->{
                    boolean nueva = InstalacionCasa.instalar(carpeta,destino,Publicacion.Canal.leer(),original);
                    return new Resultado(nueva,nueva && InstalacionCasa.atajo(destino,true));
                },this::listo);
            });
            iniciar.setId("instalar");
            acciones(boton("Cancelar",false,Platform::exit),iniciar);
        }
        private void listo(Resultado r) {
            encabezado("02   /   PC DE TU HERMANO", r.nueva() ? "Casa 2 está instalada" : "Casa 2 verificada",
                    r.nueva() ? "Se guardó un respaldo de la prueba y se copió la base. No vuelvas a cargar la venta." : "Se mantuvieron la versión y la base de Casa 2.");
            nota("Cómo volver a abrir",r.atajo() ? "Usá el acceso directo Multigrafica - Casa 2."
                    : "En Ver carpeta, abrí Iniciar.cmd. La carpeta se llama Multigrafica-Casa2.");
            nota("Verificá la venta","En el historial, revisá que Taller Sur tenga una venta de $32.500, un pago de $12.000 y $20.500 pendientes.");
            acciones(boton("Ver carpeta",false,()->mostrarCarpeta(destino)), boton("Abrir Casa 2",true,()->{
                try { InstalacionCasa.abrir(destino);Platform.exit(); }
                catch(Exception e) { aviso("Abrí Ver carpeta y ejecutá Iniciar.cmd."); }
            }));
        }
    }
}
