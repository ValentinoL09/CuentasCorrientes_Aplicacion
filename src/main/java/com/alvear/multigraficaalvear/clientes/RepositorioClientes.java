package com.alvear.multigraficaalvear.clientes;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.FichaCliente;
import com.alvear.multigraficaalvear.models.Venta;

import java.sql.SQLException;
import java.util.List;

public interface RepositorioClientes {
    List<Cliente> listar() throws SQLException;
    List<Venta> ventas() throws SQLException;

    /** Verifica el estado anterior y aplica el cambio en una única transacción. */
    FichaCliente aplicar(FichaCliente antes, FichaCliente despues) throws SQLException;
}
