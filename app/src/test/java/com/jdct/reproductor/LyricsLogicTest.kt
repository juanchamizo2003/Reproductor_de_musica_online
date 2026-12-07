package com.jdct.reproductor

import androidx.compose.ui.graphics.Color
import com.jdct.reproductor.data.LrcLine
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.NameClean
import com.jdct.reproductor.data.splitVoice
import com.jdct.reproductor.ui.readable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de la lógica de letras (se corren en el computador, sin teléfono). */
class LyricsLogicTest {

    @Test fun voces_se_leen_y_se_guardan() {
        assertEquals(2 to "hola", splitVoice("{2} hola"))
        assertEquals(0 to "sin voz", splitVoice("sin voz"))
        val raw = LyricsRepo.build(listOf(LrcLine(1500, "uno", 1), LrcLine(65_250, "dos", 9), LrcLine(70_000, "tres")))
        val l = LyricsRepo.parse(raw)!!
        assertTrue(l.synced)
        assertEquals(listOf(1, 9, 0), l.lines.map { it.voice })
        assertEquals(listOf("uno", "dos", "tres"), l.lines.map { it.text })
        assertEquals(listOf(1500L, 65_250L, 70_000L), l.lines.map { it.ms })
    }

    @Test fun offset_lrc() {
        val l = LyricsRepo.parse("[offset:+500]\n[00:10.00] hola")!!
        assertEquals(9_500L, l.lines.first().ms)
    }

    @Test fun limpia_nombres_mal_escritos() {
        assertEquals("Monaco" to "Bad Bunny", NameClean.variants("Bad Bunny - Monaco (Video Oficial)", "Artista desconocido").first())
        assertEquals("SKORN", NameClean.clean("SKORN - Ultra Slowed"))
        assertEquals("Pepas", NameClean.clean("Pepas (Official Video) [4K]"))
        assertEquals("Hoy lo Siento", NameClean.clean("Hoy lo Siento (ft. Tony Dize)"))
    }

    @Test fun reconoce_artistas_invitados() {
        assertEquals(listOf("Cosculluela"), NameClean.featured("Otra Vida (feat. Cosculluela)", "De La Ghetto"))
        assertEquals(listOf("Bad Bunny"), NameClean.featured("Monaco (con Bad Bunny)", "Rauw Alejandro"))
        assertEquals(emptyList<String>(), NameClean.featured("Bailando con lobos", "Cabas"))
    }

    @Test fun ajusta_tiempos_a_version_lenta() {
        val raw = LyricsRepo.build(listOf(LrcLine(10_000, "a"), LrcLine(20_000, "b")))
        val (fit, scaled) = LyricsRepo.fitToSong(raw, 100, 120_000, "Canción - Super Slowed")
        assertTrue(scaled)
        assertEquals(listOf(12_000L, 24_000L), LyricsRepo.parse(fit)!!.lines.map { it.ms })
        // misma duración: no se toca
        assertTrue(!LyricsRepo.fitToSong(raw, 120, 120_500, "Canción").second)
    }

    @Test fun colores_siempre_legibles() {
        fun lum(x: Color) = 0.2126f * x.red + 0.7152f * x.green + 0.0722f * x.blue
        val bg = Color(0xFF0B0A0F)
        val fixed = readable(Color(0xFF151515), bg)   // casi negro sobre fondo negro
        val ratio = (lum(fixed) + 0.05f) / (lum(bg) + 0.05f)
        assertTrue("contraste $ratio", ratio >= 3f)
        assertEquals(Color.White, readable(Color.White, bg))   // si ya se ve, no se cambia
    }

    @Test fun detecta_nombres_mal_escritos() {
        assertTrue(NameClean.looksBad("Bad Bunny - Monaco (Video Oficial)", "Bad Bunny"))
        assertTrue(NameClean.looksBad("mi_cancion_favorita", "Alguien"))
        assertTrue(NameClean.looksBad("Pepas", "Artista desconocido"))
        // un «feat.» no es un error
        assertTrue(!NameClean.looksBad("Hoy lo Siento (ft. Tony Dize)", "Zion y Lennox"))
        assertTrue(!NameClean.looksBad("Pepas", "Farruko"))
    }

    @Test fun limpiaPaginasYProductores() {
        // nombres con la página de descargas y los productores (como en el iPhone del usuario)
        assertEquals("Quién Contra Mi", NameClean.clean("Quién Contra Mi (By Vitaxo Y JGalvez)"))
        assertEquals("Quién Contra Mi", NameClean.clean("LATINOPLUS.COM - Quién Contra Mi"))
        assertEquals("", NameClean.clean("WWW.FLOWHOT.NET"))
        assertEquals("Pepas", NameClean.clean("Pepas (Prod. Sky Rompiendo)"))
        assertTrue(NameClean.looksBad("Quién Contra Mi", "LATINOPLUS.COM"))
        val v = NameClean.variants("Quién Contra Mi (By Vitaxo Y JGalvez)", "LATINOPLUS.COM")
        assertEquals("Quién Contra Mi", v.first().first)
    }

    @Test fun nombresCambiadosDeLugar() {
        // como en el iPhone del usuario: el título es basura y el nombre real está en «artista»
        assertEquals("Quién Contra Mi", NameClean.variants("(By Vitaxo Y JGalvez)", "Quién Contra Mi").first().first)
        assertEquals("", NameClean.clean("(www.lacasadepiza.tk)"))
        assertEquals("Elegante", NameClean.clean("Elegante | (By Vitaxo Y JGalvez)"))
        assertEquals("Baby Rasta y Gringo", NameClean.variants("(www.lacasadepiza.tk)", "Baby Rasta y Gringo").first().first)
    }

    @Test fun nombresParaMostrar() {
        NameClean.knownArtists = setOf("randy nota loca", "zion", "lennox", "feid", "bad bunny")
        // no se come artistas
        assertEquals("Hoy Lo Siento" to "Zion y Lennox", NameClean.display("Hoy Lo Siento (Official Video)", "Zion y Lennox"))
        assertEquals("Classy 101" to "Feid x Young Miko", NameClean.display("Feid x Young Miko - Classy 101 (Video Oficial)", "Artista desconocido"))
        // «Canción - Artista» al revés: el artista no queda en el nombre
        assertEquals("Te Quiero A Morir" to "Randy Nota Loca", NameClean.display("Te Quiero A Morir - Randy Nota Loca (Official Lyric Video)", "<unknown>"))
        // «Artista - Canción» normal
        assertEquals("Te Quiero A Morir" to "Randy Nota Loca", NameClean.display("Randy Nota Loca - Te Quiero A Morir (Official Lyric Video)", "<unknown>"))
        // con «y» en el título no se confunde
        assertEquals("Tú y Yo" to "Artista X", NameClean.display("Artista X - Tú y Yo", "<unknown>").let { it.first to it.second })
        // invitados: pasan al artista
        assertEquals("Elegante" to "De La Ghetto ft. Mora", NameClean.display("Elegante (feat. Mora)", "De La Ghetto"))
    }

    @Test fun nombresDeQuienLoSubio() {
        NameClean.knownArtists = setOf("bootmerc")
        // el artista del archivo es quien lo subió: no se corta el nombre
        assertEquals("Megalomaniac | BAKI MEME" to "KMFDM", NameClean.display("KMFDM - Megalomaniac (Slowed) | BAKI MEME", "And0o music"))
        assertEquals("Suffocation - Crystal Castles but the intro is heavenly" to "shoko chan",
            NameClean.display("Suffocation - Crystal Castles but the intro is heavenly ( by prod.yvngchim // Slowed down)", "shoko chan"))
        assertEquals("Crystal castles - Suffocation but the intro is heavenly" to "BootMerc",
            NameClean.display("Crystal castles - Suffocation but the intro is heavenly (Slowed and uncut version)، prod.yvngchim", "BootMerc"))
    }

    @Test fun variosArtistas() {
        NameClean.knownArtists = emptySet()
        assertEquals(listOf("Papi Wilo", "Ñejo", "Don Miguelo"), NameClean.allArtists("Sufriendo de Amor", "Papi Wilo x Ñejo x Don Miguelo"))
        assertEquals(listOf("Bad Bunny", "Jhay Cortez", "Feid"), NameClean.allArtists("Dákiti (feat. Feid)", "Bad Bunny & Jhay Cortez"))
        assertEquals(listOf("Myke Towers", "Daddy Yankee", "Ozuna"), NameClean.allArtists("Canción", "Myke Towers, Daddy Yankee; Ozuna"))
        assertEquals(listOf("AC/DC"), NameClean.allArtists("Thunderstruck", "AC/DC"))
        val v = NameClean.variants("Sufriendo de Amor", "Papi Wilo x Ñejo x Don Miguelo")
        assertEquals("Sufriendo de Amor" to "Papi Wilo", v[0])
        assert(v.contains("Sufriendo de Amor" to "Don Miguelo"))
    }

    @Test fun letrasDeAdorno() {
        assertEquals("Papi Wilo", NameClean.cleanArtistFull("𝙋𝙖𝙥𝙞 𝙒𝙞𝙡𝙤"))
        assertEquals("Sufriendo de Amor", NameClean.clean("Sufriendo de Amor 💔🔥"))
        assertEquals("Nejo", NameClean.ascii("Ñejo"))
    }

    @Test fun letrasPerdidas() {
        val letra = "SOLO ME USAS COMO UN PAÑO DE LÁGRIMAS estamos en bisnes".split(" ")
        assertEquals("Paño de Lágrimas", NameClean.fixLost("Pao de Lgrimas", letra))
        assertEquals("Corazón Roto", NameClean.fixLost("Corazn Roto", NameClean.COMMON_ACCENTED))
        assertEquals("MAÑANA", NameClean.fixLost("MAANA", NameClean.COMMON_ACCENTED))
        // nombres bien escritos no se tocan
        assertEquals("Ano Nuevo de Amor", NameClean.fixLost("Ano Nuevo de Amor", NameClean.COMMON_ACCENTED))
        assertEquals("Canción", NameClean.fixLost("Canción", NameClean.COMMON_ACCENTED))
    }

    @Test fun disquerasNoSonArtistas() {
        NameClean.knownArtists = emptySet()
        assertEquals("Hoy lo Siento" to "Zion y Lennox ft. Tony Dize",
            NameClean.display("Zion y Lennox - Hoy lo Siento ft. Tony Dize [Official Video]", "Pina Records"))
    }
}
