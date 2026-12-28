package com.alvear.multigraficaalvear.models;

import com.alvear.multigraficaalvear.utils.Importes;
import java.time.LocalDate;

public class Venta {

    private int id;
    private int clienteId;
    private String descripcion;
    private double montoTotal;
    private double montoRecibido;
    private LocalDate fecha;
    private String detalle;
    private String nombreCliente;

    public Venta() {
    }

    public Venta(int clienteId, String descripcion, double montoTotal, double montoRecibido, LocalDate fecha, String detalle) {
        this.clienteId = clienteId;
        this.descripcion = descripcion;
        this.montoTotal = montoTotal;
        this.montoRecibido = montoRecibido;
        this.fecha = fecha;
        this.detalle = detalle;
    }

    public Venta(int id, int clienteId, String descripcion, double montoTotal, double montoRecibido, LocalDate fecha, String detalle) {
        this.id = id;
        this.clienteId = clienteId;
        this.descripcion = descripcion;
        this.montoTotal = montoTotal;
        this.montoRecibido = montoRecibido;
        this.fecha = fecha;
        this.detalle = detalle;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public double getMontoTotal() { return montoTotal; }
    public void setMontoTotal(double montoTotal) { this.montoTotal = montoTotal; }

    public double getMontoRecibido() { return montoRecibido; }
    public void setMontoRecibido(double montoRecibido) { this.montoRecibido = montoRecibido; }

    public CobroVenta cobro() {
        return new CobroVenta(Importes.centavos(montoTotal), Importes.centavos(montoRecibido));
    }

    public double getSaldoPendiente() {
        return cobro().saldo() / 100.0;
    }

    public double recibidoConCambio(double anterior, double nuevo) {
        return cobroConCambio(anterior, nuevo).recibido() / 100.0;
    }

    // Para un abono nuevo el importe anterior es cero.
    public CobroVenta cobroConCambio(double anterior, double nuevo) {
        long importe = Importes.validar(nuevo);
        if (importe <= 0) throw new IllegalArgumentException("El pago debe ser mayor a cero.");
        long otrosPagos = Importes.centavos(montoRecibido) - Importes.centavos(anterior);
        if (otrosPagos < 0) throw new IllegalArgumentException("El historial no coincide con el total cobrado.");
        long total = Importes.centavos(montoTotal);
        long maximo = total - otrosPagos;
        if (importe > maximo) {
            throw new IllegalArgumentException("El pago no puede superar $ " + Importes.formato(maximo / 100.0) + ".");
        }
        return new CobroVenta(total, otrosPagos + importe);
    }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) { this.detalle = detalle; }

    public String getNombreCliente() { return nombreCliente; }
    public void setNombreCliente(String nombreCliente) { this.nombreCliente = nombreCliente; }
}