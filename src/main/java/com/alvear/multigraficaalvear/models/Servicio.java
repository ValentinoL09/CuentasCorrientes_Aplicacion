package com.alvear.multigraficaalvear.models;

public class Servicio {

    private int id;
    private String nombre;
    private String categoria;
    private double precioSugerido;
    private String icono;

    public Servicio() {
    }

    public Servicio(String nombre, String categoria, double precioSugerido) {
        this.nombre = nombre;
        this.categoria = categoria;
        this.precioSugerido = precioSugerido;
    }

    public Servicio(int id, String nombre, String categoria, double precioSugerido) {
        this(id, nombre, categoria, precioSugerido, null);
    }

    public Servicio(int id, String nombre, String categoria, double precioSugerido, String icono) {
        this.id = id;
        this.icono = icono;
        this.nombre = nombre;
        this.categoria = categoria;
        this.precioSugerido = precioSugerido;
    }

    public String getIcono() {
        return icono;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public double getPrecioSugerido() {
        return precioSugerido;
    }

    public void setPrecioSugerido(double precioSugerido) {
        this.precioSugerido = precioSugerido;
    }

    @Override
    public String toString() {
        return nombre;
    }
}