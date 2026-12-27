package com.alvear.multigraficaalvear.respaldos;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import static com.alvear.multigraficaalvear.respaldos.GestorRespaldos.*;

/** El registro está separado de la base de ventas. Recuperar una copia conserva el historial. */
final class Registro {
    final Path directorio;
    private final Path archivo;
    final Map<Path,Copia> entradas = new LinkedHashMap<>();
    Preferencias opciones;
    String ultimaHuella="";
    long ultimaHora;
    String aviso="";

    Registro(Path carpeta) throws IOException {
        directorio=carpeta;
        archivo=carpeta.resolve("registro.properties");
        var p=new Properties();
        if (Files.exists(archivo)) {
            try (var in=Files.newInputStream(archivo)) { p.load(in); }
        }
        var anterior=ruta(p,"directorio");
        boolean movido=anterior!=null && !anterior.equals(carpeta);
        // Desvincular las rutas de origen para no limpiar ni enviar sus respaldos tras un traslado.
        if (movido) {
            p.setProperty("carpeta",carpeta.resolve("automaticas").toString());
            p.remove("usb");
            p.remove("identidad");
            p.remove("huella");
            p.setProperty("aviso","Cambió la ubicación del programa. Revisá las carpetas y volvé a configurar el pendrive.");
        }
        opciones=new Preferencias(Frecuencia.valueOf(p.getProperty("frecuencia","AMBAS")),
                Integer.parseInt(p.getProperty("conservar","15")),
                Path.of(p.getProperty("carpeta",carpeta.resolve("automaticas").toString())),
                ruta(p,"usb"), p.getProperty("identidad",""));
        ultimaHuella=p.getProperty("huella","");
        ultimaHora=Long.parseLong(p.getProperty("hora","0"));
        aviso=p.getProperty("aviso","");
        int total=Integer.parseInt(p.getProperty("cantidad","0"));
        for (int i=0;i<total;i++) {
            String k=i+".";
            var n=Arrays.stream(p.getProperty(k+"conteo").split(",")).mapToInt(Integer::parseInt).toArray();
            var c=new Copia(ruta(p,k+"local"), Tipo.valueOf(p.getProperty(k+"tipo")),
                    Instant.ofEpochMilli(Long.parseLong(p.getProperty(k+"fecha"))),p.getProperty(k+"hash"),
                    new Totales(n[0],n[1],n[2],n[3]), ruta(p,k+"usb"), p.getProperty(k+"identidad",""),
                    Boolean.parseBoolean(p.getProperty(k+"enviada")), p.getProperty(k+"error",""));
            if (movido) {
                if (!c.local().startsWith(anterior)) continue;
                Path local=carpeta.resolve(anterior.relativize(c.local())).normalize();
                if (!local.startsWith(carpeta)) continue;
                c=new Copia(local,c.tipo(),c.fecha(),c.hash(),c.totales(),c.usb(),c.identidad(),c.enviada(),c.error());
            }
            entradas.put(c.local(),c);
        }
    }

    private static Path ruta(Properties p,String k) {
        return p.containsKey(k) ? Path.of(p.getProperty(k)) : null;
    }

    void guardar() throws IOException {
        var p=new Properties();
        p.setProperty("directorio",directorio.toString());
        p.setProperty("frecuencia",opciones.frecuencia().name());
        p.setProperty("conservar",""+opciones.conservar());
        p.setProperty("carpeta",opciones.carpeta().toString());
        if (opciones.usb()!=null) p.setProperty("usb",opciones.usb().toString());
        p.setProperty("identidad",opciones.identidad());
        p.setProperty("huella",ultimaHuella);
        p.setProperty("hora",""+ultimaHora);
        p.setProperty("aviso",aviso);
        p.setProperty("cantidad",""+entradas.size());
        int i=0;
        for (var c:entradas.values()) {
            String k=i+++".";
            p.setProperty(k+"tipo",c.tipo().name());
            p.setProperty(k+"local",c.local().toString());
            p.setProperty(k+"fecha",""+c.fecha().toEpochMilli());
            p.setProperty(k+"hash",c.hash());
            var n=c.totales();
            p.setProperty(k+"conteo",n.clientes()+","+n.ventas()+","+n.pagos()+","+n.servicios());
            if (c.usb()!=null) p.setProperty(k+"usb",c.usb().toString());
            p.setProperty(k+"identidad",c.identidad());
            p.setProperty(k+"enviada",Boolean.toString(c.enviada()));
            p.setProperty(k+"error",c.error());
        }
        Files.createDirectories(directorio);
        Path tmp=Files.createTempFile(directorio,"indice-",".tmp");
        try {
            try (var out=Files.newOutputStream(tmp)) { p.store(out,"Multigrafica - Respaldos"); }
            Files.move(tmp,archivo,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
}
