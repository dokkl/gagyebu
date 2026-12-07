#!/usr/bin/env python3
"""
플레이스토어 등록 이미지 만들기.

1) 화면 캡처 (기기 없이 JVM 에서 실제 앱 화면을 그린다)
   ./gradlew testPlayDebugUnitTest --tests 'com.dokkl.gagyebu.screenshot.*' -Pscreenshots
2) 이 스크립트 (Pillow 필요: pip install pillow)
   python3 scripts/make_store_assets.py

결과 (store/):
- screenshots/01~06.png : 1080x1920 홍보용 스크린샷 (위에 설명 문구, 아래에 앱 화면)
- screenshots/raw/*.png : 문구 없는 원본 캡처 (1080x1920)
- feature-graphic.png   : 대표 이미지 1024x500
- icon-512.png          : 앱 아이콘 512x512
"""
import os
import shutil

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), "..")
SHOTS = os.path.join(ROOT, "app", "build", "outputs", "roborazzi")
STORE = os.path.join(ROOT, "store")
FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "jua_regular.ttf")

W, H = 1080, 1920
INK = (90, 42, 32)
SUB = (122, 74, 62)

# (원본 캡처, 제목, 부제, 배경 위·아래 색)
PAGES = [
    ("store_light/1_transactions", "결제하면 저금이가\n알아서 기록해요", "카드, 은행 앱 알림을 읽어 자동으로 적어요", (255, 227, 216), (255, 244, 238)),
    ("store_light/2_stats", "저금이가 한 달을\n정리해 줘요", "지난달 비교, 많이 쓴 곳, 이번 달 예상 지출", (212, 243, 233), (255, 248, 243)),
    ("store_light/3_inbox", "확인하고 확정만\n누르면 끝", "자동 인식된 내역은 확인함에 모여요", (255, 239, 194), (255, 248, 243)),
    ("store_light/5_entry", "직접 기록도\n빠르고 간단하게", "할부, 해외 결제, 결제수단까지", (255, 227, 216), (255, 244, 238)),
    ("store_light/4_categories", "이모지로 꾸미는\n나만의 카테고리", "이름, 이모지, 색을 마음대로", (212, 243, 233), (255, 248, 243)),
    ("store_dark/2_stats", "밤에는 눈이 편한\n다크 모드", "기기 설정을 따르거나 직접 고를 수 있어요", (52, 38, 33), (28, 21, 19)),
]


def gradient(top, bottom):
    img = Image.new("RGB", (W, H), top)
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return img


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def page(src, title, subtitle, top, bottom, dark):
    canvas = gradient(top, bottom).convert("RGBA")
    d = ImageDraw.Draw(canvas)
    title_font = ImageFont.truetype(FONT, 92)
    sub_font = ImageFont.truetype(FONT, 44)
    ink = (241, 223, 217) if dark else INK
    sub = (216, 194, 186) if dark else SUB
    y = 120
    for line in title.split("\n"):
        w = d.textlength(line, font=title_font)
        d.text(((W - w) / 2, y), line, font=title_font, fill=ink)
        y += 112
    w = d.textlength(subtitle, font=sub_font)
    d.text(((W - w) / 2, y + 16), subtitle, font=sub_font, fill=sub)

    # 앱 화면: 폭 78%, 모서리 둥글게, 그림자, 아래는 잘려 나가게
    shot = Image.open(src).convert("RGB")
    sw = int(W * 0.78)
    shot = shot.resize((sw, int(shot.height * sw / shot.width)), Image.LANCZOS)
    shot = rounded(shot, 48)
    sx, sy = (W - sw) // 2, 520
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((sx, sy + 16, sx + sw, sy + shot.height + 16), 48, fill=(60, 30, 20, 70))
    canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(24)))
    canvas.alpha_composite(shot, (sx, sy))
    return canvas.convert("RGB")


def check_glyphs():
    # 주아체에 없는 글자(예: 가운뎃점 ·)는 네모로 찍힌다. 앱에서는 시스템 글꼴로 대신 그려지지만 Pillow 는 그렇지 않다.
    font = ImageFont.truetype(FONT, 40)
    tofu = bytes(font.getmask("\uffff"))  # 글꼴에 없는 글자가 그려지는 모양
    for _, title, subtitle, _, _ in PAGES:
        missing = {c for c in title + subtitle if c not in "\n " and bytes(font.getmask(c)) == tofu}
        if missing:
            raise SystemExit(f"주아체에 없는 글자가 있어요: {''.join(sorted(missing))} ({title!r})")


def main():
    check_glyphs()
    out_dir = os.path.join(STORE, "screenshots")
    raw_dir = os.path.join(out_dir, "raw")
    os.makedirs(raw_dir, exist_ok=True)
    for i, (name, title, subtitle, top, bottom) in enumerate(PAGES, start=1):
        src = os.path.join(SHOTS, name + ".png")
        page(src, title, subtitle, top, bottom, dark=name.startswith("store_dark")).save(
            os.path.join(out_dir, f"{i:02d}.png"), optimize=True)
        Image.open(src).convert("RGB").save(os.path.join(raw_dir, name.replace("/", "_") + ".png"), optimize=True)
    for name in ["feature-graphic", "icon-512"]:
        img = Image.open(os.path.join(SHOTS, name + ".png"))
        img = img.convert("RGBA" if name == "icon-512" else "RGB")
        img.save(os.path.join(STORE, name + ".png"), optimize=True)
    print("store/ 에 저장했어요:", sorted(os.listdir(out_dir)))


if __name__ == "__main__":
    main()
