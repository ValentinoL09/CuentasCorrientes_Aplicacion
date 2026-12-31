package com.alvear.multigraficaalvear.actualizacion;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.Signature;

/** Crea una ficha para el canal local con la clave efímera del caso de prueba. */
public final class FichaDemo {
    private FichaDemo() {}

    public static byte[] firmar(Path archivo, String version, KeyPair par) throws Exception {
        byte[] texto = ("formato=Multigrafica-Windows-1\ncanal=demo\nesquema=1\nversion="+version
                +"\nbytes="+Files.size(archivo)+"\nsha256="+Publicacion.sha256(archivo)
                +"\ntitulo.1=Prueba\n").getBytes(StandardCharsets.UTF_8);
        Signature f = Signature.getInstance("Ed25519");
        f.initSign(par.getPrivate());
        f.update(texto);
        var contenido = new ByteArrayOutputStream();
        contenido.write(f.sign());
        contenido.write(texto);
        return contenido.toByteArray();
    }
}
