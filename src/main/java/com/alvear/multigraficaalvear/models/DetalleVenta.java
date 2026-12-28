package com.alvear.multigraficaalvear.models;

import com.alvear.multigraficaalvear.utils.Importes;

public class DetalleVenta {

    private int id;
    private int ventaId;
    private int servicioId;
    private int cantidad;
    private double precioUnitario;
    private String nombreServicio;

    public DetalleVenta() {
    }

    public DetalleVenta(int ventaId, int servicioId, int cantidad, double precioUnitario) {
        this.ventaId = ventaId;
        this.servicioId = servicioId;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public DetalleVenta(int id, int ventaId, int servicioId, int cantidad, double precioUnitario) {
        this.id = id;
        this.ventaId = ventaId;
        this.servicioId = servicioId;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getVentaId() {
        return ventaId;
    }

    public void setVentaId(int ventaId) {
        this.ventaId = ventaId;
    }

    public int getServicioId() {
        return servicioId;
    }

    public void setServicioId(int servicioId) {
        this.servicioId = servicioId;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public double getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(double precioUnitario) {
        this.precioUnitario = precioUnitario;
    }

    public String getNombreServicio() {
        return nombreServicio;
    }

    public void setNombreServicio(String nombreServicio) {
        this.nombreServicio = nombreServicio;
    }

    /** Para artículos nuevos se exige un precio expresable en centavos. */
    public long subtotalCentavos() {
        long precio = Importes.validar(precioUnitario);
        if (cantidad <= 0 || precio <= 0) {
            throw new IllegalArgumentException("La cantidad y el precio deben ser mayores a cero.");
        }
        return Math.multiplyExact(precio, cantidad);
    }

    public double getSubtotal() {
        long precio = Importes.centavos(precioUnitario);
        // Las ventas antiguas pueden tener fracciones de centavo. Conservar el redondeo del renglón.
        if (precio / 100.0 != precioUnitario) return cantidad * precioUnitario;
        return Math.multiplyExact(precio, cantidad) / 100.0;
    }
}
