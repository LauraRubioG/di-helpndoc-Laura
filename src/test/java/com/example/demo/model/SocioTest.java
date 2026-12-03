package com.example.demo.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocioTest {
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private static Socio socio(LocalDate vencimiento, Situacion situacion) {
        return new Socio("1", "Ana", "Romero", "", LocalDate.of(1999, 3, 12), null, Provincia.SEVILLA,
                Cuota.PLUS, List.of(), "ES9121000418450200051332", vencimiento, situacion);
    }

    @Test
    void calculaElEstadoSegunElVencimiento() {
        assertEquals(Estado.AL_DIA, socio(HOY.plusDays(8), Situacion.ALTA).estado(HOY));
        assertEquals(Estado.VENCE_PRONTO, socio(HOY.plusDays(7), Situacion.ALTA).estado(HOY));
        assertEquals(Estado.VENCE_PRONTO, socio(HOY, Situacion.ALTA).estado(HOY));
        assertEquals(Estado.VENCIDO, socio(HOY.minusDays(1), Situacion.ALTA).estado(HOY));
    }

    @Test
    void congeladoYBajaTienenPrioridadSobreElVencimiento() {
        assertEquals(Estado.CONGELADO, socio(HOY.minusDays(10), Situacion.CONGELADO).estado(HOY));
        assertEquals(Estado.BAJA, socio(HOY.minusDays(10), Situacion.BAJA).estado(HOY));
    }

    @Test
    void renovarSumaUnMesDesdeElVencimientoOSiYaVencioDesdeHoy() {
        assertEquals(HOY.plusDays(5).plusMonths(1), socio(HOY.plusDays(5), Situacion.ALTA).renovado(HOY).vencimiento());
        assertEquals(HOY.plusMonths(1), socio(HOY.minusDays(20), Situacion.ALTA).renovado(HOY).vencimiento());
    }

    @Test
    void elNombreCompletoOmiteElSegundoApellidoVacio() {
        assertEquals("Ana Romero", socio(HOY, Situacion.ALTA).nombreCompleto());
    }

    @Test
    void cuotasPorEdadExplicanElMotivo() {
        assertTrue(Cuota.JOVEN.motivoNoDisponible(25).isEmpty());
        assertTrue(Cuota.JOVEN.motivoNoDisponible(26).orElseThrow().contains("menores de 26"));
        assertTrue(Cuota.SENIOR.motivoNoDisponible(65).isEmpty());
        assertTrue(Cuota.SENIOR.motivoNoDisponible(38).orElseThrow().contains("a partir de 65"));
        assertFalse(Cuota.PLUS.motivoNoDisponible(38).isPresent());
    }
}
