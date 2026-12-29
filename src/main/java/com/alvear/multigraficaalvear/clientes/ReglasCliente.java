package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.utils.TextoBusqueda;

import java.util.Objects;

import static com.alvear.multigraficaalvear.models.FichaCliente.digitos;
import static com.alvear.multigraficaalvear.models.FichaCliente.texto;

public final class ReglasCliente {
    private static final FichaCliente VACIA = new FichaCliente(0, null, null, null, null, null, null);

    private ReglasCliente() {}

    // Preservar datos históricos sin obligar a corregir campos ajenos a la edición.
    private static String campo(String valor, String anterior) {
        return texto(valor).equals(texto(anterior)) ? anterior : texto(valor);
    }

    public static FichaCliente validar(FichaCliente propuesta, FichaCliente anterior) {
        if (TextoBusqueda.nombre(propuesta.nombre()).isEmpty())
            throw new IllegalArgumentException("Ingresá el nombre o la empresa.");
        FichaCliente base = anterior == null ? VACIA : anterior;
        String fiscal = campo(propuesta.cuit(), base.cuit());
        if (texto(fiscal).isEmpty()) fiscal = null;
        else if (!Objects.equals(fiscal, base.cuit())) {
            String n = digitos(fiscal);
            if (!fiscal.matches("[0-9 .-]+") || n.length() != 11)
                throw new IllegalArgumentException("Ingresá los 11 dígitos del CUIT o dejá el campo vacío.");
            fiscal = n.substring(0, 2) + "-" + n.substring(2, 10) + "-" + n.substring(10);
        }
        String email = campo(propuesta.correo(), base.correo());
        if (!texto(email).isEmpty() && !Objects.equals(email, base.correo())
                && !email.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+"))
            throw new IllegalArgumentException("Revisá el correo electrónico o dejá el campo vacío.");
        return new FichaCliente(propuesta.id(), campo(propuesta.nombre(), base.nombre()),
                campo(propuesta.encargado(), base.encargado()), campo(propuesta.telefono(), base.telefono()),
                campo(propuesta.alternativo(), base.alternativo()), fiscal, email);
    }
}
