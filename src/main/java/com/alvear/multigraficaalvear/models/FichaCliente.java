package com.alvear.multigraficaalvear.models;

import java.util.Objects;

/** Copia inmutable para editar y deshacer sin modificar el cliente que está en pantalla. */
public record FichaCliente(int id, String nombre, String encargado, String telefono,
                           String alternativo, String cuit, String correo) {
    public static FichaCliente de(Cliente c) {
        return new FichaCliente(c.getId(), c.getNombreEmpresa(), c.getEncargado(), c.getTelefono(),
                c.getTelefonoAlternativo(), c.getCuit(), c.getCorreo());
    }

    public FichaCliente conId(int numero) {
        return new FichaCliente(numero, nombre, encargado, telefono, alternativo, cuit, correo);
    }

    public static String digitos(String valor) {
        return valor == null ? "" : valor.replaceAll("[^0-9]", "");
    }

    public static String texto(String valor) {
        return Objects.toString(valor, "").strip();
    }

    // No obligar a corregir datos históricos al modificar otro campo.
    private static String campo(String valor, String anterior) {
        return texto(valor).equals(texto(anterior)) ? anterior : texto(valor);
    }

    public FichaCliente validar(FichaCliente anterior) {
        if (texto(nombre).isEmpty()) throw new IllegalArgumentException("Ingresá el nombre o la empresa.");
        FichaCliente base = anterior == null ? new FichaCliente(0, null, null, null, null, null, null) : anterior;
        String fiscal = campo(cuit, base.cuit);
        if (texto(fiscal).isEmpty()) fiscal = null;
        else if (!Objects.equals(fiscal, base.cuit)) {
            String n = digitos(fiscal);
            if (!fiscal.matches("[0-9 .-]+") || n.length() != 11)
                throw new IllegalArgumentException("Ingresá los 11 dígitos del CUIT o dejá el campo vacío.");
            fiscal = n.substring(0, 2) + "-" + n.substring(2, 10) + "-" + n.substring(10);
        }
        String email = campo(correo, base.correo);
        if (!texto(email).isEmpty() && !Objects.equals(email, base.correo)
                && !email.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+"))
            throw new IllegalArgumentException("Revisá el correo electrónico o dejá el campo vacío.");
        return new FichaCliente(id, campo(nombre, base.nombre), campo(encargado, base.encargado),
                campo(telefono, base.telefono), campo(alternativo, base.alternativo), fiscal, email);
    }
}
