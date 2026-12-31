package app.dizarkadasim

import android.Manifest
import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.*
import android.net.Uri
import android.os.*
import android.widget.RemoteViews
import java.time.*

/** Bütün kayıt yalnız bu telefonda durur. */
object Depo {
    private var bellek: Durum? = null
    private var ic: Icerik? = null
    fun icerik(c: Context) = ic ?: Icerik(c.assets.open("icerik.json").bufferedReader().readText()).also { ic = it }
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("durum", Context.MODE_PRIVATE)
    @Synchronized fun al(c: Context): Durum =
        (bellek ?: Durum.oku(p(c).getString("d", null))).yeniGun(bugun()).also { bellek = it }
    @Synchronized fun degistir(c: Context, f: (Durum) -> Durum): Durum =
        f(al(c)).also { bellek = it; p(c).edit().putString("d", it.json()).apply() }
}

fun bugun() = LocalDate.now().toEpochDay()

fun izinVar(c: Context, izin: String) = c.checkSelfPermission(izin) == PackageManager.PERMISSION_GRANTED
fun adimIzni(c: Context) = Build.VERSION.SDK_INT < 29 || izinVar(c, Manifest.permission.ACTIVITY_RECOGNITION)

fun adimSensoru(c: Context): Sensor? = c.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
fun adimVar(c: Context) = adimIzni(c) && adimSensoru(c) != null

fun ekranAc(c: Context, ne: String, kod: Int): PendingIntent = PendingIntent.getActivity(
    c, kod, Intent(c, AnaEkran::class.java).putExtra("ne", ne).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

fun whatsapp(c: Context, d: Durum) = Intent(
    Intent.ACTION_VIEW, Uri.parse("https://wa.me/${waNumarasi(d.telefon)}?text=" + Uri.encode(ozet(Depo.icerik(c), d, bugun(), adimVar(c)))),
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

class AdimServisi : Service(), SensorEventListener {
    private var sonYazi = 0L
    override fun onBind(i: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val s = getSystemService(SensorManager::class.java)
        adimSensoru(this)?.let { s.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, 10_000_000) }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(1, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH) else startForeground(1, bildirim())
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    override fun onDestroy() { getSystemService(SensorManager::class.java).unregisterListener(this); super.onDestroy() }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        Depo.degistir(this) { it.adimOku(e.values[0].toLong(), bugun()) }
        val t = SystemClock.elapsedRealtime()
        if (t - sonYazi > 15_000) { sonYazi = t; getSystemService(NotificationManager::class.java).notify(1, bildirim()); Kutu.tazele(this) }
    }

    private fun bildirim(): Notification {
        kanallar(this)
        val d = Depo.al(this); val hedef = Depo.icerik(this).adimHedefi
        return Notification.Builder(this, "adim").setSmallIcon(R.drawable.bildirim).setColor(getColor(R.color.yesil))
            .setContentTitle("${sayi(d.adim)} adım").setContentText(if (d.adim >= hedef) "Bugünkü hedef tamam" else "Hedef ${sayi(hedef)}. Telefon cebinde olsun.")
            .setProgress(hedef, minOf(d.adim, hedef), false).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(ekranAc(this, "ana", 1)).build()
    }

    companion object {
        fun baslat(c: Context) {
            if (Depo.al(c).kurulum == 0 || !adimVar(c)) return
            try { c.startForegroundService(Intent(c, AdimServisi::class.java)) } catch (_: Exception) { }
        }
    }
}

fun kanallar(c: Context) = c.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
    NotificationChannel("adim", "Adım satırı", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
    NotificationChannel("hatirlat", "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) },
))

class Hatirlatici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val saat = i.getIntExtra("saat", -1)
        if (saat >= 0) goster(c, saat)
        kur(c); AdimServisi.baslat(c); Kutu.tazele(c)
    }

    companion object {
        fun goster(c: Context, saat: Int) {
            kanallar(c)
            val d = Depo.al(c)
            val (b, m) = hatirlatma(Depo.icerik(c), d, saat, bugun(), adimVar(c)) ?: return
            val ne = when { saat == OZET_SAATI -> "ozet"; d.hareketGunu(bugun()) && !d.bugunYapti(bugun()) -> "basla"; else -> "ana" }
            c.getSystemService(NotificationManager::class.java).notify(2, Notification.Builder(c, "hatirlat").setSmallIcon(R.drawable.bildirim)
                .setColor(c.getColor(R.color.yesil)).setContentTitle(b).setContentText(m).setStyle(Notification.BigTextStyle().bigText(m))
                .setAutoCancel(true).setContentIntent(ekranAc(c, ne, 10 + saat)).build())
        }

        fun kur(c: Context) {
            val a = c.getSystemService(AlarmManager::class.java)
            val simdi = ZonedDateTime.now()
            for (s in HATIRLATMA_SAATLERI + OZET_SAATI) {
                var t = simdi.toLocalDate().atTime(s, 0).atZone(simdi.zone)
                if (!t.isAfter(simdi)) t = t.plusDays(1)
                val p = PendingIntent.getBroadcast(c, s, Intent(c, Hatirlatici::class.java).putExtra("saat", s), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val ms = t.toInstant().toEpochMilli()
                if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
                else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
            }
        }
    }
}

class Kutu : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = m.updateAppWidget(ids, gorunum(c))

    companion object {
        fun tazele(c: Context) = AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, Kutu::class.java), gorunum(c))
        private fun gorunum(c: Context): RemoteViews {
            val d = Depo.al(c); val hedef = Depo.icerik(c).adimHedefi; val sira = !d.kapali() && d.hareketGunu(bugun()) && !d.bugunYapti(bugun())
            return RemoteViews(c.packageName, R.layout.kutu).apply {
                setTextViewText(R.id.adim, if (adimVar(c)) "${sayi(d.adim)} adım" else "Diz Arkadaşım"); setProgressBar(R.id.cubuk, hedef, minOf(d.adim, hedef), false)
                setTextViewText(R.id.dugme, when { d.kilit.isNotEmpty() -> "DOKTORUNU ARA"; d.kapali() -> "BUGÜN DİNLEN"; sira -> "HAREKETE BAŞLA"; else -> "BUGÜN YÜRÜ" })
                setOnClickPendingIntent(R.id.dugme, ekranAc(c, if (sira) "basla" else "ana", 3)); setOnClickPendingIntent(R.id.kok, ekranAc(c, "ana", 4))
            }
        }
    }
}
