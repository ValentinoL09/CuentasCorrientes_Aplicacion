package com.alvear.multigraficaalvear.respaldos;

import com.alvear.multigraficaalvear.actualizacion.Respaldo;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static com.alvear.multigraficaalvear.respaldos.Comprobacion.*;

public final class GestorRespaldos {
    public enum Tipo {
        AUTOMATICA("Automática"), MANUAL("Manual"), ACTUALIZACION("Actualización"),
        PREVIA("Antes de recuperar"), IMPORTADA("Importada");
        private final String texto;
        Tipo(String texto) { this.texto=texto; }
        @Override public String toString() { return texto; }
    }
    public enum Frecuencia {
        AMBAS("Cada 2 horas y al cerrar",2,true), CIERRE("Al cerrar",0,true),
        DOS("Cada 2 horas",2,false), CUATRO("Cada 4 horas",4,false), MANUAL("Solo manual",0,false);
        final int horas;
        final boolean alCerrar;
        final String texto;
        Frecuencia(String texto,int horas,boolean alCerrar) {
            this.texto=texto; this.horas=horas; this.alCerrar=alCerrar;
        }
        @Override public String toString() { return texto; }
    }
    public record Preferencias(Frecuencia frecuencia,int conservar,Path carpeta,Path usb,String identidad) {
        public Preferencias {
            Objects.requireNonNull(frecuencia);
            if (!Set.of(7,15,30).contains(conservar)) throw new IllegalArgumentException("Cantidad de copias inválida.");
            carpeta=carpeta.toAbsolutePath().normalize();
            if (usb!=null) usb=usb.toAbsolutePath().normalize();
        }
    }
    public record Totales(int clientes,int ventas,int pagos,int servicios) {}
    public record Copia(Path local, Tipo tipo, Instant fecha, String hash, Totales totales, Path usb,
                        String identidad, boolean enviada, String error) {
        public boolean pendiente() { return usb!=null && !enviada; }
        Copia estado(boolean enviada,String error) {
            return new Copia(local,tipo,fecha,hash,totales,usb,identidad,enviada,error);
        }
    }
    public record Diagnostico(boolean bloqueado, String motivo) {
        public boolean advertencia() { return !bloqueado && !motivo.isEmpty(); }
    }
    public record Panel(Preferencias opciones,List<Copia> copias,boolean conectado,int pendientes,String aviso,
                        Map<Path,Diagnostico> revisiones, Path protegida) {
        public boolean revisada(Copia c) { return revisiones.containsKey(c.local()); }
        public boolean bloqueada(Copia c) { return revisada(c) && revisiones.get(c.local()).bloqueado(); }
        public boolean advertencia(Copia c) { return revisada(c) && revisiones.get(c.local()).advertencia(); }
        public String motivo(Copia c) { return revisiones.get(c.local()).motivo(); }
        public boolean protegida(Copia c) { return c.local().equals(protegida); }
    }
    public record Revision(Path archivo,String hash,String huellaActual,Totales actual,Totales copia,String advertencia) {}

    private static final String FALLO="Falló la copia automática. Revisá la carpeta y el espacio disponible.";
    private static final String MARCA=".multigrafica-destino";
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private final Path base;
    private final String version;
    private final boolean prueba;
    private final Clock reloj;
    private final Registro registro;
    // Última comprobación de esta sesión. Nunca autoriza una recuperación ni una eliminación.
    private final Map<Path,Diagnostico> revisiones = new HashMap<>();
    private Path protegida;
    private boolean historialRevisado;

    public GestorRespaldos(Path raiz,String version,boolean prueba) throws IOException {
        this(raiz,version,prueba,Clock.systemDefaultZone());
    }

    GestorRespaldos(Path raiz,String version,boolean prueba,Clock reloj) throws IOException {
        this.reloj=reloj;
        this.version=version;
        this.prueba=prueba;
        this.base=raiz.toAbsolutePath().normalize().resolve("multigrafica.db");
        registro=new Registro(base.getParent().resolve("respaldos"));
    }

    public synchronized Panel panel() {
        var lista = historial();
        String aviso = registro.aviso;
        var ultima = lista.stream().filter(c -> c.tipo()==Tipo.AUTOMATICA).findFirst();
        var resultado = ultima.map(c -> revisiones.get(c.local()));
        if (resultado.isPresent() && !resultado.get().motivo().isEmpty()) {
            aviso = (aviso + (resultado.get().advertencia() ? " La última automática tiene advertencias. "
                    : " La última automática tiene la recuperación bloqueada. ")
                    + (protegida == null ? "No hay una automática apta confirmada. Limpieza suspendida. Revisá el espacio disponible." :
                    "Se conserva la última automática apta.")).trim();
        }
        return new Panel(registro.opciones,List.copyOf(lista),disponible(),
                (int)lista.stream().filter(Copia::pendiente).count(),aviso,Map.copyOf(revisiones),protegida);
    }

    private List<Copia> historial() {
        var lista=new ArrayList<>(registro.entradas.values());
        Collections.reverse(lista);
        lista.sort(Comparator.comparing(Copia::fecha).reversed());
        return lista;
    }

    public synchronized Panel consultar() throws IOException {
        boolean cambio=false;
        for (var e:registro.entradas.entrySet()) {
            var c=e.getValue();
            if (c.error().isBlank() && !Files.isRegularFile(c.local(),LinkOption.NOFOLLOW_LINKS)) {
                e.setValue(c.estado(c.enviada(),"El archivo no está disponible. Reconectá la unidad y volvé a verificar."));
                cambio=true;
            }
        }
        if (cambio) registro.guardar();
        buscarProtegida();
        return panel();
    }

    private boolean disponible() {
        var o=registro.opciones;
        return o.usb()!=null && coincide(o.usb(),o.identidad());
    }

    private boolean coincide(Path carpeta,String id) {
        try {
            Path clave=carpeta.resolve(MARCA);
            return !id.isBlank() && Files.isRegularFile(clave,LinkOption.NOFOLLOW_LINKS)
                    && Files.size(clave)<128 && Files.readString(clave).equals(id);
        } catch (IOException | SecurityException ex) { return false; }
    }

    public synchronized void configurar(Frecuencia f,int cantidad,Path local,Path usb) throws Exception {
        var anterior=registro.opciones;
        var candidata=new Preferencias(f,cantidad,local,usb,"");
        if (!Files.isDirectory(candidata.carpeta()) && !candidata.carpeta().equals(registro.directorio.resolve("automaticas")))
            throw new IOException("Conectá la carpeta local o elegí otra en esta computadora.");
        Files.createDirectories(candidata.carpeta());
        if (!Files.isWritable(candidata.carpeta())) throw new IOException("Elegí una carpeta con permiso de escritura.");
        String id="";
        if (usb!=null) {
            usb=candidata.usb();
            if (usb.equals(candidata.carpeta()) || Files.exists(usb) && Files.isSameFile(usb,local))
                throw new IOException("Elegí dos carpetas distintas.");
            // Conservar la identidad si alguien cambia la frecuencia con otra unidad conectada.
            if (usb.equals(anterior.usb())) id=anterior.identidad();
            else {
                if (!Files.isDirectory(usb)) throw new IOException("Conectá el dispositivo antes de configurarlo.");
                Path marca=usb.resolve(MARCA);
                if (Files.notExists(marca,LinkOption.NOFOLLOW_LINKS))
                    Files.writeString(marca,UUID.randomUUID().toString(),StandardOpenOption.CREATE_NEW);
                if (!Files.isRegularFile(marca,LinkOption.NOFOLLOW_LINKS) || Files.size(marca)!=36)
                    throw new IOException("No se pudo reconocer la carpeta externa.");
                id=UUID.fromString(Files.readString(marca)).toString();
            }
        }
        registro.opciones=new Preferencias(f,cantidad,local,usb,id);
        String avisoAnterior=registro.aviso;
        registro.aviso="";
        try { registro.guardar(); }
        catch (IOException e) {
            registro.aviso=avisoAnterior;
            registro.opciones=anterior;
            throw e;
        }
        sincronizar();
    }

    public String nombreManual() { return "Multigrafica_Manual_"+FECHA.format(LocalDateTime.now(reloj))+".db"; }

    public synchronized Copia manual(Path destino) throws Exception {
        Path elegido=destino.toAbsolutePath().normalize();
        if (!elegido.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".db"))
            elegido=elegido.resolveSibling(elegido.getFileName()+".db");
        if (Files.exists(elegido,LinkOption.NOFOLLOW_LINKS) || registro.entradas.containsKey(elegido))
            throw new IOException("Ese nombre ya está en uso. Elegí otro para conservar ambos archivos.");
        if (!Files.isDirectory(elegido.getParent())) throw new IOException("La carpeta elegida no está disponible.");
        Copia c=crear(Tipo.MANUAL,elegido.getParent(),elegido);
        sincronizar();
        return registro.entradas.get(c.local());
    }

    private Copia crear(Tipo tipo,Path dir,Path nombre) throws Exception {
        var o=registro.opciones;
        var path=Respaldo.crear(base,dir,version);
        var datos=comprobar(path,prueba);
        String hash=huella(path);
        if (tipo==Tipo.AUTOMATICA) nombre=dir.resolve("Multigrafica_Auto_"+FECHA.format(LocalDateTime.now(reloj))+
                "_"+UUID.randomUUID().toString().substring(0,8)+".db");
        if (nombre!=null) path=Files.move(path,nombre);
        Path segundo=o.usb()==null?null:o.usb().resolve(path.getFileName());
        if (path.equals(segundo) || (segundo!=null && Files.exists(segundo) && Files.isSameFile(path,segundo))) segundo=null;
        var c=new Copia(path,tipo,reloj.instant(),hash,datos,segundo,o.identidad(),false,"");
        registro.entradas.put(path,c);
        if (tipo != Tipo.AUTOMATICA) diagnosticar(path);
        registro.guardar();
        return c;
    }

    /** Una escritura concurrente durante la copia deja la base pendiente para el siguiente ciclo. */
    public synchronized void programar(boolean inicio,boolean cierre) throws Exception {
        var o=registro.opciones;
        var f=o.frecuencia();
        if (inicio) anteriores();
        if (inicio || !historialRevisado) buscarProtegida();
        long intervalo=reloj.millis()-registro.ultimaHora;
        boolean vencida=f.horas>0 && (intervalo<0 || intervalo>=Duration.ofHours(f.horas).toMillis());
        if (f!=Frecuencia.MANUAL && (inicio || (cierre && f.alCerrar) || vencida || FALLO.equals(registro.aviso))) {
            try {
                String antes=cambios(base);
                var previa=registro.entradas.values().stream().filter(c->c.tipo()==Tipo.AUTOMATICA)
                        .reduce((a,b)->b).orElse(null);
                if (!antes.equals(registro.ultimaHuella) || previa==null || !previa.error().isEmpty()
                        || !Files.isRegularFile(previa.local()) || !previa.hash().equals(huella(previa.local()))) {
                    Path dir=o.carpeta();
                    boolean alternativa=!dir.equals(registro.directorio.resolve("automaticas")) && !Files.isDirectory(dir);
                    try {
                        if (alternativa) throw new IOException("Carpeta ausente.");
                        crear(Tipo.AUTOMATICA,dir,null);
                    } catch (IOException ex) {
                        if (dir.equals(registro.directorio.resolve("automaticas"))) throw ex;
                        crear(Tipo.AUTOMATICA,registro.directorio.resolve("automaticas"),null);
                        alternativa=true;
                    }
                    registro.ultimaHuella=antes.equals(cambios(base))?antes:"";
                    if (alternativa) registro.aviso="Se usó la carpeta local de emergencia. Revisá la configuración.";
                    else if (FALLO.equals(registro.aviso)) registro.aviso="";
                    registro.ultimaHora=reloj.millis();
                    registro.guardar();
                    limpiar();
                } else if (vencida || FALLO.equals(registro.aviso)) {
                    // Comprobar una vez por intervalo aunque no se haya creado otro archivo.
                    registro.ultimaHora=reloj.millis();
                    if (FALLO.equals(registro.aviso)) registro.aviso="";
                    registro.guardar();
                }
            } catch (Exception ex) {
                registro.aviso=FALLO;
                try { registro.guardar(); } catch (IOException ignored) { }
                throw ex;
            }
        }
        sincronizar();
    }

    private void anteriores() throws Exception {
        if (!Files.isDirectory(registro.directorio)) return;
        try (var files=Files.list(registro.directorio)) {
            for (Path p:files.filter(a->a.getFileName().toString().matches(
                    "Multigrafica_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}_v\\d+\\.\\d+\\.\\d+_[0-9a-f]{8}\\.db")).toList()) {
                if (registro.entradas.containsKey(p)) continue;
                try { registrar(p,Tipo.ACTUALIZACION); }
                catch (Exception ex) { registro.aviso="Hay una copia de actualización que no se pudo verificar."; }
            }
        }
    }
    public synchronized Copia importar(Path seleccion) throws Exception {
        var p=seleccion.toAbsolutePath().normalize();
        if (Files.isSameFile(base,p)) throw new IOException("Elegí un respaldo distinto de la base en uso.");
        if (registro.entradas.containsKey(p)) return verificarCopia(p);
        return registrar(p,Tipo.IMPORTADA);
    }

    private Copia registrar(Path p,Tipo tipo) throws Exception {
        var datos=comprobar(p,prueba);
        var c=new Copia(p,tipo,Files.getLastModifiedTime(p).toInstant(),huella(p),datos,null,"",false,"");
        registro.entradas.put(p,c);
        diagnosticar(p);
        registro.guardar();
        return c;
    }

    public synchronized Copia verificarCopia(Path p) throws Exception {
        var c=Objects.requireNonNull(registro.entradas.get(p));
        try {
            archivo(p);
            if (!huella(p).equals(c.hash()) || !comprobar(p,prueba).equals(c.totales()))
                throw new IOException("El archivo cambió desde la última verificación.");
        } catch (Exception ex) {
            revisiones.put(p,new Diagnostico(true,"Archivo no disponible o modificado."));
            registro.entradas.put(p,c.estado(c.enviada(),"La copia local no está disponible o cambió."));
            if (p.equals(protegida)) buscarProtegida();
            registro.guardar();
            throw ex;
        }
        boolean enviada=c.enviada();
        if (enviada && coincide(c.usb().getParent(),c.identidad())) {
            enviada=Files.isRegularFile(c.usb()) && c.hash().equals(huella(c.usb()));
        }
        var revisada=c.estado(enviada,"");
        registro.entradas.put(p,revisada);
        diagnosticar(p);
        if (c.tipo()==Tipo.AUTOMATICA) buscarProtegida();
        registro.guardar();
        return revisada;
    }

    public synchronized Revision revisar(Path p) throws Exception {
        var c=verificarCopia(p);
        String advertencia = validarParaRecuperar(p);
        String marca=cambios(base);
        try (var db=abrir(base,true);var st=db.createStatement()) {
            esquema(st,prueba,false);
            return new Revision(p,c.hash(),marca,totales(st),c.totales(),advertencia);
        }
    }

    public synchronized Copia recuperar(Revision revision) throws Exception {
        var c=registro.entradas.get(revision.archivo());
        if (c==null || !c.hash().equals(revision.hash())) throw new IOException("Volvé a seleccionar la copia.");
        return Recuperacion.aplicar(base,revision,prueba,
                ()->crear(Tipo.PREVIA,registro.directorio.resolve("antes-de-recuperar"),null));
    }

    /** Identifica la carpeta mediante una marca independiente de la letra que asigna Windows. */
    public synchronized void sincronizar() throws IOException {
        var o=registro.opciones;
        if (!disponible()) return;
        boolean hubo=false;
        for (var c:new ArrayList<>(registro.entradas.values())) {
            if (!c.pendiente() || !c.identidad().equals(o.identidad()) || !c.error().isEmpty()) continue;
            Path destino=o.usb().resolve(c.usb().getFileName());
            try {
                if (!disponible() || !Files.isRegularFile(c.local(),LinkOption.NOFOLLOW_LINKS)) continue;
                if (Files.exists(destino,LinkOption.NOFOLLOW_LINKS)) {
                    if (!Files.isRegularFile(destino,LinkOption.NOFOLLOW_LINKS)
                            || Files.isSameFile(destino,c.local()) || !huella(destino).equals(c.hash())) continue;
                } else {
                    Path tmp=Files.createTempFile(o.usb(),"copia-",".tmp");
                    try {
                        Files.copy(c.local(),tmp,StandardCopyOption.REPLACE_EXISTING);
                        if (!disponible() || !huella(tmp).equals(c.hash())) continue;
                        Files.move(tmp,destino);
                    } finally { Files.deleteIfExists(tmp); }
                }
                if (!comprobar(destino,prueba).equals(c.totales())) continue;
                var lista=new Copia(c.local(),c.tipo(),c.fecha(),c.hash(),c.totales(),destino,c.identidad(),true,"");
                registro.entradas.put(c.local(),lista);
                hubo=true;
            } catch (Exception ex) {
                // La copia local sigue siendo válida. El próximo ciclo vuelve a intentar el envío.
            }
        }
        if (hubo) { registro.guardar(); limpiar(); }
    }

    private boolean diagnosticar(Path archivo) {
        try {
            String advertencia = validarParaRecuperar(archivo);
            revisiones.put(archivo, new Diagnostico(false, advertencia));
            return advertencia.isEmpty();
        } catch (Exception ex) {
            String motivo = ex.getMessage();
            revisiones.put(archivo, new Diagnostico(true, ex instanceof java.sql.SQLException && motivo != null
                    && !motivo.isBlank() && !motivo.startsWith("[") ? motivo : "No se pudieron revisar los datos."));
            return false;
        }
    }

    // Recorrer de más reciente a más antigua, también al reiniciar o reconectar el USB.
    // La elegida protege únicamente a partir de una lectura nueva del archivo real.
    private void buscarProtegida() {
        historialRevisado = true;
        protegida = null;
        for (var c : historial()) {
            if (c.tipo()!=Tipo.AUTOMATICA) continue;
            Path p = c.local();
            try {
                if (c.error().isBlank() && comprobar(p,prueba).equals(c.totales())
                        && huella(p).equals(c.hash())) {
                    if (diagnosticar(p)) {
                        protegida = p;
                        return;
                    }
                    continue;
                }
            } catch (Exception ex) {
                // Una unidad desconectada o un error de lectura nunca habilitan el borrado.
            }
            String error = "No se pudo verificar el archivo. Volvé a verificarlo.";
            revisiones.put(p,new Diagnostico(true,error));
            if (c.error().isBlank()) registro.entradas.put(p,c.estado(c.enviada(),error));
        }
    }

    private void limpiar() throws IOException {
        buscarProtegida();
        if (protegida == null) return;
        int n=0;
        for (var c:historial()) {
            if (c.tipo()!=Tipo.AUTOMATICA || !c.error().isBlank() || c.pendiente()) continue;
            Path p=c.local();
            if (!p.getFileName().toString().matches("Multigrafica_Auto_\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d_[0-9a-f]{8}\\.db"))
                continue;
            try {
                if (!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS) || !huella(p).equals(c.hash())) continue;
                if (++n<=registro.opciones.conservar() || p.equals(protegida)) continue;
                archivo(p);
                Files.delete(p);
                registro.entradas.remove(p);
                revisiones.remove(p);
            } catch (Exception ex) {
                registro.aviso="No se pudo completar la limpieza de copias automáticas.";
            }
        }
        registro.guardar();
    }
}
