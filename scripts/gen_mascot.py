"""
마스코트 '저금이'(저금통 아기돼지)와 앱 아이콘 벡터 생성기 (100x100 설계 좌표).
  python3 scripts/gen_mascot.py
app/src/main/res/drawable 의 mascot_*.xml, ic_launcher_foreground.xml, ic_launcher_monochrome.xml 을 덮어쓴다.
모양을 바꿀 때는 XML 을 직접 고치지 말고 이 스크립트를 고친 뒤 다시 실행한다.
"""
import os
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
INK = "#7A3B2E"; BODY = "#FFB8A3"; EAR = "#FF9F88"; SNOUT = "#FF9A86"; CHEEK = "#FF7F72"; MINT = "#3FB59A"; GOLD = "#FFC94A"; GOLD_D = "#C9922B"

def ell(cx, cy, rx, ry):
    return f"M{cx-rx},{cy} a{rx},{ry} 0 1,0 {2*rx},0 a{rx},{ry} 0 1,0 {-2*rx},0 z"

def fill(d, c, alpha=None, stroke=True, sw=2.5):
    a = f' android:fillAlpha="{alpha}"' if alpha else ""
    s = f' android:strokeColor="{INK}" android:strokeWidth="{sw}" android:strokeLineJoin="round"' if stroke else ""
    return f'<path android:pathData="{d}" android:fillColor="{c}"{a}{s} />'

def line(d, c=INK, w=3):
    return f'<path android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" />'

def body(coin=False):
    p = []
    if coin:
        p.append(fill(ell(50, 15, 9, 9), GOLD, stroke=False))
        p.append(f'<path android:pathData="{ell(50,15,9,9)}" android:strokeColor="{GOLD_D}" android:strokeWidth="2" />')
        p.append(f'<path android:pathData="{ell(50,15,5,5)}" android:strokeColor="{GOLD_D}" android:strokeWidth="1.5" />')
    p += [
        fill("M30,78 h10 v10 a3,3 0 0 1 -3,3 h-4 a3,3 0 0 1 -3,-3 z", EAR),   # 다리
        fill("M60,78 h10 v10 a3,3 0 0 1 -3,3 h-4 a3,3 0 0 1 -3,-3 z", EAR),
        fill("M23,36 L18,15 L41,26 z", EAR),                                  # 귀
        fill("M77,36 L82,15 L59,26 z", EAR),
        fill(ell(50, 56, 36, 31), BODY),                                       # 몸
        fill("M42,27.5 h16 a2,2 0 0 1 0,4 h-16 a2,2 0 0 1 0,-4 z", INK, stroke=False),  # 동전 구멍
        fill(ell(27, 61, 6, 4), CHEEK, alpha="0.55", stroke=False),            # 볼
        fill(ell(73, 61, 6, 4), CHEEK, alpha="0.55", stroke=False),
        fill(ell(50, 63, 11, 8), SNOUT),                                       # 코
        fill(ell(46, 63, 2, 3), INK, stroke=False),
        fill(ell(54, 63, 2, 3), INK, stroke=False),
    ]
    return p

def eyes_open():
    return [fill(ell(37, 48, 4, 4.5), INK, stroke=False), fill(ell(63, 48, 4, 4.5), INK, stroke=False),
            fill(ell(38.4, 46.4, 1.4, 1.4), "#FFFFFF", stroke=False), fill(ell(64.4, 46.4, 1.4, 1.4), "#FFFFFF", stroke=False)]

def eyes_happy():
    return [line("M32,49 q5,-7 10,0"), line("M58,49 q5,-7 10,0")]

def eyes_sleepy():
    return [line("M32,48 q5,5 10,0"), line("M58,48 q5,5 10,0")]

def sparkle(cx, cy, r, c=MINT):
    k = r * 0.28
    return fill(f"M{cx},{cy-r} Q{cx+k},{cy-k} {cx+r},{cy} Q{cx+k},{cy+k} {cx},{cy+r} Q{cx-k},{cy+k} {cx-r},{cy} Q{cx-k},{cy-k} {cx},{cy-r} z", c, stroke=False)

MOODS = {
    # 기본: 반짝이는 눈 + 웃는 입
    "mascot_happy": eyes_open() + [line("M45,74.5 q5,4 10,0", w=2.5)],
    # 빈 화면: 꾸벅꾸벅
    "mascot_sleepy": eyes_sleepy() + [line("M47.5,75 h5", w=2.5), line("M80,14 h8 l-8,9 h8", c=MINT, w=2.5), line("M90,4 h5 l-5,6 h5", c=MINT, w=2)],
    # 저장 완료·결과: 신나서 반짝
    "mascot_cheer": eyes_happy() + [fill("M44,72 h12 a6,6 0 0 1 -12,0 z", INK, stroke=False), sparkle(88, 30, 7), sparkle(12, 40, 5), sparkle(84, 48, 4, GOLD)],
}

def vector(items, w=120, view=100, note="마스코트 저금이(저금통 아기돼지)"):
    head = f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {note}. scripts/gen_mascot.py 로 생성 (직접 고치지 말 것) -->\n'

    inner = "\n    ".join(items)
    return (head + f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="{w}dp"\n    android:height="{w}dp"\n    android:viewportWidth="{view}"\n    android:viewportHeight="{view}">\n    {inner}\n</vector>\n')

for name, face in MOODS.items():
    open(f"{OUT}/drawable/{name}.xml", "w").write(vector(body() + face))

# 앱 아이콘 전경: 108 뷰포트, 안전 영역(지름 66) 안에 들어가게 축소
def group(items, scale, tx, ty):
    inner = "\n        ".join(items)
    return f'<group android:scaleX="{scale}" android:scaleY="{scale}" android:translateX="{tx}" android:translateY="{ty}">\n        {inner}\n    </group>'
# 동전 위(6)~발끝(91)의 가운데를 아이콘 중심에 맞추고, 귀 끝이 안전 영역 원(반지름 33) 안에 들도록 66%
s = 0.66; tx = 54 - 50 * s; ty = 54 - 48.5 * s
fg = vector([group(body(coin=True) + MOODS["mascot_happy"], s, round(tx, 2), round(ty, 2))], w=108, view=108,
            note="앱 아이콘 전경: 동전을 넣는 저금이(저금통 아기돼지). 런처 마스크 안전 영역(지름 66dp)에 맞춰 66%로 축소")
open(f"{OUT}/drawable/ic_launcher_foreground.xml", "w").write(fg)

# 테마 아이콘(Android 13+): 실루엣만
mono = [fill(ell(50, 15, 9, 9), "#FFFFFF", stroke=False),
        fill("M23,36 L18,15 L41,26 z", "#FFFFFF", stroke=False), fill("M77,36 L82,15 L59,26 z", "#FFFFFF", stroke=False),
        fill("M30,78 h10 v10 a3,3 0 0 1 -3,3 h-4 a3,3 0 0 1 -3,-3 z", "#FFFFFF", stroke=False),
        fill("M60,78 h10 v10 a3,3 0 0 1 -3,3 h-4 a3,3 0 0 1 -3,-3 z", "#FFFFFF", stroke=False),
        f'<path android:pathData="{ell(50,56,36,31)} {ell(37,48,4,4.5)} {ell(63,48,4,4.5)} {ell(46,63,2,3)} {ell(54,63,2,3)}" android:fillColor="#FFFFFF" android:fillType="evenOdd" />']
mv = vector([group(mono, s, round(tx, 2), round(ty, 2))], w=108, view=108,
            note="테마 아이콘(Android 13+)용 단색 실루엣. 눈·콧구멍은 구멍(evenOdd)")
open(f"{OUT}/drawable/ic_launcher_monochrome.xml", "w").write(mv)
