package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.clientes.HistorialClientes.Cambio;
import com.alvear.multigraficaalvear.models.FichaCliente;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

public final class ServicioClientes {
    private final RepositorioClientes repositorio;
    private final HistorialClientes historial = new HistorialClientes();

    public ServicioClientes(RepositorioClientes repositorio) {
        this.repositorio = repositorio;
    }

    public List<ConsultaClientes.Entrada> consultar() throws SQLException {
        return ConsultaClientes.agrupar(repositorio.listar(), repositorio.ventas());
    }

    public Cambio guardar(FichaCliente anterior, FichaCliente propuesta) throws SQLException {
        if (propuesta != null && propuesta.id() != (anterior == null ? 0 : anterior.id()))
            throw new IllegalArgumentException("La ficha no corresponde al cliente.");
        FichaCliente nueva = propuesta == null ? null : ReglasCliente.validar(propuesta, anterior);
        if (Objects.equals(anterior, nueva)) return null;
        var cambio = new Cambio(anterior, repositorio.aplicar(anterior, nueva));
        historial.registrar(cambio);
        return cambio;
    }

    public List<Cambio> cambios() { return historial.cambios(); }
    public boolean esUltimo(Cambio cambio) { return historial.esUltimo(cambio); }

    public void deshacer(Cambio cambio) throws SQLException {
        if (!esUltimo(cambio)) throw new IllegalArgumentException("Deshacé primero el último cambio de este cliente.");
        repositorio.aplicar(cambio.despues(), cambio.antes());
        historial.quitar(cambio);
    }
}
