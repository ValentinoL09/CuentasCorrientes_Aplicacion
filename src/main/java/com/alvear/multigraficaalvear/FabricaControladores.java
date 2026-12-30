package com.alvear.multigraficaalvear;

import com.alvear.multigraficaalvear.caja.ServicioCaja;
import com.alvear.multigraficaalvear.clientes.ServicioClientes;
import com.alvear.multigraficaalvear.config.FuenteConexion;
import com.alvear.multigraficaalvear.controllers.*;
import com.alvear.multigraficaalvear.daos.*;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios;
import com.alvear.multigraficaalvear.ventas.ServicioVentas;
import javafx.util.Callback;

/** Ensambla las dependencias de cada vista. El menú sigue decidiendo qué formularios conservar. */
public final class FabricaControladores implements Callback<Class<?>, Object> {
    private final ClienteDAO clientes;
    private final ServicioDAO servicios;
    private final VentaDAO ventas;
    private final DetalleVentaDAO detalles;
    private final PagoDAO pagos;
    private final CajaDAO caja;
    private final TipoVentaDAO tipos;

    public FabricaControladores(FuenteConexion fuente) {
        clientes = new ClienteDAO(fuente);
        servicios = new ServicioDAO(fuente);
        ventas = new VentaDAO(fuente);
        detalles = new DetalleVentaDAO(fuente);
        pagos = new PagoDAO(fuente);
        caja = new CajaDAO(fuente);
        tipos = new TipoVentaDAO(fuente);
    }

    @Override public Object call(Class<?> tipo) {
        if (tipo == MainDashboardController.class) return new MainDashboardController(ventas::resumenInicio, this);
        if (tipo == VentasController.class) return new VentasController(
                new ConsultasVentaSQLite(clientes, servicios, ventas, detalles), new ServicioVentas(ventas::registrar));
        if (tipo == ClientesController.class) return new ClientesController(new ServicioClientes(clientes));
        if (tipo == ServiciosController.class) return new ServiciosController(new CatalogoServicios(servicios));
        if (tipo == CuentasCorrientesController.class) return new CuentasCorrientesController(clientes, pagos);
        if (tipo == CajaDiariaController.class) return new CajaDiariaController(new ServicioCaja(caja));
        if (tipo == RespaldosController.class) return new RespaldosController();
        if (tipo == TiposVentaController.class) return new TiposVentaController(tipos);
        if (tipo == LoginController.class) return new LoginController(this);
        throw new IllegalArgumentException("Vista sin controlador registrado: " + tipo.getName());
    }
}
