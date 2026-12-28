import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import javafx.application.*;
import java.nio.file.*;

public class Instalador extends Asistente {
    private final Path destino=usuario.resolve("Multigrafica-Casa");
    private record Resultado(boolean nuevo,boolean atajo){}
    @Override void presentar(){
        boolean instalada=Files.exists(destino);
        encabezado("02   /   PC DE PRUEBA",instalada?"Ya existe una instalación":"Instalá Multigráfica",
             instalada?"Vamos a comprobar la instalación existente. No se reemplazan el programa ni los datos.":"Se instalará la versión 1.0.0 para este usuario de Windows. Se intentará crear un acceso directo en el escritorio.");
        nota("Carpeta de instalación",destino.toString());
        nota("Prueba en casa","Incluye dos clientes y dos servicios de ejemplo. No copies la base del negocio a esta carpeta.");
        var instalar=boton(instalada?"Comprobar instalación":"Instalar",true,()->trabajar("Verificando el programa…",()->{
            boolean nueva=InstalacionCasa.instalar(carpeta,destino,Publicacion.Canal.leer());
            return new Resultado(nueva,nueva && InstalacionCasa.atajo(destino));
        },this::listo));
        instalar.setId("instalar");
        acciones(boton("Cancelar",false,Platform::exit),instalar);
    }

    private void listo(Resultado r){
        encabezado("02   /   PC DE PRUEBA",r.nuevo()?"Instalación completa":"Instalación verificada",
                r.nuevo()?"Ya podés abrir el programa y registrar tu primera venta de prueba.":"El programa y tus datos se conservaron.");
        nota("Cómo volver a abrir el programa",r.atajo()?"Usá el acceso directo «Multigrafica - Casa» del escritorio.":"En la carpeta de instalación, hacé doble clic en Iniciar.cmd.");
        nota("Datos de prueba", "Si es la primera vez, buscá el cliente Taller Sur y el servicio Etiquetas. El saldo inicial es $0.");
        acciones(boton("Ver carpeta",false,()->mostrarCarpeta(destino)),
            boton("Abrir Multigráfica",true,()->{
                try{InstalacionCasa.abrir(destino); Platform.exit();}
                catch(Exception e){aviso("Abrí la carpeta de instalación y ejecutá Iniciar.cmd.");}
            }));
    }
    public static void main(String[] args){launch(args);}
}
