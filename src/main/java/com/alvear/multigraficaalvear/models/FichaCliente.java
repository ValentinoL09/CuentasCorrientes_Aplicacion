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
}
