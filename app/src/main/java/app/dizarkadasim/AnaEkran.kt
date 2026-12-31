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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.*
import android.widget.*

private const val YESIL = 0xFF0B7A5B.toInt()
private const val ACIK = 0xFFE3F3ED.toInt()
private const val YAZI = 0xFF17201C.toInt()
private const val SOLUK = 0xFF46534D.toInt()
private const val SARI = 0xFF8A5A00.toInt()
private val TR = java.util.Locale("tr", "TR")
private const val KIRMIZI = 0xFFB3261E.toInt()
private const val ZEMIN = 0xFFF3F7F5.toInt()

class AnaEkran : Activity() {
    private lateinit var ses: Ses
    private lateinit var i: Icerik
    private val el = Handler(Looper.getMainLooper())
    private var geri: (() -> Unit)? = null
    private var ekran = ""
    private var calisma: Calisma? = null

    private var devam = 0 to 1 // yarım kalan hareketin tekrarı ve tarafı
    private var kesildi = false // sayarken telefon çaldı ya da uygulamadan çıkıldı
    private var ekranGunu = 0L
    private val seansta get() = ekran in setOf("soru", "hosgeldin", "hazirlik", "sayim", "ara")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        @Suppress("DEPRECATION") window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        i = Depo.icerik(this); ses = Ses(this)
        kanallar(this); Hatirlatici.kur(this)
        ac(intent)
    }

    override fun onNewIntent(n: Intent) { super.onNewIntent(n); setIntent(n); if (!seansta || ekranGunu != bugun() || n.getStringExtra("ne") == "ozet") ac(n) }

    override fun onResume() {
        super.onResume()
        AdimServisi.baslat(this)
        if (ekran != "kurulum" && ekranGunu != bugun()) ac(intent) // dünden açık kalmış
        else if (kesildi) hazirlik()
        else if (ekran == "ana") ana()
        else if (ekran == "kurulum") kurulum(kurulumSirasi)
        kesildi = false
    }

    override fun onPause() {
        super.onPause()
        kesildi = ekran == "sayim"; calisma?.let { devam = it.konum(); it.dur() }
        el.removeCallbacksAndMessages(null); ses.sus()
    }

    override fun onDestroy() { el.removeCallbacksAndMessages(null); ses.kapat(); super.onDestroy() }
    @SuppressLint("MissingSuperCall") @Deprecated("") override fun onBackPressed() { geri?.invoke() ?: moveTaskToBack(true) }

    private fun ac(n: Intent?) {
        val d = Depo.al(this)
        if (d.kurulum == 0) return kurulum(kurulumSirasi)
        val ne = n?.getStringExtra("ne"); n?.removeExtra("ne")
        when (ne) {
            "basla" -> if (yapilacak(d)) basla() else ana()
            "ozet" -> { ana(); gonder() }
            else -> ana()
        }
    }

    private fun yapilacak(d: Durum) = !d.kapali() && !d.bugunYapti(bugun()) && (d.yarim() || d.hareketGunu(bugun()))
    private fun basla() = if (Depo.al(this).yarim()) hazirlik() else dizSorusu()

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
        ekran = ad; ekranGunu = bugun(); el.removeCallbacksAndMessages(null)
        if (ad != "sayim") { calisma?.dur(); calisma = null }
        if (seansta) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
    private var tekAdim = false // ayarlardan tek ekran açıldı
    private val miui by lazy { Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco") }

    private fun kurulum(n: Int) {
        if (n in 5..6 && !miui) return kurulum(if (n >= kurulumSirasi) 7 else 4)
        val don = { tekAdim = false; ayarlar() }
        geri = { if (tekAdim) don() else if (n > 1) kurulum(n - 1) else if (Depo.al(this).kurulum == 1) ana() else moveTaskToBack(true) }
        kurulumSirasi = n
        val renk = listOf(0xFF1557B0, 0xFF7A2E9E, 0xFF0B7A5B, 0xFF9A4A00, 0xFFA8245E, 0xFF1557B0, 0xFF7A2E9E, 0xFF0B7A5B, 0xFF9A4A00)[n - 1].toInt()
        val ileri = { if (tekAdim) don() else kurulum(n + 1) }
        fun ekranim(baslik: String, metin: String, alt: LinearLayout.() -> Unit, ek: LinearLayout.() -> Unit = {}) = sayfa("kurulum", baslik, renk, alt) {
            ekle(yazi("$n", 92f, renk, true, true), 8); ekle(yazi(metin, 24f, orta = true), 4); ek()
        }
        when (n) {
            1 -> {
                val kutu = EditText(this).apply {
                    textSize = 28f; hint = "Adın"; setText(ad()); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS; gravity = Gravity.CENTER; isSingleLine = true
                    addTextChangedListener(object : TextWatcher { // araya telefon girerse yazılan silinmesin
                        override fun afterTextChanged(s: Editable) { Depo.degistir(context) { it.copy(ad = s.toString().trim()) } }
                        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    })
                }
                ekranim("Tanışalım", "Merhaba. Benim işim sana hareket yaptırmak. Adın ne?", {
                    ekle(dugme("DEVAM", renk) { if (ad().isEmpty()) kutu.error = "Adını yaz" else ileri() })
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
                    if (ist.isEmpty()) ileri() else { izinSonrasi = ileri; requestPermissions(ist.toTypedArray(), 5) }
                })
            })
            4 -> ekranim("Pil", "Telefon beni uyutmasın. Çıkan soruda \"İzin ver\"e dokun, sonra buraya dön.", {
                val tamam = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
                if (!tamam) ekle(dugme("İZİN VER", renk) { @SuppressLint("BatteryLife") val x = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, paket()); dene(x, 8) })
                ekle(dugme(if (tamam) "TAMAM, DEVAM" else "Devam", if (tamam) renk else ACIK, if (tamam) Color.WHITE else YAZI) { ileri() })
            })
            5 -> ekranim("Otomatik başlatma", "Açılan listede \"Diz Arkadaşım\"ı bul, yanındaki düğmeyi aç. Sonra geri gel.", {
                ekle(dugme("LİSTEYİ AÇ", renk) { dene(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")), 9) })
                ekle(dugme("Açtım, devam", ACIK, YAZI) { ileri() })
            })
            6 -> ekranim("Pil tasarrufu", "Açılan sayfada \"Kısıtlama yok\"u seç. Sonra geri gel.", {
                ekle(dugme("SAYFAYI AÇ", renk) {
                    dene(Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")).putExtra("package_name", packageName).putExtra("package_label", "Diz Arkadaşım"), 10,
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paket()))
                })
                ekle(dugme("Seçtim, devam", ACIK, YAZI) { ileri() })
            })
            7 -> ekranim("Ana ekran kutusu", "Adımların ana ekranda dursun. Çıkan soruda \"Ekle\"ye dokun.", {
                val m = getSystemService(AppWidgetManager::class.java)
                if (m.isRequestPinAppWidgetSupported) ekle(dugme("KUTUYU EKLE", renk) { m.requestPinAppWidget(ComponentName(this@AnaEkran, Kutu::class.java), null, null) })
                ekle(dugme("Devam", ACIK, YAZI) { ileri() })
            })
            8 -> {
                ekranim("Ses", "Beni duyuyor musun? Duymuyorsan telefonun yanındaki tuşla sesi aç.", {
                    ekle(dugme("DUYUYORUM", renk) { ileri() })
                    ekle(dugme("Bir daha söyle", ACIK, YAZI) { ses.soyle(selam()) })
                }) { ekle(sesUyarisi()) }
                ses.soyle(selam())
            }
            9 -> {
                val bitir = { onay: Boolean ->
                    Depo.degistir(this) { it.copy(kurulum = 1, onayli = onay) }
                    kurulumSirasi = 1; AdimServisi.baslat(this); Kutu.tazele(this); ana()
                }
                ekranim("Son soru", "Doktorun ya da fizyoterapistin bu hareketleri gördü mü, olur dedi mi?", {
                    ekle(dugme("EVET, OLUR DEDİ", renk) { bitir(true) })
                    ekle(dugme("Henüz göstermedim", ACIK, YAZI) { bitir(false) })
                }) { ekle(yazi("Göstermediysen yalnız oturarak yapılan hafif hareketlerle başlarız.", 21f, SOLUK, orta = true)) }
            }
        }
    }

    private fun paket() = Uri.parse("package:$packageName")
    private fun selam() = "Merhaba ${ad()}. Ben buradayım. Hareketleri birlikte yapacağız."

    /** Türkçe ses eksikse görünür; kendiliğinden hiçbir ekran açmaz. */
    private fun sesUyarisi(): View {
        val k = kart {
            ekle(yazi("Telefonda Türkçe ses yok. Yazıları okuyarak da yapabilirsin, ama sesi kurmak daha iyi.", 21f))
            ekle(dugme("SESİ KUR", 0xFF8A5A00.toInt(), Color.WHITE, 22f) { dene(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA), 11, Intent("com.android.settings.TTS_SETTINGS")) })
        }
        k.visibility = if (ses.turkce) View.GONE else View.VISIBLE
        ses.degisti = { k.visibility = if (ses.turkce) View.GONE else View.VISIBLE }
        return k
    }

    private fun dene(n: Intent, kod: Int, yedek: Intent? = null) {
        try { startActivityForResult(n, kod) } catch (_: Exception) {
            if (yedek != null) dene(yedek, kod) else Toast.makeText(this, "Bu telefonda açılamadı, devam edebilirsin.", Toast.LENGTH_LONG).show()
        }
    }

    private var izinSonrasi: (() -> Unit)? = null
    override fun onRequestPermissionsResult(k: Int, p: Array<String>, s: IntArray) { val f = izinSonrasi; izinSonrasi = null; f?.invoke() }

    @Deprecated("") override fun onActivityResult(k: Int, s: Int, v: Intent?) {
        if (k == 11) { ses.kapat(); ses = Ses(this) } // yeni kurulan ses ancak motor yeniden açılınca görünür
        if (k != 7 || s != RESULT_OK) return
        val alan = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
        v?.data?.let { u -> contentResolver.query(u, alan, null, null, null)?.use { c -> if (c.moveToFirst()) Depo.degistir(this) { it.copy(kisi = c.getString(0) ?: "", telefon = c.getString(1) ?: "") } } }
        if (ekran == "kurulum") kurulum(2)
    }

    private fun ayarlar() {
        geri = { ana() }
        fun ac(n: Int) { tekAdim = true; kurulum(n) }
        val d = Depo.al(this)
        sayfa("ayarlar", "Ayarlar", alt = { ekle(dugme("GERİ") { ana() }) }) {
            ekle(dugme("Adım: ${d.ad}", ACIK, YAZI, 22f) { ac(1) })
            ekle(dugme(if (d.kisi.isEmpty()) "Yakınını seç" else "Yakının: ${d.kisi}", ACIK, YAZI, 22f) { ac(2) })
            ekle(dugme("İzinler", ACIK, YAZI, 22f) { ac(3) }); ekle(dugme("Pil izni", ACIK, YAZI, 22f) { ac(4) })
            if (miui) { ekle(dugme("Otomatik başlatma", ACIK, YAZI, 22f) { ac(5) }); ekle(dugme("Pil tasarrufu", ACIK, YAZI, 22f) { ac(6) }) }
            ekle(dugme("Ana ekran kutusu", ACIK, YAZI, 22f) { ac(7) }); ekle(dugme("Ses", ACIK, YAZI, 22f) { ac(8) })
            ekle(dugme(if (d.onayli) "Doktor onayı: var" else "Doktor onayı: yok", ACIK, YAZI, 22f) { onaySor() })
        }
    }

    private fun onaySor() {
        fun yaz(v: Boolean) { Depo.degistir(this) { it.copy(onayli = v, plan = emptyList()) }; ana() }
        secenek("Doktor onayı", "Doktorun ya da fizyoterapistin hareket listesini gördü ve olur dedi mi?", listOf(
            Triple("EVET, GÖRDÜ VE OLUR DEDİ", YESIL) { yaz(true) },
            Triple("Hayır, daha göstermedim", ACIK) { yaz(false) },
        ), "ayarlar")
        geri = { ana() }
    }

    // ---------- ana ekran ----------
    private fun ana() {
        val d = Depo.al(this); val g = bugun()
        geri = null
        sayfa("ana", "Merhaba ${d.ad}") {
            when {
                d.kilit.isNotEmpty() -> {
                    ekle(kart {
                        ekle(yazi("Önce doktorun", 27f, KIRMIZI, true))
                        ekle(yazi("Bana şunu söylemiştin: ${d.kilit.lowercase(TR)}. Doktorunla konuşmadan hareket yapmıyoruz.", 22f), 6)
                    })
                    ekle(dugme("DOKTORUMLA KONUŞTUM", boy = 23f) { kilitSor() })
                    if (d.telefon.isNotEmpty()) ekle(dugme("Ara: ${d.kisi}", ACIK, YAZI, 22f) { ara(d.telefon) })
                }
                yapilacak(d) -> {
                    ekle(resim("dizacma", "a"), 8, dp(210))
                    ekle(yazi(if (d.yarim()) "Kaldığın yer: ${d.sira + 1}. hareket" else "Sırada: yaklaşık ${dakika(i, d, g)} dakikalık hareket", 24f, kalin = true, orta = true), 4)
                    ekle(dugme(if (d.yarim()) "DEVAM ET" else "BAŞLA", boy = 32f) { basla() })
                }
                d.kapali() -> ekle(kart { ekle(yazi("Bugün dinlen", 27f, kalin = true)); ekle(yazi("Dizin yarın nasıl olursa ona göre devam ederiz.", 22f, SOLUK), 6) })
                else -> ekle(kart {
                    ekle(yazi(if (d.bugunYapti(g)) "Bugünkü hareketin tamam" else "Bugün yürüyüş günü", 27f, kalin = true))
                    ekle(yazi(if (d.bugunYapti(g)) "Kasların dinlenirken güçlenir. Şimdi biraz yürümek yeter." else "Kasların bugün dinleniyor. Kısa bir tur dizini açar.", 22f, SOLUK), 6)
                })
            }
            ekle(kart {
                val sensor = adimSensoru(this@AnaEkran) != null; val izin = adimIzni(this@AnaEkran)
                if (!sensor || !izin) {
                    ekle(yazi(if (sensor) "Adım izni kapalı" else "Bu telefon adım saymıyor", 25f, kalin = true))
                    ekle(yazi(if (sensor) "Açmak için buraya dokun." else "Hareketler ve hatırlatmalar yine çalışır.", 20f, SOLUK), 6)
                    if (sensor) setOnClickListener { dene(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paket()), 12) }
                } else {
                    ekle(yazi("${sayi(d.adim)} adım", 34f, kalin = true))
                    ekle(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply { progressDrawable = getDrawable(R.drawable.cubuk); max = i.adimHedefi; progress = d.adim }, 8, dp(16))
                    ekle(yazi("Hedef ${sayi(i.adimHedefi)}. Nereye gidersen telefon cebinde olsun.", 20f, SOLUK), 8)
                }
            }, 18)
            ekle(hafta(d, g), 18)
            ekle(dugme(if (d.telefon.isEmpty()) "Yakınını seç" else "Özeti gönder: ${d.kisi}", ACIK, YAZI, 21f) { if (d.telefon.isEmpty()) { tekAdim = true; kurulum(2) } else gonder() }, 18)
            if (!d.onayli) ekle(dugme("Doktorum hareketlere olur dedi", ACIK, YAZI, 21f) { onaySor() })
            ekle(dugme("Bütün hareketleri gör", ACIK, YAZI, 21f) { hepsi() })
            ekle(dugme("Ayarlar", ACIK, YAZI, 21f) { ayarlar() })
        }
    }

    private fun kilitSor() {
        secenek("Doktorun ne dedi?", "Doktorun hareketlere devam edebileceğini söyledi mi?", listOf(
            Triple("EVET, DEVAM ET DEDİ", YESIL) { Depo.degistir(this) { it.kilitAc() }; Kutu.tazele(this); ana() },
            Triple("Hayır ya da emin değilim", ACIK) { ana() },
        ), "ayarlar")
        geri = { ana() }
    }

    private fun ara(no: String) = dene(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", no, null)), 13)

    private fun hafta(d: Durum, g: Long) = kart {
        val n = d.haftaSayisi(g)
        ekle(yazi(if (n >= 3) "Bu haftayı tamamladın" else "Bu hafta $n / 3", 24f, kalin = true))
        addView(LinearLayout(context).apply { for (k in 0 until 3) addView(View(context).apply { background = yuvarlak(if (k < n) YESIL else 0xFFCBDAD3.toInt(), 10) }, LinearLayout.LayoutParams(0, dp(26), 1f).apply { rightMargin = dp(8) }) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }

    private fun gonder() {
        val d = Depo.al(this)
        if (d.telefon.isNotEmpty()) try { startActivity(whatsapp(this, d)) } catch (_: Exception) { Toast.makeText(this, "WhatsApp açılamadı.", Toast.LENGTH_LONG).show() }
    }

    private fun doz(a: Adimlik) = (if (a.hareket.tut >= 8) "${a.tekrar} kere, ${a.tut} saniye" else "${a.tekrar} kere") + (if (a.hareket.iki) ", iki tarafa da" else "")

    private fun hepsi() {
        geri = { ana() }
        val d = Depo.al(this)
        sayfa("hepsi", "Hareketler", alt = { ekle(dugme("GERİ") { ana() }) }) {
            ekle(yazi("Bu listeyi doktoruna ya da fizyoterapistine göster. Haftada 3 gün, her seferinde en çok 9 hareket. Sayılar 6'dan başlar, iyi gittikçe en çok $EN_COK olur, ağrıda azalır. Günlük adım hedefi ${sayi(i.adimHedefi)}.", 20f, SOLUK))
            i.hareketler.values.forEach { h -> ekle(kart {
                ekle(yazi(h.ad, 24f, kalin = true)); ekle(yazi(doz(adimlik(i, d, h.id)) + if (h.tut in 1..7) ", ${h.tut} saniye tut" else "", 20f, YESIL, true), 4)
                ekle(LinearLayout(context).apply { for (y in listOf("a", "b")) addView(resim(h.id, y), LinearLayout.LayoutParams(0, dp(170), 1f)) }, 6)
                ekle(yazi(h.kurulum + " " + h.yap, 20f), 6)
            }) }
        }
    }

    // ---------- seans ----------
    private fun secenek(baslik: String, soru: String, liste: List<Triple<String, Int, () -> Unit>>, ad: String = "soru") {
        sayfa(ad, baslik) {
            ekle(yazi(soru, 27f, kalin = true), 18)
            liste.forEach { (m, r, f) -> ekle(dugme(m, r, if (r == ACIK) YAZI else Color.WHITE, 23f, f), 16) }
        }
        ses.soyle(soru)
    }

    private fun dizSorusu() {
        secenek("Başlamadan", "${ad()}, dizin bugün nasıl?", listOf(
            Triple("İyi, her zamanki gibi", YESIL) { diz(Diz.IYI) },
            Triple("Biraz ağrılı", SARI) { belirti(false) },
            Triple("Çok ağrıyor", KIRMIZI) { belirti(true) },
        ))
        geri = { ana() }
    }

    private fun belirti(cok: Boolean) {
        if (cok) Depo.degistir(this) { it.copy(diz = Diz.COK) }
        secenek("Bir bakalım", "Bunlardan biri var mı? Dizin şiş ve sıcak, kilitleniyor, üstüne basamıyorsun, baldırın şişti ya da ateşin var.", listOf(
            Triple("EVET, VAR", KIRMIZI) { acil("Dizde şişlik, kilitlenme, basamama, baldır şişliği ya da ateş", "Bugün hareket yok", "Bu belirtiler için bugün doktorunu ara, beklemek doğru olmaz. Nefesin daralıyor ya da göğsün ağrıyorsa hemen 112'yi ara.") },
            Triple("Hayır, sadece ağrıyor", YESIL) {
                if (cok) dinlenmeGunu("Bugün dinlen", "Bugün hareket yapmıyoruz ${ad()}. Dizini zorlamadan evin içinde ara ara dolaş. Yarın yine bakarız. Ağrın birkaç gün böyle sürerse doktorunu ara.") else diz(Diz.BIRAZ)
            },
        ))
        geri = { dizSorusu() }
    }

    private fun diz(z: Diz) {
        val d = Depo.degistir(this) { it.copy(diz = z) }
        val son = d.seanslar.lastOrNull()
        if (son == null || bugun() - son > 4) return hosgeldin(false)
        secenek("Geçen seferden sonra", "Geçen hareketlerden sonra dizin nasıldı?", listOf(
            Triple("Aynıydı ya da iyiydi", YESIL) { hosgeldin(false) },
            Triple("O gün ağrıdı, sonra geçti", ACIK) { hosgeldin(false) },
            Triple("Ağrısı ertesi güne sarktı", SARI) { hosgeldin(true) },
        ))
        geri = { dizSorusu() }
    }

    private fun not(m: String) = Depo.degistir(this) { it.copy(notlar = (it.notlar + m).distinct()) }

    /** Alarm belirtisi: doktorla konuşulana kadar hareketler kapanır. */
    private fun acil(neden: String, b: String, m: String) {
        val d = Depo.degistir(this) { it.kilitle(neden) }; Kutu.tazele(this)
        sayfa("kapat", b, KIRMIZI, {
            ekle(dugme("112'Yİ ARA", KIRMIZI) { ara("112") })
            if (d.telefon.isNotEmpty()) { ekle(dugme("Ara: ${d.kisi}") { ara(d.telefon) }); ekle(dugme("WhatsApp'tan haber ver", ACIK, YAZI, 21f) { gonder() }, 10) }
            ekle(dugme("Tamam", ACIK, YAZI, 21f) { ana() }, 10)
        }) { ekle(yazi(m, 25f), 20) }
        geri = { ana() }; ses.soyle(m)
    }

    private fun dinlenmeGunu(b: String, m: String) {
        val d = Depo.degistir(this) { it.copy(durdu = true, plan = emptyList()) }; Kutu.tazele(this)
        sayfa("kapat", b, alt = {
            if (d.telefon.isNotEmpty()) ekle(dugme("Ara: ${d.kisi}", ACIK, YAZI) { ara(d.telefon) })
            ekle(dugme("TAMAM") { ana() })
        }) { ekle(yazi(m, 25f), 20) }
        geri = { ana() }; ses.soyle(m)
    }

    private fun hosgeldin(sarkti: Boolean) {
        val g = bugun(); val once = Depo.al(this)
        if (sarkti) not("Geçen seansın ağrısı ertesi güne sarkmış, bugün hafif yapıldı")
        val d = Depo.degistir(this) { x ->
            val y = (if (sarkti) x.copy(diz = Diz.BIRAZ) else x).let { if (sarkti || it.donuyor(g)) it.hepsiniAzalt(g) else it }
            y.copy(plan = seans(i, y, g), sira = 0, yapilan = 0, seansAgri = 0)
        }
        devam = 0 to 1
        val n = d.seanslar.size
        val m = karsilama(i, once, g, sarkti) + if (d.diz == Diz.BIRAZ && !sarkti) " Dizin biraz ağrılı olduğu için bugün hafif hareketler seçtim." else ""
        sayfa("hosgeldin", "Hazır mısın?", alt = { ekle(dugme("HAZIRIM") { hazirlik() }) }) {
            ekle(sesUyarisi()); ekle(yazi(m, 25f), 16)
            ekle(kart { ekle(yazi("Ne zaman durmalı?", 23f, KIRMIZI, true)); ekle(yazi(i.durKurali, 21f), 6) }, 18)
            ekle(kart { ekle(yazi("Yanına al", 23f, kalin = true)); ekle(yazi("Sağlam bir sandalye${if ("uyluk" in d.plan) ", bir havlu" else ""}${if ("sise" in d.plan) ", iki küçük su şişesi" else ""} ve su. Ayağında kaymayan ayakkabı olsun.", 21f), 6) }, 14)
        }
        geri = { ana() }
        ses.soyle(if (n < 3 || n % 5 == 0) "$m ${i.durKurali}" else m)
    }

    private fun resim(id: String, yuz: String) = ImageView(this).apply {
        @SuppressLint("DiscouragedApi") val r = resources.getIdentifier("m_${id}_$yuz", "drawable", packageName)
        setImageResource(r); scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = i.hareketler.getValue(id).ad
    }

    private fun simdiki(): Pair<Adimlik, HareketDurumu> { val d = Depo.al(this); val id = d.plan[d.sira]; return adimlik(i, d, id) to (d.hareketler[id] ?: HareketDurumu()) }

    private fun hazirlik() {
        val d = Depo.al(this)
        if (!d.yarim()) return bitti()
        val (a, hd) = simdiki(); val h = a.hareket
        val kalkti = h.yer != "yat" && d.sira > 0 && i.hareketler.getValue(d.plan[d.sira - 1]).yer == "yat"
        val metin = (if (kalkti) i.kalkis + " " else "") + h.kurulum
        sayfa("hazirlik", "${d.sira + 1} / ${d.plan.size}  ${h.ad}", alt = {
            ekle(dugme(if (devam.first > 0) "DEVAM EDELİM" else "YERİMİ ALDIM") { calis() })
            ekle(dugme("Bir daha anlat", ACIK, YAZI, 21f) { ses.soyle("$metin ${hd.uyari}") }, 10)
        }) {
            ekle(resim(h.id, "a"), 6, dp(210))
            if (hd.uyari.isNotEmpty()) ekle(kart { ekle(yazi(hd.uyari, 22f, kalin = true)) }, 8)
            ekle(yazi(metin, 22f), 8); ekle(yazi(doz(a), 22f, YESIL, true), 8)
        }
        geri = { dur() }
        ses.soyle(if (devam.first > 0) "Kaldığın yerden devam edelim. Yerini al." else if (hd.gorulme < 3 || kalkti) "Sıradaki hareket, ${h.ad}. $metin ${hd.uyari}" else "Sıradaki, ${h.ad}. ${hd.uyari} Yerini al.")
    }

    private fun calis() {
        val (x, hd) = simdiki(); val h = x.hareket
        val a = resim(h.id, "a"); val b = resim(h.id, "b").apply { alpha = 0f }
        val sayac = yazi("Dinle", 64f, YESIL, true, true); val alt = yazi(if (hd.son == "agri" && hd.uyari.isNotEmpty()) hd.uyari else h.yap, 23f, orta = true)
        calisma?.dur()
        val c = Calisma(x, hd, a, b, sayac, alt, devam.first, devam.second); calisma = c
        sayfa("sayim", h.ad, alt = {
            ekle(LinearLayout(context).apply {
                addView(dugme("Ne hissetmeliyim?", ACIK, YAZI, 20f) { nasil(h) }, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = dp(10) })
                addView(dugme("DUR", KIRMIZI, Color.WHITE, 26f) { dur() }, LinearLayout.LayoutParams(0, -1, 1f))
            })
        }) {
            ekle(FrameLayout(context).apply { addView(a, -1, -1); addView(b, -1, -1) }, 6, dp(230)); ekle(sayac, 0); ekle(alt, 4)
            ekle(dugme("Bitirdim, geç", ACIK, YAZI, 20f) { soru(h) }, 20)
        }
        geri = { dur() }
        c.basla()
    }

    /** Sayan mentor. Tekrar sırasında yalnız sayı ve "indir" duyulur; açıklama iki tekrar arasında, dinlenirken yapılır. */
    private inner class Calisma(x: Adimlik, val hd: HareketDurumu, val a: View, val b: View, val sayac: TextView, val alt: TextView, var n: Int, var taraf: Int) {
        private val h = x.hareket; private val tekrar = x.tekrar; private val tut = maxOf(x.tut * 1000L, 500L)
        private val z = Handler(Looper.getMainLooper()); private var canli = true; private var ortada = false
        private val agrili = hd.son == "agri" && hd.uyari.isNotEmpty()

        fun konum() = (if (ortada) n - 1 else n) to taraf
        fun dur() { canli = false; z.removeCallbacksAndMessages(null); b.animate().cancel() }
        private fun sonra(ms: Long, f: () -> Unit) { z.postDelayed({ if (canli) f() }, ms) }
        private fun yon() { val s = if (h.aynala && taraf == 2) -1f else 1f; a.scaleX = s; b.scaleX = s }

        fun basla() {
            yon()
            val m = if (n > 0 || taraf == 2) "Yerini al." else if (agrili) hd.uyari else if (hd.gorulme < 6) h.yap else "Yerini al, rahatla."
            ses.soyle(m) { sonra(2200) { ses.soyle("Üç, iki, bir.") { sonra(500) { bir() } } } }
        }

        private fun bir() {
            n++; ortada = true; sayac.text = "$n / $tekrar"; ses.soyle("$n")
            b.animate().alpha(1f).setDuration(500)
            val ust = h.yukari + tut
            if (tut >= 8000) { sonra(h.yukari + tut / 2) { ses.soyle("Yarısı bitti, nefes al.") }; sonra(ust - 2600) { ses.soyle("Üç, iki, bir.") } }
            sonra(ust) { b.animate().alpha(0f).setDuration(500); if (tut >= 1000) ses.soyle(h.birak) }
            sonra(ust + h.asagi) { ortada = false; if (n < tekrar) arada() else tarafBitti() }
        }

        private fun arada() {
            val anlat = hd.gorulme < 6 || hd.gorulme % 3 == 0
            val soz = when {
                h.iki && taraf == 2 -> if (n == 2) "Nefesini tutma." else if (tekrar <= 3 && n == 1) h.dikkat else null
                n == (if (tekrar <= 3) 1 else 2) && anlat && !agrili -> h.hisset
                n > 2 && n == tekrar - 2 && !agrili -> h.dikkat
                else -> null
            } ?: return bir()
            alt.text = soz; ses.soyle(soz) { sonra(700) { bir() } }
        }

        private fun tarafBitti() {
            if (h.iki && taraf == 1) {
                taraf = 2; n = 0; sayac.text = "Öbür taraf"; alt.text = h.gecis; yon()
                ses.soyle(h.gecis) { sonra(if (h.aynala) 7000 else 3500) { ses.soyle("Üç, iki, bir.") { sonra(500) { bir() } } } }
            } else { canli = false; sayac.text = "Bitti"; ses.soyle("Tamam, bitti. Bir nefes al.") { if (calisma === this) soru(h) } }
        }
    }

    private fun nasil(h: Hareket) {
        calisma?.let { devam = it.konum() }
        sayfa("ara", "Ne hissetmeliyim?", alt = { ekle(dugme("ANLADIM, DEVAM") { calis() }) }) {
            ekle(kart { ekle(yazi("Normal", 25f, YESIL, true)); ekle(yazi(h.hisset, 23f), 4) }, 16)
            ekle(kart { ekle(yazi("Dikkat et", 25f, SARI, true)); ekle(yazi(h.dikkat, 23f), 4) })
            ekle(kart { ekle(yazi("Normal değil", 25f, KIRMIZI, true)); ekle(yazi(h.sorun, 23f), 4) })
        }
        geri = { calis() }
        ses.soyle("Normal olan şu. ${h.hisset} Normal olmayan şu. ${h.sorun}")
    }

    private fun dur() {
        calisma?.let { devam = it.konum() }
        val h = simdiki().first.hareket
        secenek("Durduk", "İyi yaptın. Ne oldu?", listOf(
            Triple("Göğsüm, kalbim, nefesim ya da başım", KIRMIZI) { acil("Hareket sırasında göğüs sıkışması, çarpıntı, nefes darlığı ya da baş dönmesi", "Hemen otur", "Hareketi bıraktık. Otur ve dinlen. Göğsün sıkışıyorsa, nefesin daralıyorsa ya da birkaç dakikada geçmiyorsa hemen 112'yi ara. Geçse bile doktorunla konuşmadan devam etmiyoruz.") },
            Triple("Eklemim battı ya da ağrıdı", SARI) { h.cevaplar.first { it.sonuc == "agri" }.let { cevapla(h, it.copy(karsilik = "Durman doğruydu. " + it.karsilik, diz = it.diz || h.dizYuku)) } },
            Triple("Kasım yoruldu", YESIL) { dinlen(h) },
            Triple("Bugünlük yeter", ACIK) { if (Depo.al(this).yapilan >= 4) bitti() else ana() },
        ))
        geri = { hazirlik() }
    }

    private fun dinlen(h: Hareket) {
        val m = "Kas yorgunluğu normal, kasın böyle güçlenir. Yarım dakika dinlen, bir yudum su iç. Kaldığın yerden devam edeceğiz."
        sayfa("ara", "Biraz dinlen", alt = { ekle(dugme("DEVAM EDELİM") { calis() }); ekle(dugme("Bu hareketi geç", ACIK, YAZI, 21f) { cevapla(h, Cevap("", "zor", "Olur, burada bırakalım.")) }, 10) }) { ekle(yazi(m, 26f), 20) }
        geri = { hazirlik() }; ses.soyle(m)
    }

    private fun soru(h: Hareket) {
        secenek(h.ad, h.soru, h.cevaplar.map { c -> Triple(c.metin, if (c.sonuc == "agri") SARI else ACIK) { cevapla(h, c) } })
        geri = { dur() }
    }

    private fun cevapla(h: Hareket, c: Cevap) {
        val g = bugun(); val d = Depo.al(this); val once = d.hareketler[h.id] ?: HareketDurumu(); val agri = c.sonuc == "agri"
        val yeni = once.sonra(c.sonuc, g, c.sonra, d.hafifMi())
        if (agri) not("${h.ad}: ağrı bildirdi")
        val s = Depo.degistir(this) { x -> (if (agri) x.agriSonrasi(i, c.diz) else x.copy(yapilan = x.yapilan + 1)).let { it.copy(hareketler = it.hareketler + (h.id to yeni), sira = it.sira + 1) } }
        devam = 0 to 1
        val ek = when {
            yeni.dinlen > g -> " Bu hareket iki kez üst üste ağrıttı, ona iki hafta ara veriyoruz. Doktoruna ya da fizyoterapistine de söyle."
            h.sabit > 0 -> ""
            yeni.tekrar > once.tekrar -> " Kaç seferdir iyi gidiyorsun, bir dahakine ${yeni.tekrar} tekrar yapacağız."
            yeni.tekrar < once.tekrar -> " Bir dahakine ${yeni.tekrar} tekrar yapacağız."
            else -> ""
        } + if (agri && c.diz && s.seansAgri == 1 && s.plan.size < d.plan.size) " Bugün dizini yoran hareketleri de çıkardım." else ""
        if (s.seansAgri >= 2) return agriylaBitir(c.karsilik)
        val m = c.karsilik + ek
        sayfa("ara", "${ad()}, dinle", alt = { ekle(dugme(if (s.yarim()) "SIRADAKİ" else "BİTİR") { hazirlik() }) }) { ekle(yazi(m, 27f), 24) }
        geri = { hazirlik() }
        ses.soyle(m) { el.postDelayed({ hazirlik() }, if (ses.turkce) 2500 else 7000) } // kendiliğinden geçer, dokunması gerekmez
    }

    private fun agriylaBitir(once: String) {
        val g = bugun(); val d = Depo.degistir(this) { it.agriylaBitti(g) }; Kutu.tazele(this)
        dinlenmeGunu("Bugünlük yeter", "$once Bugün iki yerde ağrı oldu, burada bırakıyoruz. Bu başarısızlık değil, doğru karar. Bir dahaki sefer oturarak, hafif hareketlerle başlayacağız." +
            if (d.agriTekrar(g)) " Bu iki haftada ikinci kez oldu. Doktoruna ya da fizyoterapistine görünmeni istiyorum." else "")
    }

    private fun bitti() {
        val g = bugun(); val once = Depo.al(this)
        if (once.yapilan == 0) return if (once.seansAgri > 0) agriylaBitir("") else ana()
        val yatti = once.plan.take(once.sira + 1).lastOrNull()?.let { i.hareketler.getValue(it).yer == "yat" } ?: false
        val d = Depo.degistir(this) { it.tamamladi(g) }
        Kutu.tazele(this)
        val m = (if (yatti) i.kalkis + " " else "") + i.bitis[d.seanslar.size % i.bitis.size].replace("{ad}", d.ad)
        sayfa("bitti", "Bitti", alt = {
            if (d.telefon.isNotEmpty()) ekle(dugme("HABER VER: ${d.kisi}", boy = 22f) { gonder() })
            ekle(dugme("Tamam", ACIK, YAZI) { ana() })
        }) { ekle(yazi(m, 26f, kalin = true), 24); ekle(hafta(d, g), 22); ekle(yazi("Kasın bir iki gün sızlayabilir, bu normal. Dizin şişer ve ısınırsa bekleme, doktorunu ara.", 22f, SOLUK), 20) }
        geri = { ana() }; ses.soyle(m)
    }
}
