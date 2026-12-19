package it.paolofarina.cards

import java.text.Normalizer

/**
 * Una catena nota: il nome con cui la si scrive, il sito da cui prendere il
 * logo e un colore di fondo per il riquadro (una tonalità vicina a quella
 * del marchio, abbastanza scura da reggere il testo bianco).
 */
data class Brand(
    val name: String,
    val domain: String,
    val color: Long,
    val aliases: List<String> = emptyList(),
)

/**
 * Catalogo delle catene più diffuse in Italia. I loghi non sono dentro
 * l'app: vengono scaricati dal sito indicato, una volta, quando serve.
 * Per un negozio che manca basta scrivere il suo sito nella tessera.
 */
val BRANDS: List<Brand> = listOf(
    // Supermercati e discount
    Brand("Conad", "conad.it", 0xFFC8102E),
    Brand("Coop", "e-coop.it", 0xFFC4161C, listOf("Ipercoop", "Unicoop")),
    Brand("Esselunga", "esselunga.it", 0xFF0B4EA2),
    Brand("Carrefour", "carrefour.it", 0xFF1E4E9D),
    Brand("Lidl", "lidl.it", 0xFF0050AA, listOf("Lidl Plus")),
    Brand("Eurospin", "eurospin.it", 0xFF17479E),
    Brand("MD", "mdspa.it", 0xFF1F4E9A),
    Brand("Penny", "penny.it", 0xFFB3141B, listOf("Penny Market")),
    Brand("Aldi", "aldi.it", 0xFF00539F),
    Brand("Pam", "pampanorama.it", 0xFFB5121B, listOf("Pam Panorama", "Panorama")),
    Brand("Despar", "despar.it", 0xFF00693E, listOf("Eurospar", "Interspar")),
    Brand("Crai", "crai-supermercati.it", 0xFF00693E),
    Brand("Famila", "famila.it", 0xFFB3141B),
    Brand("Todis", "todis.it", 0xFFB3141B),
    Brand("Tigre", "oasitigre.it", 0xFFA8500A, listOf("Oasi", "Oasi Tigre")),
    Brand("Iper", "iper.it", 0xFFB3141B, listOf("Iper La grande i")),
    Brand("Bennet", "bennet.com", 0xFFB3141B),
    Brand("Il Gigante", "ilgigante.net", 0xFFB3141B),
    Brand("Tigros", "tigros.it", 0xFFA8500A),
    Brand("Unes", "unes.it", 0xFFB3141B, listOf("U2 Supermercato")),
    Brand("NaturaSì", "naturasi.it", 0xFF3F6B1F),
    Brand("Eataly", "eataly.net", 0xFF5B3A29),

    // Casa, persona, animali
    Brand("Acqua e Sapone", "acquaesapone.it", 0xFF1E5AA8),
    Brand("Tigotà", "tigota.it", 0xFF00707F),
    Brand("Risparmio Casa", "risparmiocasa.com", 0xFFB3141B),
    Brand("Action", "action.com", 0xFF1E5AA8),
    Brand("Arcaplanet", "arcaplanet.it", 0xFF1B7F5C),
    Brand("Maxi Zoo", "maxizoo.it", 0xFF1B7F5C),
    Brand("L'Isola dei Tesori", "isoladeitesori.it", 0xFF1E5AA8, listOf("Isola dei Tesori")),
    Brand("Kiko", "kikocosmetics.com", 0xFF37474F, listOf("Kiko Milano")),
    Brand("Sephora", "sephora.it", 0xFF37474F),
    Brand("Douglas", "douglas.it", 0xFF00707F),
    Brand("Yves Rocher", "yves-rocher.it", 0xFF3F6B1F),
    Brand("Bottega Verde", "bottegaverde.it", 0xFF1B7F5C),
    Brand("L'Erbolario", "erbolario.com", 0xFF3F6B1F, listOf("Erbolario")),
    Brand("Lloyds Farmacia", "lloydsfarmacia.it", 0xFF1B7F5C, listOf("LloydsFarmacia")),

    // Arredo, fai da te, sport, elettronica
    Brand("IKEA", "ikea.com", 0xFF0058A3, listOf("IKEA Family")),
    Brand("Leroy Merlin", "leroymerlin.it", 0xFF3F6B1F),
    Brand("Bricofer", "bricofer.it", 0xFFB3141B),
    Brand("Brico io", "bricoio.it", 0xFFA8500A),
    Brand("Bricocenter", "bricocenter.it", 0xFF1B7F5C),
    Brand("OBI", "obi-italia.it", 0xFFA8500A),
    Brand("Decathlon", "decathlon.it", 0xFF0050AA),
    Brand("Cisalfa", "cisalfasport.it", 0xFFB3141B, listOf("Cisalfa Sport")),
    Brand("MediaWorld", "mediaworld.it", 0xFFB3141B, listOf("Media World")),
    Brand("Unieuro", "unieuro.it", 0xFF1E4E9D),
    Brand("Euronics", "euronics.it", 0xFF17479E),
    Brand("Trony", "trony.it", 0xFFB3141B),
    Brand("Expert", "expert.it", 0xFFA8500A),
    Brand("GameStop", "gamestop.it", 0xFF37474F),

    // Libri, abbigliamento, calzature
    Brand("Feltrinelli", "lafeltrinelli.it", 0xFFB3141B, listOf("La Feltrinelli")),
    Brand("Mondadori", "mondadoristore.it", 0xFFB3141B, listOf("Mondadori Store")),
    Brand("Giunti", "giuntialpunto.it", 0xFF1E4E9D, listOf("Giunti al Punto")),
    Brand("OVS", "ovs.it", 0xFF37474F),
    Brand("Upim", "upim.com", 0xFFB3141B),
    Brand("Coin", "coin.it", 0xFF37474F),
    Brand("Rinascente", "rinascente.it", 0xFF37474F, listOf("La Rinascente")),
    Brand("Calzedonia", "calzedonia.com", 0xFF5B5F97),
    Brand("Intimissimi", "intimissimi.com", 0xFF37474F),
    Brand("Tezenis", "tezenis.com", 0xFF9C2F5A),
    Brand("H&M", "hm.com", 0xFFB3141B, listOf("HM")),
    Brand("Zara", "zara.com", 0xFF37474F),
    Brand("Pittarosso", "pittarosso.com", 0xFFB3141B),
    Brand("Scarpe&Scarpe", "scarpescarpe.com", 0xFFB3141B),
    Brand("Bata", "bata.com", 0xFFB3141B),
    Brand("Foot Locker", "footlocker.it", 0xFF37474F),

    // Carburanti, viaggi, tempo libero, ristorazione
    Brand("Q8", "q8.it", 0xFF17479E, listOf("Q8 Star")),
    Brand("Eni", "eni.com", 0xFF8A6D00, listOf("Enilive", "Eni Live", "Eni Station")),
    Brand("IP", "ip.gruppoapi.com", 0xFF17479E, listOf("IP Plus")),
    Brand("Tamoil", "tamoil.it", 0xFF17479E),
    Brand("Trenitalia", "trenitalia.com", 0xFF00693E, listOf("CartaFreccia", "Carta Freccia")),
    Brand("Italo", "italotreno.com", 0xFF8E1B2B, listOf("Italo Più")),
    Brand("The Space Cinema", "thespacecinema.it", 0xFF37474F, listOf("The Space")),
    Brand("UCI Cinemas", "ucicinemas.it", 0xFF8E1B2B, listOf("UCI")),
    Brand("McDonald's", "mcdonalds.it", 0xFF8A6D00, listOf("McDonalds")),
    Brand("Burger King", "burgerking.it", 0xFFA8500A),
    Brand("Old Wild West", "oldwildwest.it", 0xFF5B3A29),
    Brand("Roadhouse", "roadhouse.it", 0xFF8E1B2B),
    Brand("Flying Tiger", "flyingtiger.com", 0xFF37474F),
)

/**
 * Riduce un nome alla forma con cui lo si confronta: minuscole, senza
 * accenti, "&" come "e", niente punteggiatura, spazi singoli.
 * "Acqua & Sapone" e "acqua e sapone" diventano la stessa cosa.
 */
fun normalizeName(text: String): String {
    val plain = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace("&", " e ")
    return plain.replace(Regex("[^a-z0-9]+"), " ").trim()
}

private val BRAND_KEYS: List<Pair<String, Brand>> = BRANDS
    .flatMap { brand -> (listOf(brand.name) + brand.aliases).map { normalizeName(it) to brand } }
    // Le chiavi più lunghe prima: "pam panorama" va provata prima di "pam".
    .sortedByDescending { it.first.length }

/**
 * La catena che corrisponde al nome di una tessera, se c'è. Vale il nome
 * esatto oppure il nome seguito da altro: "Conad City", "Coop Lazio".
 */
fun findBrand(cardName: String): Brand? {
    val name = normalizeName(cardName)
    if (name.isEmpty()) return null
    return BRAND_KEYS.firstOrNull { (key, _) -> name == key || name.startsWith("$key ") }?.second
}

/** Catene da proporre mentre si scrive il nome, dopo almeno due lettere. */
fun suggestBrands(typed: String, limit: Int = 4): List<Brand> {
    val prefix = normalizeName(typed)
    if (prefix.length < 2) return emptyList()
    return BRANDS
        .filter { brand ->
            val key = normalizeName(brand.name)
            key.startsWith(prefix) && key != prefix
        }
        .take(limit)
}

/** Parole che, scritte al posto del sito, significano "nessun logo". */
val SITE_OPT_OUT = setOf("no", "-", "nessuno")

private val DOMAIN_PATTERN = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*\\.[a-z]{2,}$")

/**
 * Ripulisce quello che l'utente scrive come sito: toglie "https://", "www."
 * e l'eventuale percorso. Restituisce null se non resta un dominio valido.
 */
fun cleanDomain(typed: String): String? {
    val domain = typed.trim().lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore('?')
        .removePrefix("www.")
    return domain.takeIf { it.length <= 100 && DOMAIN_PATTERN.matches(it) }
}

/**
 * Il sito da cui prendere il logo di una tessera: quello scritto a mano se
 * c'è, altrimenti quello della catena riconosciuta dal nome.
 */
fun logoDomainFor(name: String, site: String): String? =
    if (site.isNotBlank()) cleanDomain(site) else findBrand(name)?.domain
