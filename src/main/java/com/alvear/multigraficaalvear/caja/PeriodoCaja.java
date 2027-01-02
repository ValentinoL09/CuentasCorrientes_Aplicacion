package com.alvear.multigraficaalvear.caja;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

/** Ambos extremos se incluyen. Solo los atajos relativos se recalculan al volver a la pantalla. */
public record PeriodoCaja(LocalDate inicio, LocalDate fin) {
    public enum Opcion {
        HOY, AYER, SEMANA, MES, OTRO;

        public PeriodoCaja resolver(LocalDate hoy, PeriodoCaja seleccionado) {
            return switch (this) {
                case HOY -> new PeriodoCaja(hoy, hoy);
                case AYER -> new PeriodoCaja(hoy.minusDays(1), hoy.minusDays(1));
                case SEMANA -> new PeriodoCaja(hoy.with(DayOfWeek.MONDAY), hoy);
                case MES -> new PeriodoCaja(hoy.withDayOfMonth(1), hoy);
                case OTRO -> Objects.requireNonNull(seleccionado);
            };
        }
    }

    public static boolean valido(LocalDate inicio, LocalDate fin, LocalDate hoy) {
        return inicio != null && fin != null && !inicio.isAfter(fin) && !fin.isAfter(hoy);
    }
}
