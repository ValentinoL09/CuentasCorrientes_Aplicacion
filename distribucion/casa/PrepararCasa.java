import com.alvear.multigraficaalvear.actualizacion.Publicacion;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

final class PrepararCasa {
    private PrepararCasa() {}
    static Path crear(Path carpeta, Path firma, char[] pass, boolean nueva) throws Exception {
        Path recursos = carpeta.resolve("soporte");
        Path base = recursos.resolve("base.jar");
        if (!Files.isRegularFile(base) || !Files.isRegularFile(recursos.resolve("Instalador.jar")))
            throw new IOException("Extraé el ZIP completo y volvé a ejecutar Preparar.cmd.");
        var claves = FirmaLocal.cargar(firma, pass, nueva);
        return empaquetar(recursos, Files.createDirectories(carpeta.resolve("Para-transferir")), "Multigrafica-Casa", claves);
    }

    static Path empaquetar(Path recursos, Path destino, String prefijo, KeyPair claves) throws Exception {
        Path base = recursos.resolve("base.jar");
        Path tmp = Files.createTempDirectory(destino,"preparacion-");
        try {
            var canal=new Publicacion.Canal("estable","1.0.0",claves.getPublic());
            var notas=new Properties();
            notas.setProperty("titulo.1","Primera instalación");
            notas.setProperty("detalle.1","Menú principal, ventas, cuentas corrientes y actualizaciones.");
            Path app=Files.createDirectories(tmp.resolve("soporte/aplicacion"));
            Empaquetar.empaquetar(base,app.resolve("Multigrafica.jar"),canal,true);
            Empaquetar.preparar(base,Files.createDirectory(app.resolve("programa")),"actual.mg",canal,claves,notas);
            Path salida=tmp.resolve("instalador.zip");
            try (var zip=new ZipOutputStream(Files.newOutputStream(salida,StandardOpenOption.CREATE_NEW))) {
                zip.setLevel(1);
                for(String nombre:List.of("Instalar.cmd","LEEME.txt","soporte/Instalador.jar",
                        "soporte/aplicacion/Multigrafica.jar","soporte/aplicacion/programa/actual.mg",
                        "soporte/aplicacion/programa/Multigrafica-1.0.0.jar")){
                    Path origen=nombre.startsWith("soporte/aplicacion/") ? tmp.resolve(nombre) :
                            nombre.startsWith("soporte/") ? recursos.resolve(nombre.substring("soporte/".length())) : recursos.resolve(nombre);
                    zip.putNextEntry(new ZipEntry(prefijo+"/"+nombre));
                    Files.copy(origen,zip);
                    zip.closeEntry();
                }
            }
            String nombre=prefijo+"-1.0.0";
            Path resultado=destino.resolve(nombre+".zip");
            for(int i=2;Files.exists(resultado);i++) resultado=destino.resolve(nombre+"-"+i+".zip");
            return Files.move(salida,resultado);
        } finally {
            InstalacionCasa.limpiarTemporal(tmp);
        }
    }
}
