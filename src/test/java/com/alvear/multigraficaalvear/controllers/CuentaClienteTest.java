package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.models.Cliente;
import com.alvear.multigraficaalvear.models.CuentaCliente;
import com.alvear.multigraficaalvear.models.Venta;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CuentaClienteTest {
    private static final LocalDate HOY = LocalDate.of(2026,12,24);
    private static Cliente cliente(int id, String nombre) {
        return new Cliente(id,nombre,null,null,null,null,null);
    }
    private static Venta venta(int id, int cliente, double total, double pago, int dias) {
        return new Venta(id,cliente,"Trabajo",total,pago,HOY.minusDays(dias),"");
    }

    @Test void noMezclaHomónimosNiPierdeVentasAnteriores() {
        var v = venta(4,17,55,3,1);
        v.setNombreCliente("Cliente eliminado #17");
        var cuentas = CuentaCliente.agrupar(List.of(cliente(1,"Café"),cliente(2,"Cafe"),cliente(3,"Nuevo")),
                List.of(venta(1,1,100,25,0),venta(2,2,25,10,2),v)).stream()
                .sorted(CuentaCliente.Orden.DEUDA.comparador()).toList();
        assertEquals(4,cuentas.size());
        assertEquals("Café · #1",cuentas.get(0).nombre());
        assertEquals(7500,cuentas.get(0).deuda());
        assertEquals(17,cuentas.get(1).id());
        assertEquals(1500,cuentas.get(2).deuda());
        assertEquals("Sin ventas",cuentas.get(3).resumen());
    }

    @Test void antiguedadUsaSoloVentasConSaldo() {
        var cuentas=CuentaCliente.agrupar(List.of(cliente(1,"Azul"),cliente(2,"Norte"),cliente(3,"Sur")),
                List.of(venta(1,1,10,10,180),venta(10,1,75,50,1),venta(13,2,30,1,30)));
        var ordenadas=cuentas.stream().sorted(CuentaCliente.Orden.ANTIGUEDAD.comparador()).toList();
        assertEquals(List.of(2,1,3),ordenadas.stream().map(CuentaCliente::id).toList());
        assertEquals(HOY.minusDays(1),ordenadas.get(1).masAntigua());
        assertEquals(1,ordenadas.get(1).buscarNumero("#1").getId());
        assertNull(ordenadas.get(0).buscarNumero("1"));
        assertNull(ordenadas.get(1).buscarNumero("100000000000000000000"));
    }

    @Test void proyectaDosSaldosSinCambiarElOriginal() {
        var v = venta(284,1,165500,65000,2);
        var cuenta = CuentaCliente.agrupar(List.of(cliente(1,"Café")),
                List.of(v,venta(281,1,32500,0,6))).get(0);
        assertEquals(new CuentaCliente.Proyeccion(9500000,7050000,10300000),cuenta.proyectar(v,0,30000));
        assertEquals(new CuentaCliente.Proyeccion(16550000,0,3250000),cuenta.proyectar(v,0,100500));
        assertEquals(13300000,cuenta.deuda());
        assertEquals(65000,v.getMontoRecibido());
        assertThrows(IllegalArgumentException.class,()->cuenta.proyectar(v,0,100500.01));
        assertThrows(IllegalArgumentException.class,()->cuenta.proyectar(v,0,0));
        assertThrows(IllegalArgumentException.class,()->cuenta.proyectar(venta(999,3,40,0,5),0,20));
    }

    @Test void corrigePagoTotalConCentavosYSinCompensarOtrosSaldos() {
        var v=venta(7,1,123.45,123.45,1);
        var cuenta=CuentaCliente.agrupar(List.of(cliente(1,"Taller")),
                List.of(v,venta(8,1,100,99.99,1),venta(9,1,30,33,20))).get(0);
        assertEquals(1,cuenta.deuda());
        assertEquals(new CuentaCliente.Proyeccion(12344,1,2),cuenta.proyectar(v,23.45,23.44));
        assertThrows(IllegalArgumentException.class,()->cuenta.proyectar(v,23.45,23.46));
    }
}
