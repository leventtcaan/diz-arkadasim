"""Uygulamayı sanal telefonda ilk kez kuran biri gibi gezer, her ekranın görüntüsünü alır."""
import html, re, subprocess, sys, time
from pathlib import Path

PAKET = "app.dizarkadasim"
CIK = Path("ekranlar"); CIK.mkdir(exist_ok=True)
no = 0


def adb(*a, ikili=False, zorunlu=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=90)
    if zorunlu and r.returncode:
        sys.exit(f"adb {a}: {r.stderr.decode()}")
    return r.stdout if ikili else r.stdout.decode(errors="replace")


def cek(ad):
    global no
    no += 1
    (CIK / f"{no:02d}-{ad}.png").write_bytes(adb("exec-out", "screencap", "-p", ikili=True))


def agac():
    adb("shell", "rm", "-f", "/sdcard/u.xml")
    adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
    return adb("shell", "cat", "/sdcard/u.xml")


def bul(metin, x):
    """Metni içeren düğümün yeri; başındaki = tam eşleşme ister."""
    for d in re.findall(r"<node [^>]*>", x):
        m = re.search(r""" text=("[^"]*"|'[^']*')""", d)
        y = html.unescape(m[1][1:-1]).lower() if m else ""
        if y and (y == metin[1:].lower() if metin.startswith("=") else metin.lower() in y):
            return [int(n) for n in re.findall(r"\d+", re.search(r'bounds="([^"]*)"', d)[1])]


def bas(*secenek, sure=30, gerek=True):
    son = time.time() + sure
    tur = 0
    while time.time() < son:
        x = agac(); tur += 1
        for m in secenek:
            k = bul(m, x)
            if k and k[3] > k[1]:
                adb("shell", "input", "tap", str((k[0] + k[2]) // 2), str((k[1] + k[3]) // 2))
                time.sleep(1.2)
                return m
        if gerek and tur % 3 == 0:
            adb("shell", "input", "swipe", "500", "1200", "500", "700", "300")
        time.sleep(0.5)
    if gerek:
        cek("HATA"); print(agac()[:4000]); sys.exit(f"bulunamadı: {secenek}")


def gorunur(metin, sure=20):
    son = time.time() + sure
    while time.time() < son:
        if bul(metin, agac()):
            return
        time.sleep(0.5)
    cek("HATA"); print(agac()[:4000]); sys.exit(f"görünmedi: {metin}")


def cokme():
    g = adb("logcat", "-d", "-s", "AndroidRuntime:E")
    if PAKET in g:
        print(g); sys.exit("uygulama çöktü")


def ac():
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.AnaEkran")


def kur(ad, foto):
    """İlk açılıştan ana ekrana kadar kurulum."""
    c = cek if foto else (lambda _: None)
    ac(); gorunur("Tanışalım", 60); c("kurulum-ad")
    for _ in range(4):
        if bul("Deneme", agac()):
            break
        bas("Adın"); adb("shell", "input", "text", ad); time.sleep(1.5)
    adb("shell", "input", "keyevent", "3"); time.sleep(2); ac(); gorunur("Deneme")  # araya telefon girse de ad silinmez
    bas("=DEVAM"); gorunur("Yakının kim"); c("kurulum-kisi"); bas("Şimdi değil")
    gorunur("Adımlarını saymam"); c("kurulum-izin"); bas("İZİN VER"); bas("=Allow", "=While using the app", sure=8, gerek=False)
    gorunur("uyutmasın"); c("kurulum-pil"); bas("=Devam")
    gorunur("Ana ekran kutusu"); c("kurulum-kutu")
    if foto:
        bas("KUTUYU EKLE"); time.sleep(2); c("kutu-onay")
        bas("=Add automatically", "=Add to home screen", "=Add", sure=12, gerek=False); time.sleep(1); ac()
    bas("=Devam"); gorunur("Beni duyuyor"); c("kurulum-ses"); bas("=DUYUYORUM")
    gorunur("Son soru"); c("kurulum-onay"); bas("EVET, OLUR"); gorunur("=BAŞLA")


adb("install", "-r", sys.argv[1], zorunlu=True)
adb("logcat", "-c")
adb("root"); time.sleep(3); adb("wait-for-device")

# 1. tur: kurulum ve bütün seans
kur("Deneme", True); cek("ana")
bas("=BAŞLA"); gorunur("dizin bugün"); cek("diz-sorusu"); bas("İyi, her")
gorunur("Hazır mısın"); gorunur("Ne zaman durmalı"); cek("hosgeldin"); bas("HAZIRIM")
gorunur("1 / 9"); cek("hazirlik"); bas("YERİMİ"); time.sleep(9); cek("sayim")
bas("Ne hissetmeliyim"); gorunur("Normal değil"); cek("ne-hissetmeliyim"); bas("ANLADIM")
bas("=DUR"); gorunur("Ne oldu"); cek("durduk"); bas("Kasım"); gorunur("Biraz dinlen"); cek("dinlen"); bas("DEVAM EDELİM")
bas("Bitirdim"); gorunur("Isındın"); cek("soru"); bas("Bir şey hissetmedim"); gorunur("Normal. Isınma"); cek("karsilik")
sonraki = [("gogus", "Göğsümün"), ("diz", "Çok zor"), ("kalk", "Bacaklarım"), ("yana", "Kalçamın"), ("duvar", "Yoruldular"), ("parmak", "Yandı"), ("govde", "Açıldı"), ("baldir", "Tatlı")]
for n, (ad, cevap) in enumerate(sonraki, 2):
    gorunur(f"{n} / 9", 40)  # önceki karşılıktan kendiliğinden geçmeli
    bas("YERİMİ")
    if ad == "kalk":  # sayım elle geçilmeden sonuna kadar gitmeli
        time.sleep(12); cek("kalk-sayim"); gorunur("Kalkarken nasıldı", 150)
    elif ad == "yana":  # araya telefon girerse aynı harekete dönmeli
        time.sleep(3); adb("shell", "input", "keyevent", "3"); time.sleep(2); ac(); gorunur("5 / 9")
        adb("shell", "am", "force-stop", PAKET); ac(); gorunur("Kaldığın yer: 5"); cek("yarim-seans"); bas("DEVAM ET"); gorunur("5 / 9"); bas("YERİMİ"); time.sleep(2); bas("Bitirdim")
    else:
        time.sleep(2); cek(ad); bas("Bitirdim")
    bas(cevap)
    if ad == "diz":
        gorunur("Bir dahakine 4 tekrar"); cek("zor-karsilik")
gorunur("Bu hafta 1 / 3", 40); cek("bitti"); bas("=Tamam"); gorunur("hareketin tamam"); cek("ana-bitmis")
bas("Bütün hareketleri"); gorunur("Bu listeyi"); cek("liste"); bas("GERİ")
bas("=Ayarlar"); gorunur("Doktor onayı: var"); cek("ayarlar"); bas("GERİ")
adb("shell", "am", "broadcast", "-n", f"{PAKET}/.Hatirlatici", "--ei", "saat", "17"); time.sleep(2)
sensor = "step_counter" in adb("shell", "dumpsys", "sensorservice")
print("adım sensörü:", sensor)
if sensor:
    bildirim = adb("shell", "dumpsys", "notification", "--noredact")
    assert "adım kaldı" in bildirim and "0 adım" in bildirim, "bildirimler yok"
    servis = adb("shell", "dumpsys", "activity", "services", PAKET)
    assert "AdimServisi" in servis and "isForeground=true" in servis, servis
assert adb("shell", "dumpsys", "alarm").count(PAKET) >= 5, "hatırlatma alarmları kurulmamış"
adb("shell", "input", "keyevent", "3"); time.sleep(2); cek("ana-ekran-kutu")

# 2. tur: göğüs sıkışması ertesi gün de unutulmamalı
adb("shell", "pm", "clear", PAKET); kur("Deneme", False)
bas("=BAŞLA"); bas("İyi, her"); bas("HAZIRIM"); bas("YERİMİ"); time.sleep(3); bas("=DUR"); bas("Göğsüm, kalbim")
gorunur("Hemen otur"); cek("acil"); bas("=Tamam"); gorunur("Önce doktorun"); cek("kilitli-ana")
adb("shell", "settings", "put", "global", "auto_time", "0")
yarin = int(adb("shell", "date", "+%s")) + 86400
adb("shell", "date", f"@{yarin}"); time.sleep(2); ac(); time.sleep(2); ac()
gorunur("Önce doktorun"); assert not bul("=BAŞLA", agac()); cek("kilitli-ertesi-gun")
adb("shell", "am", "broadcast", "-n", f"{PAKET}/.Hatirlatici", "--ei", "saat", "11"); time.sleep(2)
assert "dakikan var" not in adb("shell", "dumpsys", "notification", "--noredact"), "kilitliyken hatırlattı"
bas("DOKTORUMLA"); gorunur("Doktorun ne dedi"); bas("EVET, DEVAM"); gorunur("=BAŞLA"); bas("=BAŞLA"); bas("İyi, her")
gorunur("oturarak, hafif"); cek("kilit-sonrasi"); bas("HAZIRIM"); gorunur("1 / 5")
cokme()
print("SES", [s for s in adb("logcat", "-d").splitlines() if "initializing tr-tr" in s.lower()][-2:])
print("gezi tamam:", no, "ekran")
