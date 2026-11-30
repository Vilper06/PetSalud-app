package com.petsalud.app

import com.petsalud.app.domain.Entrada
import com.petsalud.app.domain.Teclado
import com.petsalud.app.domain.TipoCampo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class EntradaTest {
    private fun f(tipo: TipoCampo, texto: String) = Entrada.filtrar(tipo, texto)

    // --- NOMBRE_MASCOTA: letras (con acentos y ñ), espacios, apóstrofo y guion ---

    @Test fun nombreAceptaLetrasAcentosNEspaciosApostrofoYGuion() {
        assertEquals("Peluche Ñandú", f(TipoCampo.NOMBRE_MASCOTA, "Peluche Ñandú"))
        assertEquals("D'Artagnan-Luna", f(TipoCampo.NOMBRE_MASCOTA, "D'Artagnan-Luna"))
        assertEquals("Mía", f(TipoCampo.NOMBRE_MASCOTA, "Mía"))
    }

    @Test fun nombreQuitaArrobaExclamacionDigitosYEmoji() {
        assertEquals("Luna", f(TipoCampo.NOMBRE_MASCOTA, "@Luna!"))
        assertEquals("Lunaa", f(TipoCampo.NOMBRE_MASCOTA, "Luna1🐶a"))
    }

    @Test fun nombreRespetaSuMaximo() {
        assertEquals(40, f(TipoCampo.NOMBRE_MASCOTA, "a".repeat(60)).length)
    }

    // --- RAZA: letras, espacios, guion ---

    @Test fun razaAceptaLetrasEspaciosYGuion() {
        assertEquals("Golden Retriever", f(TipoCampo.RAZA, "Golden Retriever"))
        assertEquals("Pastor-Alemán", f(TipoCampo.RAZA, "Pastor-Alemán"))
    }

    @Test fun razaRechazaDigitosApostrofoYSimbolos() {
        assertEquals("Mestizo", f(TipoCampo.RAZA, "Mestizo2!"))
        assertEquals("Dalmata", f(TipoCampo.RAZA, "D'almata"))
        assertEquals("Mix", f(TipoCampo.RAZA, "Mix@"))
    }

    // --- NOTAS: letras, números, espacios y puntuación común; sin emojis ni controles ---

    @Test fun notasAceptanPuntuacionComun() {
        val texto = "Alergia a la penicilina; toma 1/2 tableta (mañana). ¿Sí? ¡Cuidado!"
        assertEquals(texto, f(TipoCampo.NOTAS, texto))
    }

    @Test fun notasQuitanEmojisControlesYArroba() {
        assertEquals("Hola  bien", f(TipoCampo.NOTAS, "Hola 😀\u0007 bien"))
        assertEquals("correo, no", f(TipoCampo.NOTAS, "correo@, no"))
    }

    @Test fun notasRespetanSuMaximo() {
        assertEquals(300, f(TipoCampo.NOTAS, "n".repeat(400)).length)
    }

    // --- MICROCHIP: A–Z y 0–9, mayúsculas ---

    @Test fun microchipSoloLetrasYDigitosEnMayusculas() {
        assertEquals("985112AB", f(TipoCampo.MICROCHIP, "985112ab"))
        assertEquals("12345", f(TipoCampo.MICROCHIP, "12-34 5"))
        assertEquals("BC", f(TipoCampo.MICROCHIP, "ñÁBC"))
    }

    @Test fun microchipRespetaSus23Caracteres() {
        assertEquals(23, f(TipoCampo.MICROCHIP, "1".repeat(40)).length)
    }

    // --- PESO: dígitos y un solo separador decimal ---

    @Test fun pesoAceptaUnSoloSeparadorDecimal() {
        assertEquals("8.5", f(TipoCampo.PESO, "8.5"))
        assertEquals("8,5", f(TipoCampo.PESO, "8,5"))
        assertEquals("8.52", f(TipoCampo.PESO, "8.5.2"))
        assertEquals("85", f(TipoCampo.PESO, "8e5"))
        assertEquals("12", f(TipoCampo.PESO, "kg12"))
    }

    @Test fun pesoNoPasaDeSeisCaracteres() {
        assertEquals(6, f(TipoCampo.PESO, "1234567").length)
    }

    // --- LOTE: A–Z, 0–9, guion y diagonal (mayúsculas) ---

    @Test fun loteAceptaGuionYDiagonalEnMayusculas() {
        assertEquals("L-2026/A1", f(TipoCampo.LOTE, "l-2026/a1"))
        assertEquals("AB12", f(TipoCampo.LOTE, "ab12 #!"))
    }

    // --- LUGAR: letras, números, espacios, . , # - ' ---

    @Test fun lugarAceptaDireccionesYNombresDeClinica() {
        assertEquals("Av. del Parque 124 #3, Col. Centro", f(TipoCampo.LUGAR, "Av. del Parque 124 #3, Col. Centro"))
        assertEquals("Clínica Doña Lupe's", f(TipoCampo.LUGAR, "Clínica Doña Lupe's"))
    }

    @Test fun lugarRechazaArrobaExclamacionYEmoji() {
        assertEquals("Veterinaria Sur ", f(TipoCampo.LUGAR, "Veterinaria Sur! 🐾"))
        assertEquals("Vetcom", f(TipoCampo.LUGAR, "Vet@com"))
    }

    // --- NOMBRE_PERSONA: letras, espacios, apóstrofo, guion y punto ---

    @Test fun nombrePersonaAceptaApostrofoGuionYPunto() {
        assertEquals("María O'Neil-Peña Jr.", f(TipoCampo.NOMBRE_PERSONA, "María O'Neil-Peña Jr."))
    }

    @Test fun nombrePersonaRechazaDigitosYArroba() {
        assertEquals("Ana López", f(TipoCampo.NOMBRE_PERSONA, "Ana López@3"))
    }

    // --- TELEFONO: dígitos, espacios y un + al inicio ---

    @Test fun telefonoAceptaMasInicialYEspacios() {
        assertEquals("+52 55 1234 5678", f(TipoCampo.TELEFONO, "+52 55 1234 5678"))
        assertEquals("5512345678", f(TipoCampo.TELEFONO, "55-1234-5678"))
    }

    @Test fun telefonoSoloUnMasYSoloAlInicio() {
        assertEquals("+5512", f(TipoCampo.TELEFONO, "+55+12"))
        assertEquals("5512", f(TipoCampo.TELEFONO, "55+12"))
    }

    @Test fun telefonoNoPasaDeSuMaximo() {
        assertEquals(16, f(TipoCampo.TELEFONO, "1".repeat(30)).length)
    }

    // --- CORREO: sin espacios, una sola @ ---

    @Test fun correoAceptaLosCaracteresDeUnCorreo() {
        assertEquals("ana.lopez+perro_1@mail-es.com", f(TipoCampo.CORREO, "ana.lopez+perro_1@mail-es.com"))
    }

    @Test fun correoQuitaEspaciosNEnieDobleArrobaNAcentosNiEmoji() {
        assertEquals("ana@correo.com", f(TipoCampo.CORREO, "ana @@ correo.com"))
        assertEquals("nio@mail.com", f(TipoCampo.CORREO, "niño@mail.com"))
        assertEquals("a@b.c", f(TipoCampo.CORREO, "a@b.c😀"))
    }

    @Test fun errorDeCorreoPideUnCorreoValido() {
        assertNull(Entrada.error(TipoCampo.CORREO, "ana@correo.com"))
        assertNotNull(Entrada.error(TipoCampo.CORREO, "ana@correo"))
        assertNotNull(Entrada.error(TipoCampo.CORREO, "@correo.com"))
        assertNotNull(Entrada.error(TipoCampo.CORREO, "ana@@correo.com"))
        assertNotNull(Entrada.error(TipoCampo.CORREO, "ana@correo."))
    }

    // --- BUSQUEDA: letras, números, espacios, . , # - ---

    @Test fun busquedaAceptaCodigosPostalesYColonias() {
        assertEquals("03100 Del Valle #2", f(TipoCampo.BUSQUEDA, "03100 Del Valle #2"))
        assertEquals("Benito Juárez", f(TipoCampo.BUSQUEDA, "Benito Juárez"))
    }

    @Test fun busquedaRechazaArrobaYApostrofo() {
        assertEquals("Centro", f(TipoCampo.BUSQUEDA, "Centro@'"))
    }

    // --- Mensajes de validación (error) ---

    @Test fun errorDevuelveNullParaTextoValidoYVacio() {
        assertNull(Entrada.error(TipoCampo.NOMBRE_MASCOTA, "Luna"))
        assertNull(Entrada.error(TipoCampo.NOMBRE_MASCOTA, "   "))
        assertNull(Entrada.error(TipoCampo.TELEFONO, "+52 55 1234 5678"))
    }

    @Test fun errorDevuelveMensajeEnEspanolParaCaracteresNoPermitidos() {
        assertEquals("El nombre solo puede tener letras, espacios, apóstrofo y guion",
            Entrada.error(TipoCampo.NOMBRE_MASCOTA, "Luna@"))
        assertEquals("El microchip solo lleva letras y números, sin espacios ni guiones",
            Entrada.error(TipoCampo.MICROCHIP, "12-3"))
        assertEquals("El teléfono solo lleva números, espacios y un + al inicio",
            Entrada.error(TipoCampo.TELEFONO, "55+12"))
    }

    @Test fun errorPorLargoDevuelveMensajeConElMaximo() {
        assertEquals("Hasta 40 caracteres", Entrada.error(TipoCampo.NOMBRE_MASCOTA, "a".repeat(41)))
    }

    // --- Teclado y máximos ---

    @Test fun tecladoSegunElTipo() {
        assertEquals(Teclado.NOMBRE, Entrada.teclado(TipoCampo.NOMBRE_MASCOTA))
        assertEquals(Teclado.MAYUSCULAS, Entrada.teclado(TipoCampo.MICROCHIP))
        assertEquals(Teclado.DECIMAL, Entrada.teclado(TipoCampo.PESO))
        assertEquals(Teclado.TELEFONO, Entrada.teclado(TipoCampo.TELEFONO))
        assertEquals(Teclado.CORREO, Entrada.teclado(TipoCampo.CORREO))
    }

    @Test fun maximosCoherentesConElDominio() {
        assertEquals(40, Entrada.maximo(TipoCampo.NOMBRE_MASCOTA))
        assertEquals(40, Entrada.maximo(TipoCampo.RAZA))
        assertEquals(300, Entrada.maximo(TipoCampo.NOTAS))
        assertEquals(23, Entrada.maximo(TipoCampo.MICROCHIP))
    }
}
