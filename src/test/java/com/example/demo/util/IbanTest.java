package com.example.demo.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IbanTest {

    @Test
    void aceptaCualquierTextoRelleno() {
        assertTrue(Iban.problema("ES9121000418450200051332").isEmpty());
        assertTrue(Iban.problema("es91 2100 0418 4502 0005 1332").isEmpty());
        assertTrue(Iban.problema("ES9121000418450200051333").isEmpty());
        assertTrue(Iban.problema("12345678").isEmpty());
    }

    @Test
    void rechazaIbanSinRellenar() {
        assertTrue(Iban.problema(null).isPresent());
        assertTrue(Iban.problema("").isPresent());
        assertTrue(Iban.problema("   ").isPresent());
    }

    @Test
    void agrupaYEnmascara() {
        assertEquals("ES91 2100 0418 4502 0005 1332", Iban.agrupar("ES9121000418450200051332"));
        assertEquals("ES91 •••• •••• 1332", Iban.enmascarar("ES9121000418450200051332"));
    }
}
