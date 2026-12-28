package com.alvear.multigraficaalvear;

import com.alvear.multigraficaalvear.actualizacion.Actualizador;

public class Launcher {

    public static void main(String[] args) {
        MainApp.main(args);
        int salida = Actualizador.codigoSalida();
        if (salida != 0) System.exit(salida);
    }
}
