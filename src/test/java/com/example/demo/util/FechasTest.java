package com.example.demo.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FechasTest {
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private static final Optional<LocalDate> ESPERADA = Optional.of(LocalDate.of(1999, 3, 12));

    @Test
    void aceptaVariasFormasDeEscribirLaMismaFecha() {
        assertEquals(ESPERADA, Fechas.interpretar("12/03/1999", HOY));
        assertEquals(ESPERADA, Fechas.interpretar("12-3-1999", HOY));
        assertEquals(ESPERADA, Fechas.interpretar("12.03.99", HOY));
        assertEquals(ESPERADA, Fechas.interpretar("12031999", HOY));
    }

    @Test
    void elAnioDeDosDigitosEsElPasadoMasReciente() {
        assertEquals(Optional.of(LocalDate.of(2005, 2, 2)), Fechas.interpretar("02/02/05", HOY));
        assertEquals(Optional.of(LocalDate.of(1988, 11, 30)), Fechas.interpretar("30/11/88", HOY));
    }

    @Test
    void siempreLeeDiaAntesQueMes() {
        // El ejemplo original mezclaba dd/mm y mm-dd: aquí 07-21-01 es un error, no el 21 de julio.
        assertTrue(Fechas.interpretar("07-21-01", HOY).isEmpty());
    }

    @Test
    void rechazaFechasImposibles() {
        assertTrue(Fechas.interpretar("31/02/2000", HOY).isEmpty());
        assertTrue(Fechas.interpretar("hola", HOY).isEmpty());
        assertTrue(Fechas.interpretar("", HOY).isEmpty());
    }

    @Test
    void expresaDistanciasRelativas() {
        assertEquals("hoy", Fechas.relativo(HOY, HOY));
        assertEquals("mañana", Fechas.relativo(HOY.plusDays(1), HOY));
        assertEquals("en 5 días", Fechas.relativo(HOY.plusDays(5), HOY));
        assertEquals("hace 3 días", Fechas.relativo(HOY.minusDays(3), HOY));
    }
}
