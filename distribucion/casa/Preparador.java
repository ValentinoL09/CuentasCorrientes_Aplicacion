import javafx.application.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.nio.file.*;
import java.util.Arrays;

public class Preparador extends Asistente {
    final Path firma=usuario.resolve("Multigrafica-Firma");
    @Override void presentar(){
        boolean nueva=!FirmaLocal.existe(firma);
        encabezado("01   /   TU PC","Prepará el instalador",
                nueva?"La firma se crea en esta PC. La vas a necesitar para autorizar cada nueva versión."
                        :"Encontramos tu firma. Ingresá su contraseña para preparar otra copia del instalador.");
        var pass=campo(nueva?"Creá una contraseña":"Contraseña de tu firma","clave");
        var repetir=nueva?campo("Repetí la contraseña","repetir"):null;
        if(nueva) cuerpo.getChildren().add(texto("Usá entre 12 y 96 caracteres sin tildes ni ñ. Guardá la contraseña en un lugar privado.",12,SUAVE,false));
        nota("Solo se comparte el ZIP generado","Tu hermano recibirá el programa y la clave pública. La clave privada y la contraseña se quedan en tu PC.");
        var generar=boton("Crear instalador",true,()->{
            char[] clave=pass.getText().toCharArray();
            boolean coincide=!nueva||pass.getText().equals(repetir.getText());
            pass.clear();if(nueva)repetir.clear();
            try {
                FirmaLocal.validar(clave);
                if(!coincide)throw new IllegalArgumentException("Las contraseñas no coinciden. Volvé a escribirlas.");
            }catch(IllegalArgumentException e){
                Arrays.fill(clave,'\0'); aviso(e.getMessage());pass.requestFocus();return;
            }
            trabajar("Preparando y firmando…",()->{
                try{return PrepararCasa.crear(carpeta,firma,clave,nueva);}
                finally{Arrays.fill(clave,'\0');}
            },this::listo);
        });
        generar.setId("crear");
        if(nueva) pass.setOnAction(e->repetir.requestFocus());
        (nueva?repetir:pass).setOnAction(e->generar.fire());
        acciones(boton("Cancelar",false,Platform::exit),generar);
    }

    private PasswordField campo(String titulo,String id){
        var pass=new PasswordField();
        pass.setId(id);
        pass.setStyle("-fx-padding:9 12;-fx-background-radius:8;-fx-border-radius:8;-fx-border-color:#cfbfed;-fx-background-color:white;");
        cuerpo.getChildren().add(new VBox(5,texto(titulo,13,TINTA,true),pass));
        return pass;
    }

    private void listo(Path zip){
        encabezado("01   /   TU PC","Instalador listo","Copiá únicamente este archivo a la PC de tu hermano.");
        nota(zip.getFileName().toString(),"Está en la carpeta Para-transferir. En la otra PC, extraé el ZIP y ejecutá Instalar.cmd.");
        nota("Guardá una copia privada de la firma","Respaldá la carpeta Multigrafica-Firma en un lugar seguro, separado del instalador. Conservá también la contraseña. No compartas multigrafica.p12.");
        cuerpo.getChildren().add(texto(firma.toString(),12,SUAVE,false));
        acciones(boton("Ver firma",false,()->mostrarCarpeta(firma)),boton("Ver instalador",true,()->mostrarCarpeta(zip.getParent())));
    }
    public static void main(String[] args){launch(args);}
}
