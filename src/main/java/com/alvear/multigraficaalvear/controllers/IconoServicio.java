package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.servicios.ConsultaServicios;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

import java.util.List;
import java.util.regex.Pattern;

/** Banco compartido por el catálogo y la venta. La base guarda solo la clave manual. */
enum IconoServicio {
    VEHICULO("vehiculo", "Vehículo", "tono1", "vehicul|\\bautos?\\b|camion|\\bmoto\\b|flota",
            "M3 10l2.4-5A1.8 1.8 0 0 1 7 4h10a1.8 1.8 0 0 1 1.6 1l2.4 5m-18 0H2m19 0h1M5 10h14a3 3 0 0 1 3 3v4a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-4a3 3 0 0 1 3-3ZM4 18v2m16-2v2M6 14h2m8 0h2"),
    VIDRIERA("vidriera", "Vidriera", "tono1", "vidrier|escaparat|ventanal|cristal|esmerilad",
            "M3 10v11h18V10M2 8l2-5h16l2 5q-3 4-5 0-2 4-5 0-2 4-5 0-2 4-5 0Zm5 0 1-5m4 5V3m5 5-1-5M15 11v10m-9-5 2-2m0 4 4-4"),
    VINILO("vinilo", "Vinilo", "tono1", "vinil|plote|\\bfilm\\b",
            "M18 3H7Q3 3 3 7v10q0 4 4 4h10V6a2.6 2.6 0 1 1 5 1h-5M3 17a3 3 0 0 1 6 0v3.8m0-4h8M7 11l4-4"),
    CALCO("calco", "Calco", "tono1", "calco|calca|sticker|adhesiv",
            "M21 12A9 9 0 1 0 12 21q3 0 6-3t3-6Zm-.3 1H16a3 3 0 0 0-3 3v4.7M7 9h.01m5 0h.01m-5 4q1.5 1.5 3 1"),
    CORTE("corte", "Corte", "tono1", "corte|troquel|guillot",
            "M8.5 7.5a3 3 0 1 1-6 0 3 3 0 0 1 6 0Zm0 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0ZM8 9l13 10M8 16 21 4m-9 8h.01"),
    IMAN("iman", "Imán", "tono1", "\\biman|magnet",
            "M4 3h5v10a3 3 0 0 0 6 0V3h5v10a8 8 0 0 1-16 0ZM4 8h5m6 0h5"),
    CARTEL("cartel", "Cartel", "tono2", "cartel|fachada|rotul",
            "M2 4h20v13H2zM6 17v4m12-4v4M6 13l3-3 3 3 3-4 3 4M6 7h.1"),
    CORPOREAS("corporeas", "Corpóreas", "tono2", "letra|corpore|volumetr",
            "M2 20 8.6 4h4.6l6.4 16h-4.2l-1.3-3.7H7.5L6 20ZM9 13h3.8l-1.9-5ZM13.2 4l3 2L22 20h-2.4"),
    LUMINOSO("luminoso", "Luminoso", "tono2", "retroilu|luminos|\\bluz\\b|ilumin|\\bleds?\\b|neon",
            "M3 7h18v11H3zM6 13h2m3 0h2m3 0h2M12 4V2M5 4 3 2.5m16 1.5 2-1.5M12 20v2m-7-2-2 1.5M19 20l2 1.5"),
    SENALETICA("senaletica", "Señalética", "tono2", "senal|indicad|direccional",
            "M12 2v2m0 5v3m0 5v5M3 4h15l3 2.5L18 9H3Zm18 8H6l-3 2.5L6 17h15Z"),
    LONA("lona", "Lona", "tono2", "lona|pancarta|pasacalle|banner",
            "M2 5h20v14H2zM5 8h.1m13.8 0h.1M5 16h.1m13.8 0h.1M9 14l2-4 3 4"),
    BANDERA("bandera", "Bandera", "tono2", "bander",
            "M4 22V3m0 1q4-3 8-.5t8-.5v11q-4 3-8 .5t-8 .5"),
    IMPRESION("impresion", "Impresión", "tono0", "impres|copias?\\b|plotter",
            "M6 8V3h12v5M6 17H2v-6a3 3 0 0 1 3-3h14a3 3 0 0 1 3 3v6h-4M6 14h12v7H6Zm11-3h1m-9 6.5h6"),
    TARJETAS("tarjetas", "Tarjetas", "tono0", "tarjet|credencial",
            "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2ZM10 10a2 2 0 1 1-4 0 2 2 0 1 1 4 0Zm-5 6q3-4 6 0m3-6h4m-4 4h3"),
    ETIQUETAS("etiquetas", "Etiquetas", "tono0", "etiquet|marbete",
            "M3 3h9l9 9a1.8 1.8 0 0 1 0 2.4L14.4 21a1.8 1.8 0 0 1-2.4 0l-9-9ZM10 8a2 2 0 1 1-4 0 2 2 0 1 1 4 0Z"),
    FOLLETOS("folletos", "Folletos", "tono0", "follet|diptic|triptic|volante|flyer",
            "M2 5l6-2.5L16 5l6-2.5V19l-6 2.5L8 19l-6 2.5ZM8 2.5V19m8-14v16.5m-5-13 2 .6m-2 3 2 .6"),
    MENU("menu", "Menú", "tono0", "\\bmenu|\\bcarta\\b|talonar|anillad",
            "M5 4h14a1 1 0 0 1 1 1v16H4V5a1 1 0 0 1 1-1Zm3-2v4m8-4v4M8 10h8m-8 4h5m3 0h.1M8 17h5m3 0h.1"),
    ENVASES("envases", "Envases", "tono0", "envase|caja|packaging|embalaj",
            "M2.5 7 12 2l9.5 5v10L12 22l-9.5-5ZM2.5 7 12 12l9.5-5M12 12v10M7.5 4.5l9 5V13"),
    DISENO("diseno", "Diseño", "tono3", "disen|\\blogo|vector|ilustr",
            "M3 21 7 8l10-4 3 3-4 10ZM3 21l7-7m4-2a2 2 0 1 1-4 0 2 2 0 1 1 4 0ZM14 5l5 5"),
    ARCHIVO("archivo", "Archivo", "tono3", "archivo|adaptaci|documento|preprensa",
            "M5 2h9l5 5v15H5ZM14 2v6h5m-10 5h6m-6 4h4"),
    COLOR("color", "Color", "tono3", "\\bcolor|pintur|tinta",
            "M12 2a10 10 0 1 0 0 20c5 0-1-6 4-6 3.5 0 6-1.5 6-5 0-5-4.7-9-10-9ZM7.5 9a.8.8 0 1 1-1.6 0 .8.8 0 1 1 1.6 0ZM13 6.5a.8.8 0 1 1-1.6 0 .8.8 0 1 1 1.6 0ZM18.5 9.5a.8.8 0 1 1-1.6 0 .8.8 0 1 1 1.6 0ZM8 15a.8.8 0 1 1-1.6 0 .8.8 0 1 1 1.6 0Z"),
    COLOCACION("colocacion", "Colocación", "tono4", "coloc|instal|montaj|altura",
            "M4 22 8 2m8 20 4-20M7.4 5h12M6.6 9h12M5.8 13h12M5 17h12"),
    MEDICION("medicion", "Medición", "tono4", "\\bmedicion|\\bmedir|toma de medidas|releva",
            "M2 16 16 2l6 6L8 22ZM6 12l3 3m0-6 2 2m1-5 3 3m0-6 2 2"),
    GENERAL("general", "General", "general", "",
            "M12 2 2 7l10 5 10-5ZM2 12l10 5 10-5M2 17l10 5 10-5");

    // La primera coincidencia gana. Por ejemplo, "Etiquetas para cajas" usa Etiquetas.
    private static final List<IconoServicio> PRIORIDAD = List.of(
            ETIQUETAS, TARJETAS, VIDRIERA, VEHICULO, CORPOREAS, LUMINOSO, SENALETICA,
            BANDERA, LONA, IMAN, CALCO, FOLLETOS, MENU, ENVASES, ARCHIVO, MEDICION,
            COLOCACION, CORTE, DISENO, COLOR, CARTEL, VINILO, IMPRESION);

    final String clave;
    final String nombre;
    private final String tono;
    private final Pattern palabras;
    private final String vector;

    IconoServicio(String clave, String nombre, String tono, String palabras, String vector) {
        this.clave = clave;
        this.nombre = nombre;
        this.tono = tono;
        this.palabras = Pattern.compile(palabras);
        this.vector = vector;
    }

    static IconoServicio detectar(String texto) {
        String s = ConsultaServicios.clave(texto);
        if (s.isEmpty()) return null;
        if (s.contains("vinilo de corte") || s.contains("vinilos de corte")) return VINILO;
        for (var icono : PRIORIDAD) if (icono.palabras.matcher(s).find()) return icono;
        return null;
    }

    static IconoServicio buscar(String clave) {
        if (clave != null) for (var icono : values()) if (icono.clave.equals(clave)) return icono;
        return null;
    }

    static String descripcion(String clave) {
        var fijo = buscar(clave);
        return fijo == null ? "automático" : fijo.nombre;
    }

    static IconoServicio resolver(String manual, String nombre, String categoria) {
        var fijo = buscar(manual);
        if (fijo != null) return fijo;
        var especifico = detectar(nombre);
        if (especifico != null) return especifico;
        var rubro = detectar(categoria);
        return rubro == null ? GENERAL : rubro;
    }

    StackPane dibujo() {
        var trazo = new SVGPath();
        trazo.setContent(vector);
        trazo.getStyleClass().add("trazo");
        var caja = new StackPane(trazo);
        caja.getStyleClass().addAll("dibujo", tono, "servicio-" + clave);
        caja.setAccessibleText(nombre);
        return caja;
    }
}
