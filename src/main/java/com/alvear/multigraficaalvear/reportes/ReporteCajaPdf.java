package com.alvear.multigraficaalvear.reportes;

import com.alvear.multigraficaalvear.caja.Cierre;
import com.alvear.multigraficaalvear.caja.Cierre.*;
import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.*;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Informe A4 de caja. No consulta la base y no recibe el filtro de la tabla. */
public final class ReporteCajaPdf {
    private static final String RECURSOS = "/com/alvear/multigraficaalvear/";
    private static final Locale AR = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter CORTA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter LARGA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", AR);
    private static final DateTimeFormatter EMISION = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");
    private static final BaseColor TINTA = new BaseColor(0xFF231D35), OSCURO = new BaseColor(0xFF32194F),
            VIOLETA = new BaseColor(0xFF6234C6), GRIS = new BaseColor(0xFF645F77), LINEA = new BaseColor(0xFFE2DEED),
            FONDO = new BaseColor(0xFFF6F4FC), VERDE = new BaseColor(0xFF087864), OCRE = new BaseColor(0xFFA55110);
    private static final float IZQ = 36, DER = 559, ANCHO = DER - IZQ, FIN = 769;
    private final Document documento = new Document(PageSize.A4);
    private final LocalDate inicio, fin;
    private final boolean diario, prueba;
    private final Cierre cierre;
    private final DetalleCaja datos;
    private final LocalDateTime emision = LocalDateTime.now();
    private final BaseFont normal, negrita;
    private final Image logo;
    private final String lapso;
    private final NumberFormat importes = NumberFormat.getNumberInstance(AR);
    private PdfContentByte lienzo;
    private PdfTemplate paginas;
    private int pagina;
    private float y;

    private ReporteCajaPdf(LocalDate inicio, LocalDate fin, Cierre cierre, boolean prueba)
            throws IOException, DocumentException {
        this.inicio = inicio;
        this.fin = fin;
        this.cierre = cierre;
        this.prueba = prueba;
        diario = inicio.equals(fin);
        lapso = diario ? "del día" : "del período";
        datos = DetalleCaja.de(cierre, inicio, fin);
        normal = fuente("Inter_400Regular.ttf");
        negrita = fuente("Inter_700Bold.ttf");
        logo = Image.getInstance(recurso("images/logo.jpg"));
    }

    private static byte[] recurso(String nombre) throws IOException {
        try (var in = ReporteCajaPdf.class.getResourceAsStream(RECURSOS + nombre)) {
            if (in == null) throw new IOException("No se encontró " + nombre);
            return in.readAllBytes();
        }
    }

    private static BaseFont fuente(String archivo) throws IOException, DocumentException {
        return BaseFont.createFont(archivo, BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                false, recurso("fonts/" + archivo), null);
    }

    private static String nombre(LocalDate inicio, LocalDate fin) {
        return "Reporte_Caja_" + inicio + "_al_" + fin + ".pdf";
    }

    private static String numerado(String nombre, int numero) {
        if (numero == 1) return nombre;
        int punto = nombre.length() - 4;
        return nombre.substring(0, punto) + " (" + numero + ")" + nombre.substring(punto);
    }

    public static String nombreSugerido(Path carpeta, LocalDate inicio, LocalDate fin) {
        String base = nombre(inicio, fin);
        if (carpeta == null) return base;
        int numero = 1;
        String candidato = base;
        while (Files.exists(carpeta.resolve(candidato), LinkOption.NOFOLLOW_LINKS)) {
            candidato = numerado(base, ++numero);
        }
        return candidato;
    }

    public static Path guardar(Path carpeta, LocalDate inicio, LocalDate fin, Cierre cierre, boolean prueba)
            throws IOException, DocumentException {
        return guardarEn(carpeta.resolve(nombre(inicio, fin)), inicio, fin, cierre, prueba);
    }

    /** Publica únicamente el PDF terminado en la carpeta elegida y conserva los archivos anteriores. */
    public static Path guardarEn(Path archivo, LocalDate inicio, LocalDate fin, Cierre cierre, boolean prueba)
            throws IOException, DocumentException {
        Path destino = archivo.toAbsolutePath();
        if (destino.getFileName() == null || Files.isDirectory(destino)) {
            throw new IllegalArgumentException("Elegí un nombre para el informe.");
        }
        String base = destino.getFileName().toString().strip();
        if (base.isBlank() || base.equalsIgnoreCase(".pdf")) {
            throw new IllegalArgumentException("Escribí un nombre antes de la extensión .pdf.");
        }
        if (!base.toLowerCase(Locale.ROOT).endsWith(".pdf")) base += ".pdf";
        Path carpeta = destino.getParent();
        var informe = new ReporteCajaPdf(inicio, fin, cierre, prueba);
        Path temporal = Files.createTempFile(carpeta, ".caja-", ".tmp");
        try {
            try (OutputStream salida = Files.newOutputStream(temporal)) {
                informe.escribir(salida);
            }
            for (int i = 1; ; i++) {
                try {
                    return Files.move(temporal, carpeta.resolve(numerado(base, i)));
                } catch (FileAlreadyExistsException ocupado) {
                    // La lista de archivos puede haber cambiado desde que se abrió el selector.
                }
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private void escribir(OutputStream salida) throws DocumentException {
        var writer = PdfWriter.getInstance(documento, salida);
        documento.addTitle("Multigráfica Alvear | Detalle de caja | " + periodo());
        documento.addAuthor("Multigráfica Alvear");
        documento.open();
        try {
            lienzo = writer.getDirectContent();
            paginas = lienzo.createTemplate(32, 15);
            pagina();
            portada();
            ventas();
            anteriores();
            total();
            paginas.beginText();
            paginas.setFontAndSize(negrita, 8.5f);
            paginas.setColorFill(GRIS);
            paginas.setTextMatrix(0, 3);
            paginas.showText(Integer.toString(pagina));
            paginas.endText();
        } finally {
            documento.close();
        }
    }

    private String periodo() {
        if (!diario) return FECHA.format(inicio) + " al " + FECHA.format(fin);
        String dia = LARGA.format(fin);
        return dia.substring(0, 1).toUpperCase(AR) + dia.substring(1);
    }

    private String pesos(long centavos) {
        importes.setMinimumFractionDigits(centavos % 100 == 0 ? 0 : 2);
        return "$ " + importes.format(BigDecimal.valueOf(centavos, 2));
    }

    private static String cantidad(int n, String uno, String varios) {
        return n + " " + (n == 1 ? uno : varios);
    }

    private void pagina() throws DocumentException {
        if (pagina++ > 0) documento.newPage();
        lienzo.saveState();
        lienzo.roundRectangle(IZQ, alto(63), 32, 32, 7);
        lienzo.clip();
        lienzo.newPath();
        lienzo.addImage(logo, 32, 0, 0, 32, IZQ, alto(63));
        lienzo.restoreState();
        rotulo(78, 46, "Multigráfica", 14.4f, TINTA);
        rotulo(78, 60, "A L V E A R", 8, VIOLETA);
        derecha(DER, 45, "CAJA DIARIA", 9.8f, VIOLETA, negrita, 250);
        derecha(DER, 61, periodo(), 9.8f, GRIS, normal, 300);
        regla(79, OSCURO, 1.6f);
        regla(782, LINEA, .7f);
        texto(IZQ, 800, "Emitido el " + EMISION.format(emision) + "  ·  Pesos argentinos (ARS)", 8.5f, GRIS);
        float espacio = negrita.getWidthPoint("000", 8.5f);
        derecha(DER - espacio, 800, "Página " + pagina + " de ", 8.5f, GRIS, negrita, 145);
        lienzo.addTemplate(paginas, DER - espacio, alto(803));
        if (prueba) texto(IZQ, 816, "Muestra con datos ficticios", 8.2f, GRIS);
        derecha(DER, 816, "Multigráfica Alvear", 8.2f, GRIS, normal, 160);
        y = 110;
    }

    private void portada() {
        rotulo(IZQ, 115, "Detalle de movimientos", 23, OSCURO);
        String nVentas = cantidad(cierre.cantidad(), "venta", "ventas");
        texto(IZQ, 136, nVentas + "     ·     " + cantidad(datos.cantidadPagos(), "cobro", "cobros")
                + "     ·     Todos los movimientos " + lapso, 9.8f, GRIS);
        tarjeta(0, "Total vendido", cierre.vendido(), nVentas + " " + lapso, OSCURO);
        tarjeta(1, "Pendiente al cierre", cierre.pendiente(), "De las ventas " + lapso, OCRE);
        tarjeta(2, "Total cobrado", cierre.cobrado(), cierre.anteriores() == 0
                ? "Sin cobros de ventas anteriores" : "Incluye ventas anteriores", VIOLETA);
        y = 269;
    }

    private void tarjeta(int i, String nombre, long monto, String nota, BaseColor color) {
        float ancho = (ANCHO - 18) / 3, x = IZQ + i * (ancho + 9);
        caja(x, 156, ancho, 77, 8, i == 2 ? new BaseColor(0xFFF2EDFC) : BaseColor.WHITE,
                i == 2 ? new BaseColor(0xFFD9CCF5) : LINEA);
        rotulo(x + 12, 176, nombre, 9.3f, i == 2 ? VIOLETA : GRIS);
        ajustar(x + 12, 201, pesos(monto), 18.8f, color, negrita, ancho - 24, false);
        texto(x + 12, 220, nota, 8.5f, GRIS);
    }

    private void cabecera(boolean anteriores, boolean continuacion) {
        String titulo = anteriores ? "Cobros de ventas anteriores" : diario
                ? "Ventas del " + CORTA.format(fin) : "Ventas del período";
        String nota = anteriores
                ? cantidad(datos.anteriores().size(), "pago", "pagos") + (diario ? " del " + CORTA.format(fin) : " del período")
                : cantidad(datos.saldadas(), "saldada", "saldadas") + "  ·  "
                + cantidad(datos.parciales(), "parcial", "parciales") + "  ·  " + datos.sinPagos() + " sin pagos";
        rotulo(IZQ, y, titulo, 14, OSCURO);
        derecha(DER, y, continuacion ? "Continuación" : nota, 9.1f, GRIS, normal, 290);
        caja(IZQ, y + 13, ANCHO, 24, 5, FONDO, null);
        rotulo(45, y + 28, "Venta", 8.6f, GRIS);
        rotulo(anteriores || !diario ? 116 : 95, y + 28, "Cliente y trabajo", 8.6f, GRIS);
        rotulo(anteriores ? 276 : 257, y + 28, "Pago", 8.6f, GRIS);
        derecha(anteriores ? 408 : 383, y + 28, anteriores ? "Saldo previo" : "Vendido", 8.6f, GRIS, negrita, 76);
        derecha(anteriores ? 475 : 464, y + 28, "Cobrado", 8.6f, GRIS, negrita, 60);
        derecha(550, y + 28, anteriores ? "Saldo final" : "Pendiente", 8.6f, GRIS, negrita, 68);
        y += 37;
    }

    private void ventas() throws DocumentException {
        cabecera(false, false);
        if (datos.ventas().isEmpty()) {
            texto(45, y + 24, "No se registraron ventas en estas fechas.", 10, GRIS);
            y += 41;
        }
        for (int i = 0; i < datos.ventas().size(); i++) {
            var v = datos.ventas().get(i);
            int reserva = datos.anteriores().isEmpty() ? 147 : 30;
            fila(v, null, i + 1 == datos.ventas().size() ? reserva : 0);
        }
        caja(IZQ, y, ANCHO, 30, 4, FONDO, null);
        rotulo(45, y + 19, "Totales de las ventas " + lapso, 9.6f, OSCURO);
        derecha(383, y + 19, pesos(cierre.vendido()), 10.2f, OSCURO, negrita, 90);
        derecha(464, y + 19, pesos(cierre.propio()), 10.2f, VERDE, negrita, 75);
        derecha(550, y + 19, pesos(cierre.pendiente()), 10.2f, OCRE, negrita, 80);
        y += 67;
    }

    private void anteriores() throws DocumentException {
        var cobros = datos.anteriores();
        if (cobros.isEmpty()) {
            if (y + 78 > FIN) pagina();
            texto(IZQ, y, "No hubo cobros de ventas anteriores en estas fechas.", 10, GRIS);
            y += 22;
            return;
        }
        // Si entran juntas en otra página, evitar separar dos o tres cobranzas breves.
        int minimo = cobros.size() <= 3 ? 43 * cobros.size() + 90 : 86;
        if (y + 37 + minimo > FIN) pagina();
        cabecera(true, false);
        for (int i = 0; i < cobros.size(); i++) {
            var cobro = cobros.get(i);
            fila(cobro.venta(), cobro, i + 1 == cobros.size() ? 90 : 0);
        }
        texto(IZQ, y + 18, "Los saldos de ventas anteriores se muestran por separado del pendiente " + lapso + ".", 8.9f, GRIS);
        y += 41;
    }

    private void total() throws DocumentException {
        if (y + 45 > FIN) pagina();
        regla(y, OSCURO, 1.25f);
        rotulo(IZQ, y + 23, diario ? "Total cobrado el " + CORTA.format(fin) : "Total cobrado del período", 12.2f, OSCURO);
        derecha(DER, y + 28, pesos(cierre.cobrado()), 20, OSCURO, negrita, 280);
        ajustar(IZQ, y + 42, pesos(cierre.propio()) + " de ventas " + lapso + "  +  "
                + pesos(cierre.anteriores()) + " de ventas anteriores", 9.5f, GRIS, normal, ANCHO, false);
    }

    private static String referencia(Abono a) {
        return a.anticipoHistorico() ? "Anticipo" : "Pago #" + a.id();
    }

    private record Linea(String texto, boolean titulo) {}

    // Cada fila crece según el trabajo y la cantidad de pagos. Si una sola fila
    // excede la página, repetir su referencia, sin volver a imprimir los montos.
    private void fila(VentaAlCierre v, DetalleCaja.Cobro anterior, int reserva) throws DocumentException {
        boolean previa = anterior != null;
        boolean conFecha = previa || !diario;
        float clienteX = conFecha ? 116 : 95;
        float pagoX = previa ? 276 : 257;
        var detalle = new ArrayList<Linea>();
        envolver(detalle, v.cliente(), true, pagoX - clienteX - 7);
        envolver(detalle, v.detalle(), false, pagoX - clienteX - 7);
        List<Abono> pagos = previa ? List.of(anterior.pago()) : v.abonos();
        if (pagos.size() > 1) {
            for (var a : pagos) {
                envolver(detalle, referencia(a) + " · " + (inicio.getYear() == fin.getYear() ? CORTA : FECHA).format(a.fecha()) + " · " + pesos(a.monto()),
                        false, pagoX - clienteX - 7);
            }
        }
        int desde = 0;
        while (desde < detalle.size()) {
            int hasta = Math.min(desde + 35, detalle.size());
            boolean ultima = hasta == detalle.size();
            float altura = Math.max(43, 17 + 13 * (hasta - desde));
            if (y + altura + (ultima ? reserva : 0) > FIN) {
                pagina();
                cabecera(previa, true);
            }
            float medio = y + 25;
            ajustar(45, y + (conFecha ? 18 : 25), "#" + v.id(), 9.7f, VIOLETA, negrita, clienteX - 50, false);
            if (conFecha) texto(45, y + 31, FECHA.format(v.fecha()), 8.5f, GRIS);
            for (int i = desde; i < hasta; i++) {
                Linea l = detalle.get(i);
                float pos = y + (hasta - desde == 1 ? 25 : 18) + (i - desde) * 13;
                if (l.titulo()) rotulo(clienteX, pos, l.texto(), 10, TINTA);
                else texto(clienteX, pos, l.texto(), 8.8f, GRIS);
            }
            if (desde == 0) {
                String ref = pagos.isEmpty() ? "Sin pagos" : pagos.size() == 1
                        ? referencia(pagos.get(0)) : pagos.size() + " pagos";
                boolean fechaPago = !diario && pagos.size() == 1;
                ajustar(pagoX, y + (fechaPago ? 18 : 25), ref, 9, GRIS, normal, 59, false);
                if (fechaPago) texto(pagoX, y + 31, FECHA.format(pagos.get(0).fecha()), 8.2f, GRIS);
                if (previa) {
                    derecha(408, medio, pesos(anterior.previo()), 9.7f, TINTA, normal, 67);
                    derecha(475, medio, pesos(anterior.pago().monto()), 9.7f, VERDE, negrita, 62);
                    derecha(550, medio, pesos(anterior.saldo()), 9.7f, TINTA, normal, 68);
                } else {
                    derecha(383, medio, pesos(v.total()), 9.9f, TINTA, normal, 61);
                    derecha(464, medio, pesos(v.total() - v.saldo()), 9.9f, TINTA, normal, 75);
                    derecha(550, medio, pesos(v.saldo()), 9.9f, v.saldo() > 0 ? OCRE : GRIS,
                            v.saldo() > 0 ? negrita : normal, 80);
                }
            }
            y += altura;
            regla(y, LINEA, .7f);
            desde = hasta;
        }
    }

    private void envolver(List<Linea> lineas, String original, boolean titulo, float ancho) {
        if (original == null || original.isBlank()) return;
        var fuente = titulo ? negrita : normal;
        float cuerpo = titulo ? 10 : 8.8f;
        String s = original.strip().replaceAll("\\s+", " ");
        for (int inicio = 0; inicio < s.length();) {
            int corte = inicio, espacio = -1;
            float anchoLinea = 0;
            while (corte < s.length()) {
                int cp = s.codePointAt(corte);
                anchoLinea += fuente.getWidthPoint(cp, cuerpo);
                if (anchoLinea > ancho && corte > inicio) break;
                if (cp == ' ') espacio = corte;
                corte += Character.charCount(cp);
            }
            if (corte < s.length() && s.charAt(corte) != ' ' && espacio > inicio) corte = espacio;
            lineas.add(new Linea(s.substring(inicio, corte), titulo));
            inicio = corte;
            while (inicio < s.length() && s.charAt(inicio) == ' ') inicio++;
        }
    }

    private static float alto(float y) { return PageSize.A4.getHeight() - y; }

    private void texto(float x, float y, String s, float tam, BaseColor color) {
        ajustar(x, y, s, tam, color, normal, ANCHO, false);
    }

    private void rotulo(float x, float y, String s, float tam, BaseColor color) {
        ajustar(x, y, s, tam, color, negrita, ANCHO, false);
    }

    private void derecha(float x, float y, String s, float tam, BaseColor color, BaseFont fuente, float ancho) {
        ajustar(x, y, s, tam, color, fuente, ancho, true);
    }

    private void ajustar(float x, float y, String s, float tam, BaseColor color, BaseFont fuente, float ancho, boolean derecha) {
        float w = fuente.getWidthPoint(s, tam);
        if (w > ancho) tam *= ancho / w;
        lienzo.beginText();
        lienzo.setFontAndSize(fuente, tam);
        lienzo.setColorFill(color);
        lienzo.setTextMatrix(derecha ? x - fuente.getWidthPoint(s, tam) : x, alto(y));
        lienzo.showText(s);
        lienzo.endText();
    }

    private void regla(float y, BaseColor color, float grosor) {
        lienzo.setLineWidth(grosor);
        lienzo.setColorStroke(color);
        lienzo.moveTo(IZQ, alto(y));
        lienzo.lineTo(DER, alto(y));
        lienzo.stroke();
    }

    private void caja(float x, float y, float w, float h, float radio, BaseColor fondo, BaseColor borde) {
        lienzo.setColorFill(fondo);
        lienzo.roundRectangle(x, alto(y + h), w, h, radio);
        if (borde == null) lienzo.fill();
        else {
            lienzo.setLineWidth(.72f);
            lienzo.setColorStroke(borde);
            lienzo.fillStroke();
        }
    }
}
