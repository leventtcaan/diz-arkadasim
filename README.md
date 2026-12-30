# Diz Arkadaşım

Dizinde kireçlenme olan ve telefonla arası iyi olmayan biri için yapılmış Android uygulaması. Tek düğmeyle başlar, Türkçe konuşarak 15 dakikalık ev egzersizini yaptırır.

- Her harekette ne hissetmenin normal olduğunu, neyin olmadığını doğru anda söyler.
- Verilen cevaba göre tekrarı artırır, azaltır ya da hareketi dinlendirir.
- Adımları sayar, yapılmayan günü hatırlatır, ana ekran kutusu vardır.
- Kayıtlar yalnız telefonda durur. Uygulamanın internet izni yoktur.

**Tıbbi cihaz değildir, doktorun ya da fizyoterapistin yerine geçmez.** Hareketlere başlamadan önce bir sağlık çalışanına gösterin.

## Kurulum
[Son sürümden](../../releases/latest) `DizArkadasim.apk` dosyasını indirip açın.

## Geliştirme
Karar mantığı `Mantik.kt`, bütün metinler ve program `app/src/main/assets/icerik.json` içinde.
`./gradlew testReleaseUnitTest` testleri koşar. GitHub Actions uygulamayı derler, sanal telefonda baştan sona gezer, sonra yayınlar.

## Dayanak
NHS Fife ve King's College Hospital diz kireçlenmesi kitapçıkları, NHS güç, denge, esneklik ve oturarak egzersiz sayfaları, Cleveland Clinic diz egzersizleri. Tekrar artışı, ağrıda azaltma ve ara verme eşikleri bu kaynaklardan esinlenen tasarım kararlarıdır, klinik olarak sınanmamıştır.
