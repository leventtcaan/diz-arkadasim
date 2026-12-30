"""Codex'in iki pozlu görsellerini ikiye böler, hizalar, zemini beyazlatır ve uygulamaya koyar."""
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageFilter

KOK = Path(__file__).resolve().parent
# Elle görülen kusurlar: kesme çizgisi, sabit kayma, silinecek alan (kutuya oran)
KES = {"yanabacak": -16}
KAYMA = {"kalkma": 0}
SIL = {"uyluk": (0, 0, 0.36, 0.655)}
CIKTI = KOK.parent / "app/src/main/res/drawable-nodpi"


def beyazlat(im):
    r, g, b = im.getpixel((8, 8))
    return Image.merge("RGB", [k.point(lambda v, z=z: min(255, round(v * 255 / z))) for k, z in zip(im.split(), (r, g, b))])


def fark(a, b, dx):
    d = ImageChops.difference(a, ImageChops.offset(b, dx, 0)).histogram()
    return sum(n * i for i, n in enumerate(d))


def hizala(a, b):
    k = 4
    ka, kb = (x.convert("L").resize((x.width // k, x.height // k)).filter(ImageFilter.GaussianBlur(1)) for x in (a, b))
    dx = min(range(-32, 33), key=lambda n: fark(ka, kb, n)) * k
    ince_a, ince_b = a.convert("L"), b.convert("L")
    return min(range(dx - 4, dx + 5), key=lambda n: fark(ince_a, ince_b, n))


def tuval(im, dx, pay=140):
    y = Image.new("RGB", (im.width + 2 * pay, im.height), "white")
    y.paste(im, (pay + dx, 0))
    return y


def main():
    CIKTI.mkdir(parents=True, exist_ok=True)
    onizleme = []
    for f in sorted((KOK / "ham").glob("*.png")):
        if f.stem == "ref":
            continue
        im = beyazlat(Image.open(f).convert("RGB"))
        w = im.width // 2 + KES.get(f.stem, 0)
        a, b = im.crop((0, 0, w, im.height)), im.crop((w, 0, min(im.width, 2 * w), im.height))
        dx = KAYMA.get(f.stem) if f.stem in KAYMA else hizala(a, b)
        a, b = tuval(a, 0), tuval(b, dx)
        kutu = None
        for x in (a, b):
            m = ImageChops.invert(x.convert("L")).point(lambda v: 255 if v > 14 else 0).filter(ImageFilter.MinFilter(3)).getbbox()
            kutu = m if kutu is None else (min(kutu[0], m[0]), min(kutu[1], m[1]), max(kutu[2], m[2]), max(kutu[3], m[3]))
        kutu = (max(0, kutu[0] - 12), max(0, kutu[1] - 12), min(a.width, kutu[2] + 12), min(im.height, kutu[3] + 12))
        for y, x in (("a", a), ("b", b)):
            x = x.crop(kutu)
            if f.stem in SIL:
                s = SIL[f.stem]
                x.paste("white", tuple(round(n * o) for n, o in zip(s, x.size * 2)))
                x = x.crop((0, round(x.height * 0.36), x.width, x.height))
            x.thumbnail((720, 720))
            x.save(CIKTI / f"m_{f.stem}_{y}.webp", quality=84, method=6)
        onizleme.append((f.stem, a.crop(kutu), b.crop(kutu)))
        print(f.stem, "kayma", dx, "boyut", x.size)
    if len(sys.argv) > 1:
        for s in range(0, len(onizleme), 6):
            t = Image.new("RGB", (1530, 1000), "#888")
            for n, (_, a, b) in enumerate(onizleme[s:s + 6]):
                for j, x in enumerate((a, b, Image.blend(a, b, 0.5))):
                    x = x.copy(); x.thumbnail((245, 320))
                    t.paste(x, ((n % 2) * 765 + j * 253 + 5, (n // 2) * 332 + 5))
            t.save(Path(sys.argv[1]) / f"k{s // 6 + 1}.png")


main()
