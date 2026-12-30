package app.dizarkadasim

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.*
import android.content.res.ColorStateList
import android.net.Uri
import android.os.*
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.*
import android.widget.*

private const val YESIL = 0xFF0B7A5B.toInt()
private const val ACIK = 0xFFE3F3ED.toInt()
private const val YAZI = 0xFF17201C.toInt()
private const val SOLUK = 0xFF46534D.toInt()
private const val KIRMIZI = 0xFFB3261E.toInt()
private const val ZEMIN = 0xFFF3F7F5.toInt()

class AnaEkran : Activity() {
    private lateinit var ses: Ses
    private lateinit var i: Icerik
    private val el = Handler(Looper.getMainLooper())
    private var geri: (() -> Unit)? = null
    private var ekran = ""
    private var calisma: Calisma? = null

    private var plan: List<Adimlik> = emptyList()
    private var sira = 0
    private var yapilan = 0
    private var kesildi = false // sayarken telefon çaldı ya da uygulamadan çıkıldı

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        @Suppress("DEPRECATION") window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        i = Depo.icerik(this); ses = Ses(this)
        kanallar(this); Hatirlatici.kur(this)
        ac(intent)
    }

    override fun onNewIntent(n: Intent) { super.onNewIntent(n); setIntent(n); if (ekran != "seans") ac(n) }

    override fun onResume() {
        super.onResume()
        AdimServisi.baslat(this)
        if (kesildi) { kesildi = false; hazirlik() }
        if (ekran == "ana") ana()
        if (ekran == "kurulum") kurulum(kurulumSirasi)
    }

    override fun onPause() { super.onPause(); kesildi = ekran == "seans" && calisma != null; calisma?.dur(); ses.sus() }
    override fun onDestroy() { el.removeCallbacksAndMessages(null); ses.kapat(); super.onDestroy() }
    @SuppressLint("MissingSuperCall") @Deprecated("") override fun onBackPressed() { geri?.invoke() ?: moveTaskToBack(true) }

    private fun ac(n: Intent?) {
        val d = Depo.al(this)
        if (d.kurulum == 0) return kurulum(kurulumSirasi)
        when (n?.getStringExtra("ne")) {
            "basla" -> if (d.hareketGunu(bugun()) && !d.bugunYapti(bugun()) && !d.durdu) dizSorusu() else ana()
            "ozet" -> { ana(); gonder() }
            else -> ana()
        }
    }

    // ---------- görünüm parçaları ----------
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun yuvarlak(renk: Int, r: Int = 18, kenar: Int = 0) = GradientDrawable().apply { setColor(renk); cornerRadius = dp(r).toFloat(); if (kenar != 0) setStroke(dp(2), kenar) }

    private fun yazi(m: String, boy: Float = 22f, renk: Int = YAZI, kalin: Boolean = false, orta: Boolean = false) = TextView(this).apply {
        text = m; textSize = boy; setTextColor(renk); if (kalin) typeface = Typeface.DEFAULT_BOLD; if (orta) gravity = Gravity.CENTER
        setLineSpacing(0f, 1.12f)
    }

    private fun dugme(m: String, zemin: Int = YESIL, renk: Int = Color.WHITE, boy: Float = 25f, f: () -> Unit) = TextView(this).apply {
        text = m; textSize = boy; setTextColor(renk); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        minHeight = dp(68); setPadding(dp(14), dp(12), dp(14), dp(12))
        background = RippleDrawable(ColorStateList.valueOf(0x33000000), yuvarlak(zemin), null)
        isClickable = true; isFocusable = true
        setOnClickListener { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); f() }
    }

    private fun LinearLayout.ekle(v: View, ust: Int = 14, h: Int = -2): View { addView(v, LinearLayout.LayoutParams(-1, h).apply { topMargin = dp(ust) }); return v }
    private fun dikey(f: LinearLayout.() -> Unit) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; f() }
    private fun kart(f: LinearLayout.() -> Unit) = dikey(f).apply { background = yuvarlak(ZEMIN, 20, 0xFFD8E2DD.toInt()); setPadding(dp(16), dp(4), dp(16), dp(16)) }

    /** Üst şerit, kaydırılabilen orta, altta hep görünen düğmeler. */
    private fun sayfa(ad: String, baslik: String, renk: Int = YESIL, alt: LinearLayout.() -> Unit = {}, orta: LinearLayout.() -> Unit) {
        ekran = ad; el.removeCallbacksAndMessages(null)
        if (ad != "seans") { calisma?.dur(); calisma = null; window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        window.statusBarColor = renk
        setContentView(dikey {
            setBackgroundColor(Color.WHITE); fitsSystemWindows = true
            addView(yazi(baslik, 27f, Color.WHITE, true).apply { setBackgroundColor(renk); setPadding(dp(20), dp(14), dp(20), dp(18)) }, LinearLayout.LayoutParams(-1, -2))
            addView(ScrollView(context).apply { isFillViewport = true; addView(dikey { setPadding(dp(18), dp(4), dp(18), dp(18)); orta() }) }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(dikey { setPadding(dp(18), 0, dp(18), dp(18)); alt() }, LinearLayout.LayoutParams(-1, -2))
        })
    }

    private fun ad() = Depo.al(this).ad

    // ---------- kurulum ----------
    private var kurulumSirasi = 1
    private val miui by lazy { Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco") }

    private fun kurulum(n: Int) {
        kurulumSirasi = n; geri = { if (n > 1) kurulum(n - 1) else moveTaskToBack(true) }
        val renk = listOf(0xFF1557B0, 0xFF7A2E9E, 0xFF0B7A5B, 0xFF9A4A00, 0xFFA8245E, 0xFF1557B0, 0xFF7A2E9E, 0xFF0B7A5B)[n - 1].toInt()
        val ileri = { kurulum(n + 1) }
        fun ekranim(baslik: String, metin: String, alt: LinearLayout.() -> Unit, ek: LinearLayout.() -> Unit = {}) = sayfa("kurulum", baslik, renk, alt) {
            ekle(yazi("$n", 92f, renk, true, true), 8); ekle(yazi(metin, 24f, orta = true), 4); ek()
        }
        when (n) {
            1 -> {
                val kutu = EditText(this).apply { textSize = 28f; hint = "Adın"; setText(ad()); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS; gravity = Gravity.CENTER; isSingleLine = true }
                ekranim("Tanışalım", "Merhaba. Benim işim sana hareket yaptırmak. Adın ne?", {
                    ekle(dugme("DEVAM", renk) { val a = kutu.text.toString().trim(); if (a.isEmpty()) kutu.error = "Adını yaz" else { Depo.degistir(this@AnaEkran) { it.copy(ad = a) }; ileri() } })
                }) { ekle(kutu) }
            }
            2 -> {
                val d = Depo.al(this)
                ekranim("Yakının kim?", if (d.kisi.isEmpty()) "Günün özetini kime göndereceksin? Rehberden onu seç." else "Seçtiğin kişi: ${d.kisi}\n\nHer akşam adımını, hareketini ve dizinin durumunu ona gönderebilirsin. Sen göndermeden hiçbir şey gitmez.", {
                    if (d.kisi.isNotEmpty()) ekle(dugme("TAMAM, KABUL", renk) { ileri() })
                    ekle(dugme(if (d.kisi.isEmpty()) "REHBERDEN SEÇ" else "Başkasını seç", if (d.kisi.isEmpty()) renk else ACIK, if (d.kisi.isEmpty()) Color.WHITE else YAZI) {
                        dene(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 7)
                    })
                    if (d.kisi.isEmpty()) ekle(dugme("Şimdi değil", ACIK, YAZI, 21f) { ileri() })
                })
            }
            3 -> ekranim("İzinler", "Adımlarını saymam ve sana haber vermem için izin ver. Çıkan sorularda \"İzin ver\"e dokun.", {
                ekle(dugme("İZİN VER", renk) {
                    val ist = buildList { if (Build.VERSION.SDK_INT >= 29) add(Manifest.permission.ACTIVITY_RECOGNITION); if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS) }.filter { !izinVar(this@AnaEkran, it) }
                    if (ist.isEmpty()) ileri() else { izinSonrasi = true; requestPermissions(ist.toTypedArray(), 5) }
                })
            })
            4 -> ekranim("Pil", "Telefon beni uyutmasın. Çıkan soruda \"İzin ver\"e dokun, sonra buraya dön.", {
                val tamam = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
                if (!tamam) ekle(dugme("İZİN VER", renk) { @SuppressLint("BatteryLife") val x = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")); dene(x, 8) })
                ekle(dugme(if (tamam) "TAMAM, DEVAM" else "Devam", if (tamam) renk else ACIK, if (tamam) Color.WHITE else YAZI) { ileri() })
            })
            5 -> if (!miui) { if (kurulumSirasi == 5) kurulum(6) } else ekranim("Otomatik başlatma", "Açılan listede \"Diz Arkadaşım\"ı bul, yanındaki düğmeyi aç. Sonra geri gel.", {
                ekle(dugme("LİSTEYİ AÇ", renk) { dene(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")), 9) })
                ekle(dugme("Açtım, devam", ACIK, YAZI) { ileri() })
            })
            6 -> ekranim("Ana ekran kutusu", "Adımların ana ekranda dursun. Çıkan soruda \"Ekle\"ye dokun.", {
                val m = getSystemService(AppWidgetManager::class.java)
                if (m.isRequestPinAppWidgetSupported) ekle(dugme("KUTUYU EKLE", renk) { m.requestPinAppWidget(ComponentName(this@AnaEkran, Kutu::class.java), null, null) })
                ekle(dugme("Devam", ACIK, YAZI) { ileri() })
            }).also { geri = { kurulum(if (miui) 5 else 4) } }
            7 -> {
                ekranim("Ses", "Beni duyuyor musun? Duymuyorsan telefonun yanındaki tuşla sesi aç.", {
                    ekle(dugme("DUYUYORUM", renk) { ileri() })
                    ekle(dugme("Bir daha söyle", ACIK, YAZI) { sesDene() })
                })
                sesDene()
            }
            8 -> {
                val bitir = { onay: Boolean ->
                    Depo.degistir(this) { it.copy(kurulum = 1, onayli = onay) }
                    AdimServisi.baslat(this); Kutu.tazele(this); ana()
                }
                ekranim("Son soru", "Doktorun ya da fizyoterapistin bu hareketleri gördü mü, olur dedi mi?", {
                    ekle(dugme("EVET, OLUR DEDİ", renk) { bitir(true) })
                    ekle(dugme("Henüz göstermedim", ACIK, YAZI) { bitir(false) })
                }) { ekle(yazi("Göstermediysen yalnız oturarak yapılan hafif hareketlerle başlarız.", 21f, SOLUK, orta = true)) }
            }
        }
    }

    private fun sesDene() {
        ses.soyle("Merhaba ${ad()}. Ben buradayım. Hareketleri birlikte yapacağız.")
        el.postDelayed({ if (!ses.turkce) dene(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA), 11) }, 2500)
    }

    private fun dene(n: Intent, kod: Int) = try { startActivityForResult(n, kod) } catch (_: Exception) { Toast.makeText(this, "Bu telefonda açılamadı, devam edebilirsin.", Toast.LENGTH_LONG).show() }

    private var izinSonrasi = false
    override fun onRequestPermissionsResult(k: Int, p: Array<String>, s: IntArray) { if (izinSonrasi) { izinSonrasi = false; kurulum(4) } }

    @Deprecated("") override fun onActivityResult(k: Int, s: Int, v: Intent?) {
        if (k != 7 || s != RESULT_OK) return
        val alan = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
        v?.data?.let { u -> contentResolver.query(u, alan, null, null, null)?.use { c -> if (c.moveToFirst()) Depo.degistir(this) { it.copy(kisi = c.getString(0) ?: "", telefon = c.getString(1) ?: "") } } }
        if (ekran == "kurulum") kurulum(2)
    }

    // ---------- ana ekran ----------
    private fun ana() {
        val d = Depo.al(this); val g = bugun()
        geri = null
        val yapacak = d.hareketGunu(g) && !d.bugunYapti(g) && !d.durdu && d.diz != Diz.COK
        sayfa("ana", "Merhaba ${d.ad}") {
            when {
                yapacak -> {
                    ekle(resim("dizacma", "a"), 8, dp(210)); ekle(yazi("Sırada: 15 dakikalık hareket", 24f, kalin = true, orta = true), 4)
                    ekle(dugme("BAŞLA", boy = 32f) { dizSorusu() })
                }
                d.durdu || d.diz == Diz.COK -> ekle(kart { ekle(yazi("Bugün dinlen", 27f, kalin = true)); ekle(yazi("Dizin yarın nasıl olursa ona göre devam ederiz.", 22f, SOLUK), 6) })
                else -> {
                    ekle(kart {
                        ekle(yazi(if (d.bugunYapti(g)) "Bugünkü hareketin tamam" else "Bugün yürüyüş günü", 27f, kalin = true))
                        ekle(yazi(if (d.bugunYapti(g)) "Kasların dinlenirken güçlenir. Şimdi biraz yürümek yeter." else "Kasların bugün dinleniyor. Kısa bir tur dizini açar.", 22f, SOLUK), 6)
                    })
                }
            }
            ekle(kart {
                ekle(yazi("${sayi(d.adim)} adım", 34f, kalin = true))
                ekle(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply { progressDrawable = getDrawable(R.drawable.cubuk); max = i.adimHedefi; progress = d.adim }, 8, dp(16))
                ekle(yazi(if (adimIzni(this@AnaEkran)) "Hedef ${sayi(i.adimHedefi)}. Nereye gidersen telefon cebinde olsun." else "Adım izni kapalı. Açmak için buraya dokun.", 20f, SOLUK), 8)
                if (!adimIzni(this@AnaEkran)) setOnClickListener { dene(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")), 12) }
            }, 18)
            ekle(hafta(d, g), 18)
            if (d.telefon.isNotEmpty()) ekle(dugme("Özeti gönder: ${d.kisi}", ACIK, YAZI, 21f) { gonder() }, 18)
            if (!d.onayli) ekle(dugme("Doktorum hareketlere olur dedi", ACIK, YAZI, 21f) { Depo.degistir(this@AnaEkran) { it.copy(onayli = true) }; ana() })
            ekle(dugme("Bütün hareketleri gör", ACIK, YAZI, 21f) { hepsi() })
        }
    }

    private fun hafta(d: Durum, g: Long) = kart {
        val n = d.haftaSayisi(g)
        ekle(yazi(if (n >= 3) "Bu haftayı tamamladın" else "Bu hafta $n / 3", 24f, kalin = true))
        addView(LinearLayout(context).apply { for (k in 0 until 3) addView(View(context).apply { background = yuvarlak(if (k < n) YESIL else 0xFFCBDAD3.toInt(), 10) }, LinearLayout.LayoutParams(0, dp(26), 1f).apply { rightMargin = dp(8) }) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }

    private fun gonder() {
        val d = Depo.al(this)
        if (d.telefon.isNotEmpty()) try { startActivity(whatsapp(this, d)) } catch (_: Exception) { Toast.makeText(this, "WhatsApp açılamadı.", Toast.LENGTH_LONG).show() }
    }

    private fun hepsi() {
        geri = { ana() }
        sayfa("hepsi", "Hareketler", alt = { ekle(dugme("GERİ") { ana() }) }) {
            ekle(yazi("Bu listeyi doktoruna ya da fizyoterapistine gösterebilirsin.", 20f, SOLUK))
            i.hareketler.values.forEach { h -> ekle(kart {
                ekle(yazi(h.ad, 24f, kalin = true))
                ekle(LinearLayout(context).apply { for (y in listOf("a", "b")) addView(resim(h.id, y), LinearLayout.LayoutParams(0, dp(170), 1f)) }, 6)
                ekle(yazi(h.yap, 20f), 6)
            }) }
        }
    }

    // ---------- seans ----------
    private fun secenek(baslik: String, soru: String, liste: List<Triple<String, Int, () -> Unit>>) {
        sayfa("soru", baslik) {
            ekle(yazi(soru, 27f, kalin = true), 18)
            liste.forEach { (m, r, f) -> ekle(dugme(m, r, if (r == ACIK) YAZI else Color.WHITE, 23f, f), 16) }
        }
        ses.soyle(soru)
    }

    private fun dizSorusu() {
        geri = { ana() }
        secenek("Başlamadan", "${ad()}, dizin bugün nasıl?", listOf(
            Triple("İyi, her zamanki gibi", YESIL) { diz(Diz.IYI) },
            Triple("Biraz ağrılı", 0xFF8A5A00.toInt()) { diz(Diz.BIRAZ) },
            Triple("Çok ağrıyor", KIRMIZI) { cokAgri() },
        ))
    }

    private fun diz(z: Diz) {
        val d = Depo.degistir(this) { it.copy(diz = z) }
        val son = d.seanslar.lastOrNull()
        if (son != null && bugun() - son <= 4) secenek("Geçen seferden sonra", "Geçen hareketlerden sonra dizin nasıldı?", listOf(
            Triple("Aynıydı ya da iyiydi", YESIL) { hosgeldin(false) },
            Triple("O gün ağrıdı, sonra geçti", ACIK) { hosgeldin(false) },
            Triple("Ağrısı ertesi güne sarktı", 0xFF8A5A00.toInt()) { not("Geçen seansın ağrısı ertesi güne sarkmış, sayılar azaltıldı"); hosgeldin(true) },
        )) else hosgeldin(d.donuyor(bugun()))
    }

    private fun cokAgri() {
        Depo.degistir(this) { it.copy(diz = Diz.COK) }
        secenek("Bir bakalım", "Bunlardan biri var mı? Dizin şiş ve sıcak, kilitleniyor, üstüne basamıyorsun, baldırın şişti ya da ateşin var.", listOf(
            Triple("EVET, VAR", KIRMIZI) { not("Dizde şişlik, kilitlenme, basamama, baldır şişliği ya da ateş bildirdi"); kapat("Bugün hareket yok", "Bu belirtiler için bugün doktorunu ara. Beklemek doğru olmaz. Nefesin daralıyor ya da göğsün ağrıyorsa hemen 112'yi ara.", true) },
            Triple("Hayır, sadece ağrıyor", YESIL) { kapat("Bugün dinlen", "Bugün hareket yapmıyoruz ${ad()}. Dizini zorlamadan evin içinde ara ara dolaş. Yarın yine bakarız. Ağrın birkaç gün böyle sürerse doktorunu ara.", false) },
        ))
    }

    private fun not(m: String) = Depo.degistir(this) { it.copy(notlar = (it.notlar + m).distinct()) }

    private fun kapat(b: String, m: String, acil: Boolean) {
        Depo.degistir(this) { it.copy(durdu = true) }; Kutu.tazele(this)
        geri = { ana() }
        sayfa("kapat", b, if (acil) KIRMIZI else YESIL, {
            val d = Depo.al(this@AnaEkran)
            if (acil) ekle(dugme("112'Yİ ARA", KIRMIZI) { dene(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")), 13) })
            if (d.telefon.isNotEmpty()) ekle(dugme("Ara: ${d.kisi}") { dene(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", d.telefon, null)), 13) })
            ekle(dugme("Tamam", ACIK, YAZI) { ana() })
        }) { ekle(yazi(m, 25f), 20) }
        ses.soyle(m)
    }

    private fun hosgeldin(azalt: Boolean) {
        val d = Depo.al(this); val m = karsilama(i, d, bugun())
        if (azalt) Depo.degistir(this) { x -> x.copy(hareketler = x.hareketler.mapValues { it.value.azalt() }) }
        plan = seans(i, Depo.al(this), bugun()); sira = 0; yapilan = 0
        val ek = if (d.diz == Diz.BIRAZ) " Bugün hafif hareketler seçtim, dizini yormayacağız." else ""
        sayfa("hosgeldin", "Hazır mısın?", alt = { ekle(dugme("HAZIRIM") { hazirlik() }) }) {
            ekle(yazi(m + ek, 26f), 20)
            ekle(kart { ekle(yazi("Yanına al", 23f, kalin = true)); ekle(yazi("Sağlam bir sandalye, bir havlu${if (plan.any { it.hareket.id == "sise" }) ", iki küçük su şişesi" else ""} ve su. Ayağında kaymayan ayakkabı olsun.", 21f), 6) }, 22)
        }
        ses.soyle(m + ek)
    }

    private fun resim(id: String, yuz: String) = ImageView(this).apply {
        @SuppressLint("DiscouragedApi") val r = resources.getIdentifier("m_${id}_$yuz", "drawable", packageName)
        setImageResource(r); scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = i.hareketler.getValue(id).ad
    }

    private fun hazirlik() {
        if (sira >= plan.size) return bitti()
        val (h, t) = plan[sira]; val hd = Depo.al(this).hareketler[h.id] ?: HareketDurumu()
        geri = { dur() }
        val sayim = if (h.tut >= 8) "${h.sabit} kere, ${h.tut} saniye" else "$t kere" + (if (h.iki) ", iki tarafa da" else "")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sayfa("seans", "${sira + 1} / ${plan.size}  ${h.ad}", alt = {
            ekle(dugme("YERİMİ ALDIM") { calis(h, t, hd) })
            ekle(dugme("Bir daha anlat", ACIK, YAZI, 21f) { ses.soyle(h.kurulum) }, 10)
        }) {
            ekle(resim(h.id, "a"), 6, dp(230)); ekle(yazi(h.kurulum, 23f), 8); ekle(yazi(sayim, 22f, YESIL, true), 10)
        }
        ses.soyle(if (hd.gorulme < 3) "Sıradaki hareket, ${h.ad}. ${h.kurulum}" else "Sıradaki, ${h.ad}. Yerini al.")
    }

    private fun calis(h: Hareket, tekrar: Int, hd: HareketDurumu) {
        val a = resim(h.id, "a"); val b = resim(h.id, "b").apply { alpha = 0f }
        val sayac = yazi("Dinle", 64f, YESIL, true, true); val alt = yazi(h.yap, 23f, orta = true)
        calisma?.dur()
        val c = Calisma(h, tekrar, hd.gorulme, a, b, sayac, alt); calisma = c
        geri = { dur() }
        sayfa("seans", h.ad, alt = {
            ekle(LinearLayout(context).apply {
                addView(dugme("Ne hissetmeliyim?", ACIK, YAZI, 20f) { nasil(h, tekrar, hd) }, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = dp(10) })
                addView(dugme("DUR, AĞRIDI", KIRMIZI, Color.WHITE, 20f) { dur() }, LinearLayout.LayoutParams(0, -1, 1f))
            })
        }) {
            ekle(FrameLayout(context).apply { addView(a, -1, -1); addView(b, -1, -1) }, 6, dp(230)); ekle(sayac, 0); ekle(alt, 4)
            ekle(dugme("Bitirdim, geç", ACIK, YAZI, 20f) { c.dur(); soru(h) }, 20)
        }
        c.basla()
    }

    /** Sayarken doğru anda doğru şeyi söyleyen mentor. */
    private inner class Calisma(val h: Hareket, val tekrar: Int, val gorulme: Int, val a: View, val b: View, val sayac: TextView, val alt: TextView) {
        private val z = Handler(Looper.getMainLooper())
        private var n = 0; private var taraf = 1; private var canli = true

        fun dur() { canli = false; z.removeCallbacksAndMessages(null); a.animate().cancel(); b.animate().cancel() }
        fun basla() = ses.soyle(if (gorulme < 3) h.yap + " Başlıyoruz." else "Başlıyoruz.") { if (canli) bir() }
        private fun soyle(m: String) { alt.text = m; ses.soyle(m) }
        private fun poz(yukari: Boolean) { b.animate().alpha(if (yukari) 1f else 0f).setDuration(500) }

        private fun bir() {
            if (!canli) return
            n++; sayac.text = "$n / $tekrar"; poz(true)
            val orta = (tekrar + 1) / 2
            when {
                tekrar > 3 && n == 2 && taraf == 1 -> soyle(h.hisset)
                n == orta && tekrar <= 3 -> soyle(if (taraf == 1) h.hisset else h.dikkat)
                n == tekrar - 1 && tekrar > 3 -> soyle(if (h.iki && taraf == 1) h.dikkat else if (h.iki) "Nefesini tutma. Son iki." else h.dikkat)
                !ses.konusuyor() -> ses.soyle("$n")
            }
            val tut = maxOf(h.tut * 1000L, 700L)
            z.postDelayed({ poz(false) }, 900 + tut)
            z.postDelayed({ if (n < tekrar) bir() else tarafBitti() }, 900 + tut + 1700)
        }

        private fun tarafBitti() {
            if (!canli) return
            if (h.iki && taraf == 1) { taraf = 2; n = 0; sayac.text = "Öbür taraf"; alt.text = "Şimdi öbür tarafa geç"; ses.soyle("Güzel. Şimdi öbür tarafa geç.") { z.postDelayed({ bir() }, 2500) } }
            else { canli = false; sayac.text = "Bitti"; ses.soyle("Tamam, bırak. Bir nefes al.") { if (calisma === this) soru(h) } }
        }
    }

    private fun nasil(h: Hareket, t: Int, hd: HareketDurumu) {
        calisma?.dur(); geri = { calis(h, t, hd) }
        sayfa("seans", "Ne hissetmeliyim?", alt = { ekle(dugme("ANLADIM, DEVAM") { calis(h, t, hd) }) }) {
            ekle(kart { ekle(yazi("Normal", 25f, YESIL, true)); ekle(yazi(h.hisset, 23f), 4) }, 16)
            ekle(kart { ekle(yazi("Dikkat et", 25f, 0xFF8A5A00.toInt(), true)); ekle(yazi(h.dikkat, 23f), 4) })
            ekle(kart { ekle(yazi("Normal değil", 25f, KIRMIZI, true)); ekle(yazi(h.sorun, 23f), 4) })
        }
        ses.soyle("Normal olan şu. ${h.hisset} Normal olmayan şu. ${h.sorun}")
    }

    private fun dur() {
        calisma?.dur()
        val (h, t) = plan[sira]; val hd = Depo.al(this).hareketler[h.id] ?: HareketDurumu()
        geri = { hazirlik() }
        secenek("Durduk", "İyi yaptın. Ne oldu?", listOf(
            Triple("Kasım yoruldu", YESIL) { dinlen(h, t, hd) },
            Triple("Eklemim battı ya da ağrıdı", 0xFF8A5A00.toInt()) { cevapla(h, "agri", "Durman doğruydu. ${h.sorun} Bir dahakine daha az yapacağız.") },
            Triple("Başım döndü, göğsüm sıkıştı ya da nefesim daraldı", KIRMIZI) { not("Hareket sırasında baş dönmesi, göğüs sıkışması ya da nefes darlığı bildirdi"); kapat("Hemen otur", "Hareketi bıraktık. Otur ve dinlen. Göğsün sıkışıyorsa, nefesin daralıyorsa ya da birkaç dakikada geçmezse hemen 112'yi ara.", true) },
            Triple("Bugünlük yeter", ACIK) { if (yapilan >= 3) bitti() else ana() },
        ))
    }

    private fun dinlen(h: Hareket, t: Int, hd: HareketDurumu) {
        val m = "Kas yorgunluğu normal, kasın böyle güçlenir. Yarım dakika dinlen, bir yudum su iç."
        geri = { hazirlik() }
        sayfa("seans", "Biraz dinlen", alt = { ekle(dugme("DEVAM EDELİM") { calis(h, t, hd) }); ekle(dugme("Bu hareketi geç", ACIK, YAZI, 21f) { cevapla(h, "zor", "Olur. Bir dahakine sayıyı azaltıyorum.") }, 10) }) { ekle(yazi(m, 26f), 20) }
        ses.soyle(m)
    }

    private fun soru(h: Hareket) {
        geri = { dur() }
        secenek(h.ad, h.soru, h.cevaplar.map { c -> Triple(c.metin, if (c.sonuc == "agri") 0xFF8A5A00.toInt() else ACIK) { cevapla(h, c.sonuc, c.karsilik) } })
    }

    private fun cevapla(h: Hareket, sonuc: String, karsilik: String) {
        val once = Depo.al(this).hareketler[h.id] ?: HareketDurumu()
        val yeni = once.sonra(sonuc, bugun())
        Depo.degistir(this) { it.copy(hareketler = it.hareketler + (h.id to yeni)) }
        if (sonuc == "agri") not("${h.ad}: ağrı bildirdi") else yapilan++
        val ek = when {
            yeni.dinlen > bugun() -> " Bu hareket iki kez üst üste ağrıttı. Bir hafta ara veriyoruz, doktoruna ya da fizyoterapistine de söyle."
            h.sabit == 0 && yeni.tekrar > once.tekrar -> " İki haftadır iyi gidiyorsun, bir dahakine ${yeni.tekrar} tekrar yapacağız."
            else -> ""
        }
        val m = karsilik + ek; sira++
        geri = { hazirlik() }
        sayfa("seans", "${ad()}, dinle", alt = { ekle(dugme(if (sira < plan.size) "SIRADAKİ" else "BİTİR") { hazirlik() }) }) { ekle(yazi(m, 27f), 24) }
        ses.soyle(m)
    }

    private fun bitti() {
        if (yapilan == 0) return ana()
        val g = bugun()
        val d = Depo.degistir(this) { if (it.bugunYapti(g)) it else it.copy(seanslar = it.seanslar + g) }
        Kutu.tazele(this); geri = { ana() }
        val m = i.bitis[d.seanslar.size % i.bitis.size].replace("{ad}", d.ad)
        sayfa("bitti", "Bitti", alt = {
            if (d.telefon.isNotEmpty()) ekle(dugme("HABER VER: ${d.kisi}", boy = 22f) { gonder() })
            ekle(dugme("Tamam", ACIK, YAZI) { ana() })
        }) { ekle(yazi(m, 28f, kalin = true), 24); ekle(hafta(d, g), 22); ekle(yazi("Kasın bir iki gün sızlayabilir, bu normal. Dizin şişer ya da ağrısı ertesi güne sarkarsa bir dahaki sefer bana söyle.", 22f, SOLUK), 20) }
        ses.soyle(m)
    }
}
