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


adb("install", "-r", sys.argv[1], zorunlu=True)
adb("logcat", "-c")
adb("root"); time.sleep(3); adb("wait-for-device")
adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.AnaEkran")
gorunur("Tanışalım", 60); cek("kurulum-ad")
bas("Adın"); adb("shell", "input", "text", "Deneme"); adb("shell", "input", "keyevent", "111"); time.sleep(1)
bas("DEVAM"); gorunur("Yakının kim"); cek("kurulum-kisi"); bas("Şimdi değil")
gorunur("Adımlarını saymam"); cek("kurulum-izin"); bas("İZİN VER"); bas("=Allow", "=While using the app"); gorunur("uyutmasın"); cek("kurulum-pil"); bas("Devam")
gorunur("Ana ekran kutusu"); cek("kurulum-kutu"); bas("KUTUYU EKLE"); time.sleep(2); cek("kutu-onay")
bas("=Add automatically", "=Add to home screen", "=Add", sure=12, gerek=False); time.sleep(1)
if not bul("Ana ekran kutusu", agac()):
    adb("shell", "am", "start", "-n", f"{PAKET}/.AnaEkran")
bas("Devam"); time.sleep(4)
if not bul("DUYUYORUM", agac()):
    cek("ses-yukleme"); adb("shell", "am", "start", "-n", f"{PAKET}/.AnaEkran"); time.sleep(2)
cek("kurulum-ses"); bas("DUYUYORUM"); gorunur("Son soru"); cek("kurulum-onay"); bas("EVET, OLUR")
gorunur("BAŞLA"); cek("ana")
bas("BAŞLA"); gorunur("dizin bugün"); cek("diz-sorusu"); bas("İyi, her")
gorunur("Hazır mısın"); cek("hosgeldin"); bas("HAZIRIM")
gorunur("1 / 9"); cek("hazirlik"); bas("YERİMİ"); time.sleep(6); cek("sayim"); time.sleep(3); cek("sayim-2")
bas("Ne hissetmeliyim"); gorunur("Normal değil"); cek("ne-hissetmeliyim"); bas("ANLADIM")
bas("DUR, AĞRIDI"); gorunur("Ne oldu"); cek("durduk"); bas("Kasım"); gorunur("Biraz dinlen"); cek("dinlen"); bas("DEVAM EDELİM")
bas("Bitirdim"); gorunur("Isındın"); cek("soru"); bas("Bir şey hissetmedim"); gorunur("Normal. Isınma"); cek("karsilik"); bas("SIRADAKİ")
sonraki = [("GOGUS", "Göğsümün"), ("DIZ", "Dizimin içi"), ("KALK", "Bacaklarım"), ("YANA", "Kalçamın"), ("DUVAR", "Yoruldular"), ("PARMAK", "Yandı"), ("GOVDE", "Açıldı"), ("BALDIR", "Tatlı")]
for n, (ad, cevap) in enumerate(sonraki):
    bas("YERİMİ"); time.sleep(3.5); cek(ad.lower())
    if ad == "KALK":  # sayım elle geçilmeden sonuna kadar gitmeli
        time.sleep(6); cek("kalk-orta"); gorunur("Kalkarken nasıldı", 120)
    elif ad == "YANA":  # araya telefon girerse aynı harekete dönmeli
        adb("shell", "input", "keyevent", "3"); time.sleep(2)
        adb("shell", "am", "start", "-n", f"{PAKET}/.AnaEkran"); gorunur("5 / 9"); bas("YERİMİ"); time.sleep(2); bas("Bitirdim")
    else:
        bas("Bitirdim")
    bas(cevap)
    if n == 1: cek("agri-karsilik")
    bas("SIRADAKİ", "BİTİR")
gorunur("Bu hafta 1 / 3"); cek("bitti"); bas("=Tamam"); gorunur("hareketin tamam"); cek("ana-bitmis")
bas("Bütün hareketleri"); gorunur("Bu listeyi"); cek("liste"); bas("GERİ")
adb("shell", "am", "broadcast", "-n", f"{PAKET}/.Hatirlatici", "--ei", "saat", "17"); time.sleep(1)
adb("shell", "cmd", "statusbar", "expand-notifications"); time.sleep(2); cek("bildirim-17"); adb("shell", "cmd", "statusbar", "collapse"); time.sleep(1)
bildirim = adb("shell", "dumpsys", "notification", "--noredact")
assert "adım kaldı" in bildirim and "0 adım" in bildirim, "bildirimler yok"
alarm = adb("shell", "dumpsys", "alarm")
assert alarm.count(PAKET) >= 5, "hatırlatma alarmları kurulmamış"
servis = adb("shell", "dumpsys", "activity", "services", PAKET)
assert "AdimServisi" in servis and "isForeground=true" in servis, servis
adb("shell", "input", "keyevent", "3"); time.sleep(2); cek("ana-ekran-kutu")
adb("shell", "am", "force-stop", PAKET); adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.AnaEkran"); gorunur("hareketin tamam")
cokme()
print("SES", [s for s in adb("logcat", "-d").splitlines() if "TextToSpeech" in s or "tts" in s.lower()][-6:])
print("gezi tamam:", no, "ekran")
