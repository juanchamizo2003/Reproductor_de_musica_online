package com.jdct.reproductor.data

/**
 * Géneros para orientar al algoritmo. YouTube no dice el género de cada canción, así que cada género
 * se reconoce por sus búsquedas típicas y por artistas de ejemplo. Lo que escuchas de cada mezcla
 * le enseña a Taste qué géneros te gustan más (y de qué género es cada artista).
 */
data class Genre(val id: String, val name: String, val queries: List<String>, val artists: List<String>)

object Genres {
    val ALL = listOf(
        Genre("reggaeton", "Reguetón", listOf("reggaeton éxitos", "reggaeton nuevo", "perreo"),
            listOf("Bad Bunny", "Karol G", "J Balvin", "Feid", "Daddy Yankee", "Ozuna", "Maluma", "Rauw Alejandro", "Myke Towers", "Blessd", "Ryan Castro", "Jhayco")),
        Genre("trap", "Trap latino", listOf("trap latino", "trap latino éxitos"),
            listOf("Anuel AA", "Eladio Carrión", "Arcángel", "Bryant Myers", "Mora", "Quevedo", "Duki", "Cosculluela")),
        Genre("salsa", "Salsa", listOf("salsa éxitos", "salsa romántica", "salsa brava"),
            listOf("Marc Anthony", "Grupo Niche", "Héctor Lavoe", "Joe Arroyo", "Willie Colón", "Celia Cruz", "Gilberto Santa Rosa", "Frankie Ruiz", "Oscar D'León", "Rubén Blades", "Victor Manuelle")),
        Genre("bachata", "Bachata", listOf("bachata éxitos", "bachata romántica"),
            listOf("Romeo Santos", "Aventura", "Prince Royce", "Juan Luis Guerra", "Anthony Santos", "Frank Reyes", "Zacarías Ferreira")),
        Genre("vallenato", "Vallenato", listOf("vallenato éxitos", "vallenato romántico"),
            listOf("Diomedes Díaz", "Carlos Vives", "Silvestre Dangond", "Jorge Celedón", "Binomio de Oro", "Peter Manjarrés", "Los Diablitos", "Felipe Peláez", "Jean Carlos Centeno")),
        Genre("champeta", "Champeta", listOf("champeta éxitos", "champeta urbana"),
            listOf("Mr. Black", "Kevin Flórez", "El Afinaito", "Twister El Rey", "Zaider", "Charles King")),
        Genre("merengue", "Merengue", listOf("merengue éxitos", "merengue clásico"),
            listOf("Juan Luis Guerra", "Wilfrido Vargas", "Elvis Crespo", "Johnny Ventura", "Los Hermanos Rosario", "Eddy Herrera", "Sergio Vargas")),
        Genre("cumbia", "Cumbia", listOf("cumbia éxitos", "cumbia colombiana"),
            listOf("Los Ángeles Azules", "Rodolfo Aicardi", "Lisandro Meza", "Grupo Néctar", "Los Askis", "La Sonora Dinamita")),
        Genre("popular", "Popular y despecho", listOf("música popular despecho", "música de despecho colombiana"),
            listOf("Jessi Uribe", "Paola Jara", "Yeison Jiménez", "Pipe Bueno", "Darío Gómez", "Luis Alberto Posada", "Giovanny Ayala", "Arelys Henao")),
        Genre("regional", "Regional mexicano", listOf("corridos tumbados", "regional mexicano éxitos", "rancheras"),
            listOf("Peso Pluma", "Grupo Frontera", "Fuerza Regida", "Natanael Cano", "Junior H", "Christian Nodal", "Vicente Fernández", "Carin León")),
        Genre("poplatino", "Pop latino", listOf("pop latino éxitos", "pop en español"),
            listOf("Shakira", "Sebastián Yatra", "Camilo", "Morat", "Enrique Iglesias", "Ricky Martin", "Manuel Turizo", "Reik", "Mau y Ricky")),
        Genre("pop", "Pop en inglés", listOf("pop hits", "top pop songs"),
            listOf("Taylor Swift", "Dua Lipa", "The Weeknd", "Ed Sheeran", "Billie Eilish", "Ariana Grande", "Bruno Mars", "Harry Styles", "Olivia Rodrigo")),
        Genre("baladas", "Baladas y románticas", listOf("baladas románticas", "baladas en español"),
            listOf("Luis Miguel", "José José", "Ricardo Arjona", "Camilo Sesto", "Rocío Dúrcal", "Juan Gabriel", "Alejandro Sanz", "Franco De Vita", "Chayanne")),
        Genre("rockesp", "Rock en español", listOf("rock en español", "rock en español clásico"),
            listOf("Soda Stereo", "Maná", "Héroes del Silencio", "Caifanes", "Enanitos Verdes", "Los Prisioneros", "Aterciopelados", "Café Tacvba", "Bunbury")),
        Genre("rock", "Rock", listOf("rock classics", "rock hits"),
            listOf("Queen", "Guns N' Roses", "AC/DC", "Nirvana", "Linkin Park", "Metallica", "Bon Jovi", "Red Hot Chili Peppers", "Coldplay")),
        Genre("rap", "Rap y hip hop", listOf("hip hop hits", "rap en español"),
            listOf("Eminem", "Drake", "Kendrick Lamar", "Travis Scott", "Canserbero", "Residente", "Santa Fe Klan", "50 Cent")),
        Genre("electronica", "Electrónica", listOf("música electrónica éxitos", "edm hits", "house music"),
            listOf("David Guetta", "Calvin Harris", "Avicii", "Martin Garrix", "Marshmello", "Tiësto", "Kygo", "Alok")),
        Genre("crossover", "Crossover y fiesta", listOf("crossover bailable", "música para fiesta"),
            listOf("Pitbull", "Wisin & Yandel", "Don Omar", "Nicky Jam", "Farruko", "Elvis Crespo")),
    )
    private val byIdMap = ALL.associateBy { it.id }
    fun byId(id: String): Genre? = byIdMap[id]
    fun name(id: String): String = byIdMap[id]?.name ?: id

    /** ¿De qué género es este artista según los ejemplos? (null si no está en ninguno) */
    // nombre exacto (no «contiene»: si no, «Mora» sería también «Morat»)
    private val keyToGenre by lazy { HashMap<String, String>().also { m -> ALL.forEach { g -> g.artists.forEach { a -> m.putIfAbsent(Taste.artistKey(a), g.id) } } } }
    fun ofArtist(artist: String): String? = Taste.artistKey(artist).takeIf { it.isNotEmpty() }?.let { keyToGenre[it] }
}
