package app.dizarkadasim

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Android'e bağlı olmayan bütün kararlar burada; testleri MantikTest'te. */

data class Cevap(val metin: String, val sonuc: String, val karsilik: String, val sonra: String = "", val diz: Boolean = false)

data class Hareket(
    val id: String, val ad: String, val sabit: Int, val tut: Int, val iki: Boolean,
    val kurulum: String, val yap: String, val hisset: String, val dikkat: String, val sorun: String,
    val soru: String, val cevaplar: List<Cevap>,
    val yer: String, val dizYuku: Boolean, val yukari: Long, val asagi: Long, val birak: String, val gecis: String, val aynala: Boolean,
)

fun JSONArray.metinler() = (0 until length()).map { getString(it) }

class Icerik(json: String) {
    private val k = JSONObject(json)
    val adimHedefi = k.getInt("adimHedefi")
    val programlar = k.getJSONArray("programlar").let { a -> (0 until a.length()).map { a.getJSONArray(it).metinler() } }
    val hafif = k.getJSONArray("hafif").metinler()
    val oturarak = k.getJSONArray("oturarak").metinler()
    val hareketler = k.getJSONArray("hareketler").let { a -> (0 until a.length()).map { oku(a.getJSONObject(it)) } }.associateBy { it.id }
    val karsilama = k.getJSONArray("karsilama").metinler()
    val karsilamaSonra = k.getJSONArray("karsilamaSonra").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getInt("seans") to o.getJSONArray("m").metinler() } } }
    val donus: String = k.getString("donus")
    val sarkti: String = k.getString("sarkti")
    val donusHafif: String = k.getString("donusHafif")
    val durKurali: String = k.getString("durKurali")
    val kalkis: String = k.getString("kalkis")
    val bitis = k.getJSONArray("bitis").metinler()
    val bildirimHareket = k.getJSONObject("bildirim").getJSONArray("hareket").metinler()
    val bildirimYuruyus = k.getJSONObject("bildirim").getJSONArray("yuruyus").metinler()
    val bildirimOzet: String = k.getJSONObject("bildirim").getString("ozet")

    private fun oku(o: JSONObject): Hareket {
        val c = o.getJSONArray("cevaplar")
        return Hareket(
            o.getString("id"), o.getString("ad"), o.optInt("sabit", 0), o.getInt("tut"), o.getBoolean("iki"),
            o.getString("kurulum"), o.getString("yap"), o.getString("hisset"), o.getString("dikkat"), o.getString("sorun"),
            o.getString("soru"),
            (0 until c.length()).map { i -> c.getJSONObject(i).let { Cevap(it.getString("t"), it.getString("s"), it.getString("c"), it.optString("sonra"), it.optBoolean("diz")) } },
            o.getString("yer"), o.getBoolean("dizYuku"), o.optLong("yukari", 1200), o.optLong("asagi", 1900), o.getString("birak"),
            o.optString("gecis", "Güzel. Şimdi öbür tarafa geç."), o.optBoolean("aynala"),
        )
    }
}

const val ILK_TEKRAR = 6
const val EN_AZ = 3
const val HAFIF_TEKRAR = 5
const val MOLA_GUN = 13L // haftada bir gelen hareket de en az bir kez atlansın
const val KILIT_SONRASI = 3
const val EN_COK = 12
const val ARTIS_ICIN_IYI = 6 // haftada 3 seansla yaklaşık iki hafta

data class HareketDurumu(
    val tekrar: Int = ILK_TEKRAR, val iyi: Int = 0, val agri: Int = 0, val dinlen: Long = 0, val gorulme: Int = 0,
    val son: String = "", val uyari: String = "",
)

/** Harekete verilen cevap bir sonraki seansı nasıl değiştirir? Hafif günün "iyi"si artışa sayılmaz. */
fun HareketDurumu.sonra(sonuc: String, bugun: Long, uyari: String = "", hafif: Boolean = false): HareketDurumu {
    val d = copy(gorulme = gorulme + 1, son = sonuc, uyari = uyari)
    return when (sonuc) {
        "agri" -> if (agri + 1 >= 2) d.copy(tekrar = minOf(tekrar, EN_AZ), iyi = 0, agri = 0, dinlen = bugun + MOLA_GUN)
                  else d.copy(tekrar = minOf(tekrar, maxOf(EN_AZ, tekrar / 2)), iyi = 0, agri = agri + 1)
        "zor" -> d.copy(tekrar = minOf(tekrar, maxOf(EN_AZ, tekrar - 2)), iyi = 0, agri = 0)
        "iyi" -> if (hafif) d.copy(agri = 0)
                 else if (iyi + 1 >= ARTIS_ICIN_IYI) d.copy(tekrar = minOf(EN_COK, tekrar + 2), iyi = 0, agri = 0)
                 else d.copy(iyi = iyi + 1, agri = 0)
        else -> d.copy(agri = 0)
    }
}

fun HareketDurumu.azalt() = copy(tekrar = minOf(tekrar, maxOf(EN_AZ, tekrar - 2)), iyi = 0)

enum class Diz(val yazi: String) { SORULMADI("sorulmadı"), IYI("iyi"), BIRAZ("biraz ağrılı"), COK("çok ağrılı") }

data class Durum(
    val ad: String = "", val kisi: String = "", val telefon: String = "",
    val kurulum: Int = 0, val onayli: Boolean = false,
    val hareketler: Map<String, HareketDurumu> = emptyMap(),
    val seanslar: List<Long> = emptyList(),
    val gun: Long = 0, val diz: Diz = Diz.SORULMADI, val durdu: Boolean = false, val notlar: List<String> = emptyList(),
    val adim: Int = 0, val sonHam: Long = -1,
    /** Alarm belirtisi. Güne bağlı değildir; yalnız doktorla konuşunca açılır. */
    val kilit: String = "",
    /** Kaç seans daha oturarak ve hafif yapılacak. */
    val yumusak: Int = 0,
    val agriGunleri: List<Long> = emptyList(), val azaltGun: Long = 0,
    /** Bugünün yarım kalabilen seansı. */
    val plan: List<String> = emptyList(), val sira: Int = 0, val yapilan: Int = 0, val seansAgri: Int = 0,
) {
    fun yeniGun(bugun: Long) =
        if (gun == bugun) this else yarimiSay().copy(gun = bugun, diz = Diz.SORULMADI, durdu = false, notlar = emptyList(), adim = 0, plan = emptyList(), sira = 0, yapilan = 0, seansAgri = 0)

    /** Dün en az dört hareket yapıp bırakmışsa o gün sayılır, bugün yeniden yüklenmez. */
    private fun yarimiSay() = if (plan.isNotEmpty() && yapilan >= 4 && gun !in seanslar) copy(seanslar = seanslar + gun) else this

    fun kapali() = kilit.isNotEmpty() || durdu || diz == Diz.COK
    fun yarim() = plan.isNotEmpty() && sira < plan.size
    fun hafifMi() = !onayli || yumusak > 0 || diz == Diz.BIRAZ

    fun kilitle(neden: String) = copy(kilit = neden, durdu = true, notlar = (notlar + neden).distinct(), plan = emptyList())
    fun kilitAc() = copy(kilit = "", durdu = false, diz = Diz.SORULMADI, yumusak = KILIT_SONRASI)
    fun agriylaBitti(bugun: Long) = copy(durdu = true, agriGunleri = (agriGunleri + bugun).distinct().takeLast(20), yumusak = maxOf(yumusak, 1), plan = emptyList(), notlar = (notlar + "Seans ağrı nedeniyle erken bitti").distinct())
    fun tamamladi(bugun: Long) = copy(seanslar = if (bugun in seanslar) seanslar else seanslar + bugun, yumusak = maxOf(0, yumusak - 1), plan = emptyList())
    fun agriTekrar(bugun: Long) = agriGunleri.count { bugun - it <= 14 } >= 2
    fun hepsiniAzalt(bugun: Long) = if (azaltGun == bugun) this else copy(azaltGun = bugun, hareketler = hareketler.mapValues { it.value.azalt() })

    /** Diz ağrıdıysa sıradaki ayakta diz yükleyen hareketler çıkar. */
    fun agriSonrasi(i: Icerik, diz: Boolean) = copy(seansAgri = seansAgri + 1, plan = if (!diz) plan else plan.filterIndexed { n, id -> n <= sira || !i.hareketler.getValue(id).dizYuku })

    /** Sensör açılıştan beri toplamı verir; telefon yeniden başlayınca sıfırdan sayar. */
    fun adimOku(ham: Long, bugun: Long): Durum {
        val d = yeniGun(bugun)
        val fark = when { sonHam < 0 -> 0L; ham >= sonHam -> ham - sonHam; else -> ham }
        return d.copy(adim = d.adim + fark.toInt(), sonHam = ham)
    }

    fun bugunYapti(bugun: Long) = bugun in seanslar

    fun haftaSayisi(bugun: Long): Int {
        val bas = LocalDate.ofEpochDay(bugun).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        return seanslar.count { it in bas..bugun }
    }

    /** Haftada üç gün, araya en az bir gün boşluk. Kaçan gün ertesi güne kayar. */
    fun hareketGunu(bugun: Long): Boolean {
        val son = listOfNotNull(seanslar.lastOrNull(), agriGunleri.lastOrNull()).maxOrNull() ?: return true
        return bugun - son >= 2 && haftaSayisi(bugun) < 3
    }

    fun donuyor(bugun: Long) = seanslar.lastOrNull()?.let { bugun - it >= 8 } ?: false

    fun json(): String = JSONObject().apply {
        put("ad", ad); put("kisi", kisi); put("telefon", telefon); put("kurulum", kurulum); put("onayli", onayli)
        put("hareketler", JSONObject().apply {
            hareketler.forEach { (id, h) -> put(id, JSONArray(listOf(h.tekrar, h.iyi, h.agri, h.dinlen, h.gorulme, h.son, h.uyari))) }
        })
        put("seanslar", JSONArray(seanslar)); put("gun", gun); put("diz", diz.name); put("durdu", durdu)
        put("notlar", JSONArray(notlar)); put("adim", adim); put("sonHam", sonHam)
        put("kilit", kilit); put("yumusak", yumusak); put("agriGunleri", JSONArray(agriGunleri)); put("azaltGun", azaltGun)
        put("plan", JSONArray(plan)); put("sira", sira); put("yapilan", yapilan); put("seansAgri", seansAgri)
    }.toString()

    companion object {
        fun oku(s: String?): Durum {
            if (s.isNullOrEmpty()) return Durum()
            val o = JSONObject(s)
            val h = o.getJSONObject("hareketler")
            val se = o.getJSONArray("seanslar")
            return Durum(
                o.getString("ad"), o.getString("kisi"), o.getString("telefon"), o.getInt("kurulum"), o.getBoolean("onayli"),
                h.keys().asSequence().associateWith { id ->
                    h.getJSONArray(id).let { HareketDurumu(it.getInt(0), it.getInt(1), it.getInt(2), it.getLong(3), it.getInt(4), it.getString(5), it.getString(6)) }
                },
                (0 until se.length()).map { se.getLong(it) }, o.getLong("gun"), Diz.valueOf(o.getString("diz")),
                o.getBoolean("durdu"), o.getJSONArray("notlar").metinler(), o.getInt("adim"), o.getLong("sonHam"),
                o.getString("kilit"), o.getInt("yumusak"), o.getJSONArray("agriGunleri").let { a -> (0 until a.length()).map { a.getLong(it) } }, o.getLong("azaltGun"),
                o.getJSONArray("plan").metinler(), o.getInt("sira"), o.getInt("yapilan"), o.getInt("seansAgri"),
            )
        }
    }
}

data class Adimlik(val hareket: Hareket, val tekrar: Int, val tut: Int) {
    val sure get() = 45 + (if (hareket.iki) 8 else 0) + (if (hareket.iki) 2 else 1) * tekrar * (hareket.yukari + maxOf(tut * 1000L, 500) + hareket.asagi) / 1000
}

fun adimlik(i: Icerik, d: Durum, id: String): Adimlik {
    val h = i.hareketler.getValue(id)
    val hd = d.hareketler[id] ?: HareketDurumu()
    val agrili = hd.son == "agri"
    return when {
        h.sabit > 0 && agrili -> Adimlik(h, (h.sabit + 1) / 2, if (h.tut >= 8) h.tut / 2 else h.tut)
        h.sabit > 0 -> Adimlik(h, h.sabit, h.tut)
        else -> Adimlik(h, if (d.hafifMi()) minOf(hd.tekrar, HAFIF_TEKRAR) else hd.tekrar, h.tut)
    }
}

fun seans(i: Icerik, d: Durum, bugun: Long): List<String> = when {
    d.kapali() -> emptyList()
    !d.onayli || d.yumusak > 0 -> i.oturarak
    d.diz == Diz.BIRAZ -> i.hafif
    else -> i.programlar[d.seanslar.size % i.programlar.size]
}.filter { (d.hareketler[it]?.dinlen ?: 0) <= bugun }

fun dakika(i: Icerik, d: Durum, bugun: Long) = ((seans(i, d, bugun).sumOf { adimlik(i, d, it).sure } + 59) / 60).toInt()

fun karsilama(i: Icerik, d: Durum, bugun: Long, sarkti: Boolean = false): String {
    val n = d.seanslar.size
    return when {
        sarkti -> i.sarkti
        d.yumusak > 0 -> i.donusHafif
        d.donuyor(bugun) -> i.donus
        n < i.karsilama.size -> i.karsilama[n]
        else -> i.karsilamaSonra.last { it.first <= n }.second.let { it[n % it.size] }
    }.replace("{ad}", d.ad)
}

val HATIRLATMA_SAATLERI = listOf(11, 14, 17, 19)
const val OZET_SAATI = 21

/** Saat gelince ne denecek? null ise telefon susar. */
fun hatirlatma(i: Icerik, d: Durum, saat: Int, bugun: Long, adimVar: Boolean = true): Pair<String, String>? {
    val sira = HATIRLATMA_SAATLERI.indexOf(saat)
    val metin = when {
        d.kurulum == 0 -> null
        saat == OZET_SAATI -> i.bildirimOzet.takeIf { d.telefon.isNotEmpty() }
        sira < 0 || d.kapali() -> null
        d.hareketGunu(bugun) && !d.bugunYapti(bugun) -> i.bildirimHareket[sira].replace("{dk}", "${dakika(i, d, bugun)}")
        !adimVar || d.adim >= i.adimHedefi -> null
        saat == 11 && !d.bugunYapti(bugun) -> i.bildirimYuruyus[0]
        saat == 17 -> i.bildirimYuruyus[1].replace("{kalan}", sayi(i.adimHedefi - d.adim))
        else -> null
    } ?: return null
    return metin.split("|").let { it[0] to it[1] }
}

fun sayi(n: Int) = n.toString().reversed().chunked(3).joinToString(".").reversed()

fun ozet(i: Icerik, d: Durum, bugun: Long, adimVar: Boolean = true): String = buildString {
    append("Bugünün özeti\n")
    if (d.kilit.isNotEmpty()) append("DİKKAT: ${d.kilit}. Doktorla konuşana kadar hareket kapalı.\n")
    append(when {
        d.bugunYapti(bugun) -> "Hareket: yapıldı (bu hafta ${d.haftaSayisi(bugun)}/3)"
        d.kapali() -> "Hareket: durduruldu"
        d.yarim() && d.sira > 0 -> "Hareket: yarım kaldı (${d.sira}/${d.plan.size})"
        d.hareketGunu(bugun) -> "Hareket: yapılmadı"
        else -> "Hareket: bugün dinlenme günü (bu hafta ${d.haftaSayisi(bugun)}/3)"
    })
    append(if (adimVar) "\nAdım: ${sayi(d.adim)} / ${sayi(i.adimHedefi)}" else "\nAdım: bu telefonda sayılamıyor")
    append("\nDiz: ${d.diz.yazi}")
    d.notlar.filter { it != d.kilit }.forEach { append("\n- $it") }
}

/** 0532..., +90532..., 532... hepsi 90532... olur. */
fun waNumarasi(s: String): String {
    val r = s.filter { it.isDigit() }.removePrefix("00")
    return when { r.length == 11 && r.startsWith("0") -> "9$r"; r.length == 10 -> "90$r"; else -> r }
}
