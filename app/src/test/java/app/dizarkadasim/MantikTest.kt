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
        assertEquals(3, iki.tekrar)
        val d = kurulu.copy(hareketler = mapOf("kalkma" to iki))
        assertFalse("kalkma" in seans(i, d, pzt + 9)) // haftada bir gelse de atlanır
        assertTrue("kalkma" in seans(i, d, pzt + 16))
    }

    @Test fun `azaltan cevap hicbir yoldan artirmaz`() {
        for (tk in 1..12) for (ag in 0..1) for (s in listOf("agri", "zor", "hissetmedi")) {
            val h = HareketDurumu(tekrar = tk, agri = ag)
            assertTrue("$tk $ag $s", h.sonra(s, 0).tekrar <= tk); assertTrue(h.azalt().tekrar <= tk)
        }
        assertEquals(6, HareketDurumu(iyi = 5).sonra("iyi", 0, hafif = true).tekrar)
    }

    @Test fun `dize gore seans`() {
        assertEquals(9, seans(i, kurulu, pzt).size)
        assertEquals(i.hafif, seans(i, kurulu.copy(diz = Diz.BIRAZ), pzt))
        assertTrue(seans(i, kurulu.copy(diz = Diz.COK), pzt).isEmpty())
        assertTrue(seans(i, kurulu.copy(durdu = true), pzt).isEmpty())
        assertEquals(i.oturarak, seans(i, kurulu.copy(onayli = false), pzt))
    }

    @Test fun `alarm belirtisi gunler gecse de kilitli kalir`() {
        var d = kurulu.kilitle("Göğüs sıkışması")
        for (g in 0..30L) {
            d = d.yeniGun(pzt + g)
            assertTrue(d.kapali()); assertTrue(seans(i, d, pzt + g).isEmpty())
            for (s in HATIRLATMA_SAATLERI) assertNull(hatirlatma(i, d, s, pzt + g))
            assertTrue(ozet(i, d, pzt + g).contains("DİKKAT: Göğüs sıkışması"))
        }
        d = d.kilitAc()
        repeat(KILIT_SONRASI) { n -> assertEquals(i.oturarak, seans(i, d, pzt + 40 + n)); d = d.yeniGun(pzt + 40 + n).tamamladi(pzt + 40 + n) }
        assertEquals(9, seans(i, d, pzt + 60).size)
    }

    @Test fun `seans icinde diz agrisi ayakta yukleri cikarir, ikinci agri bitirir`() {
        var d = kurulu.copy(plan = i.programlar[0], sira = 2, yapilan = 2)
        d = d.agriSonrasi(i, true)
        assertEquals(i.programlar[0].take(3), d.plan.take(3))
        assertTrue(d.plan.drop(3).none { i.hareketler.getValue(it).dizYuku }); assertTrue("duvar" in d.plan)
        assertEquals(i.programlar[0], kurulu.copy(plan = i.programlar[0]).agriSonrasi(i, false).plan)
        d = d.agriSonrasi(i, true); assertEquals(2, d.seansAgri)
        d = d.agriylaBitti(pzt)
        assertTrue(d.kapali()); assertFalse(d.yeniGun(pzt + 1).hareketGunu(pzt + 1)); assertTrue(d.yeniGun(pzt + 2).hareketGunu(pzt + 2))
        assertEquals(i.oturarak, seans(i, d.yeniGun(pzt + 2), pzt + 2))
        assertFalse(d.agriTekrar(pzt)); assertTrue(d.agriylaBitti(pzt + 5).agriTekrar(pzt + 5))
    }

    @Test fun `soz verilen degisiklik sonraki seansta uygulanir`() {
        i.hareketler.values.forEach { h ->
            h.cevaplar.filter { it.sonuc == "agri" }.forEach { assertTrue(h.id, it.sonra.isNotEmpty()) }
            val c = h.cevaplar.first { it.sonuc == "agri" }
            val d = kurulu.copy(hareketler = mapOf(h.id to HareketDurumu().sonra("agri", pzt, c.sonra)))
            val a = adimlik(i, d, h.id); val n = adimlik(i, kurulu, h.id)
            assertTrue(h.id, a.tekrar < n.tekrar); assertEquals(c.sonra, d.hareketler.getValue(h.id).uyari)
        }
        assertEquals("", HareketDurumu(uyari = "x").sonra("iyi", 0).uyari)
        assertEquals(10, adimlik(i, kurulu.copy(hareketler = mapOf("baldir" to HareketDurumu(son = "agri"))), "baldir").tut)
    }

    @Test fun `sure soylendigi gibi`() {
        for (n in 0..2) { val dk = dakika(i, kurulu.copy(seanslar = List(n) { 0L }), pzt); assertTrue("program $n: $dk", dk in 12..18) }
        assertTrue(dakika(i, kurulu.copy(onayli = false), pzt) in 5..11)
    }

    @Test fun `yatarak hareketler sonda, tek seferde`() {
        for (p in i.programlar) { val y = p.map { i.hareketler.getValue(it).yer == "yat" }; assertEquals(y.sorted(), y) }
    }

    @Test fun `yarim kalan seans ayni gun surer, dorduncuden sonra sayilir`() {
        val d = kurulu.copy(plan = i.programlar[0], sira = 5, yapilan = 5)
        assertTrue(d.yeniGun(pzt).yarim()); assertFalse(d.yeniGun(pzt + 1).yarim())
        assertEquals(listOf(pzt), d.yeniGun(pzt + 1).seanslar)
        assertTrue(d.copy(yapilan = 2).yeniGun(pzt + 1).seanslar.isEmpty())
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
        assertNull(hatirlatma(i, yapti.copy(adim = 0), 17, pzt, adimVar = false))
        assertNull(hatirlatma(i, Durum(), 11, pzt))
    }

    @Test fun `karsilama her seansta var ve ad yerine konur`() {
        assertNotEquals(karsilama(i, kurulu.copy(seanslar = List(8) { pzt }), pzt), karsilama(i, kurulu.copy(seanslar = List(60) { pzt }), pzt))
        for (n in 0..160) { val m = karsilama(i, kurulu.copy(seanslar = List(n) { pzt }), pzt); assertTrue(m.contains("Ayşe")); assertFalse(m.contains("{")) }
    }

    @Test fun `kayit gidip gelir`() {
        val d = kurulu.copy(hareketler = mapOf("kopru" to HareketDurumu(8, 2, 1, 5, 9, "agri", "u")), kilit = "k", yumusak = 2, agriGunleri = listOf(3L), azaltGun = 4, plan = listOf("kopru"), sira = 1, yapilan = 1, seansAgri = 1, seanslar = listOf(pzt), diz = Diz.BIRAZ, notlar = listOf("x"), adim = 5, sonHam = 99)
        assertEquals(d, Durum.oku(d.json())); assertEquals(Durum(), Durum.oku(null))
    }

    @Test fun `numara ve ozet`() {
        for (n in listOf("0532 000 00 00", "+90 532 000 00 00", "532 000 00 00", "0090 532 000 00 00")) assertEquals("905320000000", waNumarasi(n))
        val m = ozet(i, kurulu.copy(seanslar = listOf(pzt), adim = 4120, diz = Diz.IYI), pzt)
        assertTrue(m, m.contains("yapıldı (bu hafta 1/3)") && m.contains("4.120 / 6.000") && m.contains("Diz: iyi"))
    }
}
