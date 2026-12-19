# -*- coding: utf-8 -*-
"""琥珀橙图标 v17：全部尺寸改按「截图里那版好图标」实测（自适应图标可见区 72dp，坐标换算到 108dp 画布）。

关键教训：之前把 218px 的参考图当成了整个 108dp 画布 → 图案被放大 1.5 倍、顶出安全区被裁，
桌面上一看就是「一条斜杠」。桌面实际只显示中间 72dp，所有坐标必须按 72dp 换算。
"""
import io
import numpy as np
from PIL import Image

# ---- 实测（dp，108 画布坐标；可见 72dp 以 (54,54) 为中心）----
CX, CY = 53.3, 52.4          # 铅笔中心
ANG = 125.0                  # 轴向角（度）：指向笔尖
L = 50.1                     # 全长
R = 6.8                      # 半宽
TAPER = 0.75                 # 收尖起点（占全长比例）
RC = 3.0                     # 圆头端圆角半径

dirv = np.array([np.cos(np.radians(ANG)), np.sin(np.radians(ANG))])
perp = np.array([dirv[1], -dirv[0]])
center = np.array([CX, CY])
cap = center - dirv * (L / 2)
tip = center + dirv * (L / 2)


def half_w(t):
    """沿轴 t（dp，0=圆头端）处的半宽。"""
    if t <= TAPER * L:
        return R
    u = (t - TAPER * L) / (L - TAPER * L)
    u = min(max(u, 0.0), 1.0)
    return R * (1.0 - u ** 1.6)


def outline():
    """返回闭合多边形（dp 坐标）。"""
    pts = []
    # 圆头端：圆角（沿 -perp 侧从 t=0 到 rc，用四分之一圆）
    n_cap = 8
    for i in range(n_cap + 1):
        ang = np.pi * i / n_cap          # 0..pi 从 +perp 转到 -perp
        off = R * np.cos(ang)
        t = RC * (1 - np.sin(ang))
        pts.append(cap + dirv * t + perp * off)
    # -perp 侧：直边 + 收尖
    n_side = 26
    for i in range(1, n_side + 1):
        t = RC + (L - RC) * i / n_side
        w = half_w(t)
        pts.append(cap + dirv * t - perp * w)
    # +perp 侧：反向返回
    for i in range(n_side - 1, -1, -1):
        t = RC + (L - RC) * i / n_side
        w = half_w(t)
        pts.append(cap + dirv * t + perp * w)
    return pts


poly = outline()
path = 'M%.2f,%.2f' % tuple(poly[0])
for p in poly[1:]:
    path += ' L%.2f,%.2f' % tuple(p)
path += ' Z'


def capsule(p1, p2, r):
    ax = np.array(p2) - np.array(p1)
    ax = ax / float(np.hypot(*ax))
    pv = np.array([ax[1], -ax[0]])
    kk = 0.5523 * r
    a, b = np.array(p1) + pv * r, np.array(p1) - pv * r
    c, e = np.array(p2) - pv * r, np.array(p2) + pv * r
    seg = [a, a - ax * kk, e - ax * kk, e, c, c + ax * kk, b + ax * kk, b]
    return 'M' + ' L'.join('%.2f,%.2f' % (x, y) for x, y in seg) + ' Z'


# 高光：贴 +perp 一侧、沿笔身
hl_a = cap + dirv * (L * 0.16) + perp * (R * 0.42)
hl_b = cap + dirv * (L * 0.68) + perp * (R * 0.36)
hl = capsule(hl_a, hl_b, R * 0.26)

# ---- 4 条横线（实测 y=35.6/47.6/59.6/71.6；x 31.2..76.0；厚 3.9）----
LINE_YS = [35.6, 47.6, 59.6, 71.6]
LX0, LX1, LH = 31.2, 76.0, 3.9
LINE_COLOR = '#FFA33C'


def line_path(yc):
    r = LH / 2
    return 'M%.2f,%.2f L%.2f,%.2f L%.2f,%.2f L%.2f,%.2f Z' % (
        LX0, yc - r, LX1, yc - r, LX1, yc + r, LX0, yc + r)


lines_xml = '\n'.join(
    '    <path\n        android:fillColor="%s"\n        android:pathData="%s" />' % (LINE_COLOR, line_path(yc))
    for yc in LINE_YS)


def f(x):
    return '%.2f' % x


g1, g2 = cap, tip

fg = '''<?xml version="1.0" encoding="utf-8"?>
<!-- 寻记 · 琥珀橙 图标前景：4 条横线 + 一支细长收尖的铅笔（圆头 → 直边 → 收尖）。
     尺寸按桌面图标实测（自适应图标可见区 = 中间 72dp）：笔长 50dp、半宽 6.8dp、125°、75% 处收尖。
     ⚠️ 千万别按「参考图 218px = 整个 108dp 画布」换算 —— 那样会放大 1.5 倍顶出安全区被裁成一条斜杠。 -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">

{lines}

    <path android:pathData="{pen}">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="{g1x}" android:startY="{g1y}" android:endX="{g2x}" android:endY="{g2y}" android:type="linear">
                <item android:offset="0.0" android:color="#FFF6EA" />
                <item android:offset="0.5" android:color="#FFFAF1" />
                <item android:offset="1.0" android:color="#FFFFFCF5" />
            </gradient>
        </aapt:attr>
    </path>

    <path android:pathData="{hl}">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="{g5x}" android:startY="{g5y}" android:endX="{g6x}" android:endY="{g6y}" android:type="linear">
                <item android:offset="0.0" android:color="#FFFFF8EE" />
                <item android:offset="1.0" android:color="#FFFFFFFF" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''
fg = (fg.replace('{lines}', lines_xml).replace('{pen}', path).replace('{hl}', hl)
      .replace('{g1x}', f(g1[0])).replace('{g1y}', f(g1[1]))
      .replace('{g2x}', f(g2[0])).replace('{g2y}', f(g2[1]))
      .replace('{g5x}', f(hl_a[0])).replace('{g5y}', f(hl_a[1]))
      .replace('{g6x}', f(hl_b[0])).replace('{g6y}', f(hl_b[1])))

bg = '''<?xml version="1.0" encoding="utf-8"?>
<!-- 寻记 · 琥珀橙 图标底：实测底色 #FFB349（右下略深） -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="8" android:startY="8" android:endX="100" android:endY="100" android:type="linear">
                <item android:offset="0.0" android:color="#FFB349" />
                <item android:offset="1.0" android:color="#FFA63C" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''
io.open('/workspace/xunji/app/src/main/res/drawable/ic_launcher_fg_amber.xml', 'w', encoding='utf-8').write(fg)
io.open('/workspace/xunji/app/src/main/res/drawable/ic_launcher_bg_amber.xml', 'w', encoding='utf-8').write(bg)

kp = []
for yc in LINE_YS:
    kp.append('        PathSpec(\n            data = "%s",\n            color = Color(0xFFFFA33C),\n        ),' % line_path(yc))
kp.append('        PathSpec(\n            data = "%s",\n            color = Color(0xFFFBF3E7),\n            evenOdd = true,\n        ),' % path)
kp.append('        PathSpec(\n            data = "%s",\n            color = Color(0xFFFFFFFF),\n            evenOdd = true,\n        ),' % hl)
io.open('/tmp/amber_paths.txt', 'w', encoding='utf-8').write('\n'.join(kp))

svg = '''<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">
  <defs>
    <linearGradient id="bg" gradientUnits="userSpaceOnUse" x1="8" y1="8" x2="100" y2="100">
      <stop offset="0" stop-color="#FFB349"/><stop offset="1" stop-color="#FFA63C"/>
    </linearGradient>
    <linearGradient id="pen" gradientUnits="userSpaceOnUse" x1="{g1x}" y1="{g1y}" x2="{g2x}" y2="{g2y}">
      <stop offset="0" stop-color="#FFF6EA"/><stop offset="0.5" stop-color="#FFFAF1"/>
      <stop offset="1" stop-color="#FFFFFCF5"/>
    </linearGradient>
    <linearGradient id="hl" gradientUnits="userSpaceOnUse" x1="{g5x}" y1="{g5y}" x2="{g6x}" y2="{g6y}">
      <stop offset="0" stop-color="#FFFFF8EE"/><stop offset="1" stop-color="#FFFFFFFF"/>
    </linearGradient>
  </defs>
  <rect width="108" height="108" fill="url(#bg)"/>
  {lines}
  <path d="{pen}" fill="url(#pen)"/>
  <path d="{hl}" fill="url(#hl)"/>
</svg>
'''
svg = (svg.replace('{lines}', '\n  '.join('<path d="%s" fill="%s"/>' % (line_path(yc), LINE_COLOR) for yc in LINE_YS))
       .replace('{pen}', path).replace('{hl}', hl)
       .replace('{g1x}', f(g1[0])).replace('{g1y}', f(g1[1]))
       .replace('{g2x}', f(g2[0])).replace('{g2y}', f(g2[1]))
       .replace('{g5x}', f(hl_a[0])).replace('{g5y}', f(hl_a[1]))
       .replace('{g6x}', f(hl_b[0])).replace('{g6y}', f(hl_b[1])))
io.open('/tmp/v17.svg', 'w', encoding='utf-8').write(svg)

import cairosvg


def render_visible(size=420):
    """渲染「可见区」（即 108 画布里的中间 72dp）。"""
    full = Image.open(io.BytesIO(
        cairosvg.svg2png(bytestring=svg.encode(), output_width=size * 3 // 2, output_height=size * 3 // 2)
    )).convert('RGB')
    off = (full.width - size) // 2
    return full.crop((off, off, off + size, off + size))


ss = Image.open('/tmp/ss-home.jpg').convert('RGB')
left = ss.crop((388, 1710, 592, 1914)).resize((420, 420), Image.LANCZOS)
canvas = Image.new('RGB', (420 * 2 + 16, 420), (255, 255, 255))
canvas.paste(left, (0, 0)); canvas.paste(render_visible(420), (436, 0))
canvas.save('/storage/emulated/0/Pictures/v17-compare.png')

small = Image.new('RGB', (104 * 3 + 32, 104), (255, 255, 255))
small.paste(left.resize((104, 104), Image.LANCZOS), (0, 0))
small.paste(render_visible(104), (120, 0))
small.paste(ss.crop((688, 1709, 893, 1913)).resize((104, 104), Image.LANCZOS), (240, 0))
small.resize((small.width * 3, small.height * 3), Image.LANCZOS).save('/storage/emulated/0/Pictures/v17-small.png')
print('v17 预览已出')
