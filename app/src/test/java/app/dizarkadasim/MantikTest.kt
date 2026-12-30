package app.dizarkadasim

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MantikTest {
    private val i = Icerik(File("src/main/assets/icerik.json").readText())
    private val pzt = LocalDate.of(2027, 1, 4).toEpochDay()
    private val kurulu = Durum(ad = "Ayşe", kurulum = 1, onayli = true, gun = pzt)

    @Test fun `icerik tutarli ve resimler yerinde`() {
        val ids = (i.programlar.flatten() + i.hafif + i.oturarak).toSet()
        assertEquals(ids, i.hareketler.keys)
        i.hareketler.values.forEach { h ->
            assertTrue(h.id, h.cevaplar.any { it.sonuc == "iyi" } && h.cevaplar.any { it.sonuc == "agri" })
            assertTrue(h.id, h.cevaplar.all { it.sonuc in setOf("iyi", "zor", "hissetmedi", "agri") })
            for (y in listOf("a", "b")) assertTrue(h.id, File("src/main/res/drawable-nodpi/m_${h.id}_$y.webp").exists())
        }
    }

    @Test fun `alti iyi seans tekrari artirir, ust sinir gecilmez`() {
        var h = HareketDurumu()
        repeat(5) { h = h.sonra("iyi", pzt) }
        assertEquals(6, h.tekrar)
        h = h.sonra("iyi", pzt); assertEquals(8, h.tekrar)
        repeat(60) { h = h.sonra("iyi", pzt) }
        assertEquals(12, h.tekrar)
    }

    @Test fun `agri azaltir, ust uste ikinci agri bir hafta dinlendirir`() {
        val bir = HareketDurumu(tekrar = 10).sonra("agri", pzt)
        assertEquals(5, bir.tekrar); assertEquals(0, bir.dinlen)
        val iki = bir.sonra("agri", pzt + 2)
        assertEquals(pzt + 9, iki.dinlen)
        val d = kurulu.copy(hareketler = mapOf("kalkma" to iki))
        assertFalse(seans(i, d, pzt + 4).any { it.hareket.id == "kalkma" })
        assertTrue(seans(i, d, pzt + 9).any { it.hareket.id == "kalkma" })
    }

    @Test fun `azaltmak hicbir zaman artirmaz`() {
        for (t in 4..12) { assertTrue(HareketDurumu(tekrar = t).azalt().tekrar <= t); assertTrue(HareketDurumu(tekrar = t).sonra("agri", 0).tekrar <= t) }
    }

    @Test fun `dize gore seans`() {
        assertEquals(9, seans(i, kurulu, pzt).size)
        assertEquals(i.hafif, seans(i, kurulu.copy(diz = Diz.BIRAZ), pzt).map { it.hareket.id })
        assertTrue(seans(i, kurulu.copy(diz = Diz.COK), pzt).isEmpty())
        assertTrue(seans(i, kurulu.copy(durdu = true), pzt).isEmpty())
        assertEquals(i.oturarak, seans(i, kurulu.copy(onayli = false), pzt).map { it.hareket.id })
    }

    @Test fun `haftada uc gun ve arada bosluk`() {
        assertTrue(kurulu.hareketGunu(pzt))
        val d = kurulu.copy(seanslar = listOf(pzt))
        assertFalse(d.hareketGunu(pzt + 1)); assertTrue(d.hareketGunu(pzt + 2)); assertTrue(d.hareketGunu(pzt + 3))
        val uc = kurulu.copy(seanslar = listOf(pzt, pzt + 2, pzt + 4))
        assertFalse(uc.hareketGunu(pzt + 6)); assertTrue(uc.hareketGunu(pzt + 7))
        assertFalse(uc.donuyor(pzt + 7)); assertTrue(uc.donuyor(pzt + 12))
    }

    @Test fun `adim yeniden baslatma ve gun donumu`() {
        var d = kurulu.adimOku(1000, pzt); assertEquals(0, d.adim)
        d = d.adimOku(1500, pzt); assertEquals(500, d.adim)
        d = d.adimOku(200, pzt); assertEquals(700, d.adim)
        d = d.adimOku(260, pzt + 1); assertEquals(60, d.adim)
    }

    @Test fun `israr eder, yapinca ve agrida susar`() {
        for (s in HATIRLATMA_SAATLERI) assertNotNull(hatirlatma(i, kurulu, s, pzt))
        val yapti = kurulu.copy(seanslar = listOf(pzt), adim = 7000)
        val durdu = kurulu.copy(durdu = true)
        for (s in HATIRLATMA_SAATLERI) { assertNull(hatirlatma(i, yapti, s, pzt)); assertNull(hatirlatma(i, durdu, s, pzt)) }
        assertEquals("Anne, 2.000 adım kaldı", hatirlatma(i, yapti.copy(adim = 4000), 17, pzt)!!.first)
        assertNull(hatirlatma(i, durdu, OZET_SAATI, pzt))
        assertNotNull(hatirlatma(i, durdu.copy(telefon = "0532 000 00 00"), OZET_SAATI, pzt))
        assertNull(hatirlatma(i, Durum(), 11, pzt))
    }

    @Test fun `karsilama her seansta var ve ad yerine konur`() {
        for (n in 0..40) { val m = karsilama(i, kurulu.copy(seanslar = List(n) { pzt }), pzt); assertTrue(m.contains("Ayşe")); assertFalse(m.contains("{")) }
    }

    @Test fun `kayit gidip gelir`() {
        val d = kurulu.copy(hareketler = mapOf("kopru" to HareketDurumu(8, 2, 1, 5, 9)), seanslar = listOf(pzt), diz = Diz.BIRAZ, notlar = listOf("x"), adim = 5, sonHam = 99)
        assertEquals(d, Durum.oku(d.json())); assertEquals(Durum(), Durum.oku(null))
    }

    @Test fun `numara ve ozet`() {
        for (n in listOf("0532 000 00 00", "+90 532 000 00 00", "532 000 00 00", "0090 532 000 00 00")) assertEquals("905320000000", waNumarasi(n))
        val m = ozet(i, kurulu.copy(seanslar = listOf(pzt), adim = 4120, diz = Diz.IYI), pzt)
        assertTrue(m, m.contains("yapıldı (bu hafta 1/3)") && m.contains("4.120 / 6.000") && m.contains("Diz: iyi"))
    }
}
