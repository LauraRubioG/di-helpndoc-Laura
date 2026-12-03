package com.example.demo.model;

public enum Sexo {
    MUJER("Mujer"), HOMBRE("Hombre"), OTRO("Otro");

    private final String nombre;

    Sexo(String nombre) {
        this.nombre = nombre;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
