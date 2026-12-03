package com.example.demo.model;

import com.example.demo.util.Iban;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocioRepositoryTest {
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private static final String LINEA_ANTIGUA =
            "id-9\tLuz\tMora\t\t1990-05-01\tMUJER\t41\tPLUS\tYoga|Boxeo\tES9121000418450200051332\t2026-12-01\tALTA";

    @TempDir
    Path carpeta;

    private final Socio socio = new Socio("id-1", "María José", "Núñez", "", LocalDate.of(1990, 5, 1), null,
            Provincia.CORUNA, Cuota.PLUS, List.of("Yoga", "Natación"),
            "ES9121000418450200051332", HOY.plusDays(10), Situacion.ALTA);

    private Path baseDatos() {
        return carpeta.resolve("gymfit.db");
    }

    private Path archivoAntiguo() {
        return carpeta.resolve("socios.tsv");
    }

    private SocioRepository cargado() throws IOException {
        SocioRepository repositorio = new SocioRepository(baseDatos());
        repositorio.cargar(HOY);
        return repositorio;
    }

    /** Un archivo antiguo sin socios hace que la base de datos empiece vacía, sin ejemplos. */
    private SocioRepository cargadoSinSocios() throws IOException {
        Files.writeString(archivoAntiguo(), "cabecera\n");
        return cargado();
    }

    @Test
    void lasPersonasDeEjemploSonValidas() {
        for (Socio ejemplo : DatosEjemplo.crear(HOY)) {
            assertTrue(Iban.problema(ejemplo.iban()).isEmpty(), ejemplo.nombre() + ": IBAN sin rellenar");
            assertTrue(ejemplo.cuota().motivoNoDisponible(ejemplo.edad(HOY)).isEmpty(),
                    ejemplo.nombre() + ": cuota no permitida por edad");
        }
    }

    @Test
    void conservaTodosLosDatosAlGuardarYVolverACargar() throws IOException {
        cargadoSinSocios().guardar(socio);

        assertEquals(List.of(socio), List.copyOf(cargado().socios()));
    }

    @Test
    void guardarElMismoIdSustituyeEnLugarDeDuplicar() throws IOException {
        SocioRepository repositorio = cargadoSinSocios();
        repositorio.guardar(socio);
        Socio cambiado = new Socio(socio.id(), socio.nombre(), socio.apellido1(), socio.apellido2(),
                socio.fechaNacimiento(), socio.sexo(), socio.provincia(), socio.cuota(), List.of("Boxeo"),
                socio.iban(), socio.vencimiento(), Situacion.BAJA);
        repositorio.guardar(cambiado);

        assertEquals(List.of(cambiado), List.copyOf(repositorio.socios()));
        assertEquals(List.of(cambiado), List.copyOf(cargado().socios()));
    }

    @Test
    void conservaElOrdenDeLosSocios() throws IOException {
        SocioRepository repositorio = cargadoSinSocios();
        Socio otro = new Socio("id-0", "Ana", "Gil", "", LocalDate.of(1990, 5, 1), Sexo.OTRO,
                Provincia.MADRID, Cuota.BASICA, List.of(), socio.iban(), HOY, Situacion.ALTA);
        repositorio.guardar(socio);
        repositorio.guardar(otro);
        repositorio.guardar(socio.conSituacion(Situacion.BAJA));

        assertEquals(List.of(socio.conSituacion(Situacion.BAJA), otro), List.copyOf(cargado().socios()));
    }

    @Test
    void siNoHayNadaEmpiezaConEjemplosSoloLaPrimeraVez() throws IOException {
        Path base = carpeta.resolve("nueva/gymfit.db");
        SocioRepository repositorio = new SocioRepository(base);
        repositorio.cargar(HOY);
        assertEquals(4, repositorio.socios().size());
        assertTrue(Files.exists(base));

        repositorio.guardar(socio);
        SocioRepository releido = new SocioRepository(base);
        releido.cargar(HOY);
        assertEquals(5, releido.socios().size());
    }

    @Test
    void importaElArchivoAntiguoUnaSolaVezYNoLoToca() throws IOException {
        String contenido = "cabecera\n" + LINEA_ANTIGUA + "\n";
        Files.writeString(archivoAntiguo(), contenido);

        SocioRepository repositorio = cargado();
        assertEquals(1, repositorio.socios().size());
        Socio importado = repositorio.socios().get(0);
        assertEquals("id-9", importado.id());
        assertEquals(Sexo.MUJER, importado.sexo());
        assertEquals(List.of("Yoga", "Boxeo"), importado.clases());
        assertEquals(contenido, Files.readString(archivoAntiguo()));

        repositorio.guardar(importado.conSituacion(Situacion.BAJA));
        assertEquals(List.of(importado.conSituacion(Situacion.BAJA)), List.copyOf(cargado().socios()));
    }

    @Test
    void unArchivoAntiguoDanadoFallaYSePuedeReintentarAlCorregirlo() throws IOException {
        String danado = "cabecera\n" + LINEA_ANTIGUA + "\nesto no es un socio\n";
        Files.writeString(archivoAntiguo(), danado);

        assertThrows(IOException.class, this::cargado);
        assertEquals(danado, Files.readString(archivoAntiguo()));

        Files.writeString(archivoAntiguo(), "cabecera\n" + LINEA_ANTIGUA + "\n");
        assertEquals(1, cargado().socios().size());
    }

    @Test
    void unaBaseDeDatosDanadaFallaSinTocarLosDatos() throws IOException {
        String contenido = "esto no es una base de datos, aunque tenga bastante texto para parecerlo";
        Files.writeString(baseDatos(), contenido);

        assertThrows(IOException.class, this::cargado);
        assertEquals(contenido, Files.readString(baseDatos()));
    }

    @Test
    void unaFilaIlegibleFallaAlCargar() throws IOException, SQLException {
        cargadoSinSocios().guardar(socio);
        ejecutar("UPDATE socios SET cuota = 'INVENTADA'");

        assertThrows(IOException.class, this::cargado);
    }

    @Test
    void siNoSePuedeGuardarLaListaNoCambia() throws IOException, SQLException {
        SocioRepository repositorio = cargadoSinSocios();
        repositorio.guardar(socio);
        ejecutar("DROP TABLE socio_clases");

        assertThrows(IOException.class, () -> repositorio.guardar(socio.conSituacion(Situacion.BAJA)));
        assertEquals(List.of(socio), List.copyOf(repositorio.socios()));
    }

    @Test
    void conservaElSexoIndicado() throws IOException {
        Socio conSexo = new Socio("id-2", "Ana", "Gil", "", LocalDate.of(1990, 5, 1), Sexo.OTRO,
                Provincia.MADRID, Cuota.BASICA, List.of(), socio.iban(), HOY, Situacion.ALTA);
        cargadoSinSocios().guardar(conSexo);

        assertEquals(Sexo.OTRO, cargado().socios().get(0).sexo());
    }

    private void ejecutar(String sql) throws SQLException {
        try (Connection conexion = DriverManager.getConnection("jdbc:sqlite:" + baseDatos());
             Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }
}
