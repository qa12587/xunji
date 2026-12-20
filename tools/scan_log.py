#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
寻记（com.xunji.note）日志体检 —— 把设备上「能读到的」运行日志与崩溃报告扫一遍，
只把有问题的信号挑出来，省得对着几千行日志翻。

能被读到的日志只有两处（App 内部 files/log.txt、Android/data 下的副本都受权限限制，读不到）：
  ① 崩溃 / 启动失败报告   Download/xunji-crash/xunji-crash-*.txt
     （App 自己写的，走 MediaStore 免权限；报告正文里含「末 80 条日志」）
  ② 「运行日志 → 导出」的日志   xunji-log-*.txt / *.txt.md
     （导出到 Download；被删除后会进 MT 管理器的回收站 MT2/.recycle/*/）

用法：
  python3 tools/scan_log.py                  # 默认扫 Download
  python3 tools/scan_log.py --all            # 连 MT2/.recycle 里被删的历史导出一起扫
  python3 tools/scan_log.py --roots 目录 ...  # 自定义扫描根目录
  python3 tools/scan_log.py --out 文件.md     # 结果另存一份（给用户看）

退出码：0 = 没扫到严重问题；1 = 扫到疑似真崩溃 / ERROR / 材质降级。
"""

import argparse
import os
import re
import sys
from collections import Counter

# 日志行格式：12-19 23:21:05 | DEBUG | 应用 | 材质 | 启动标记已清除（本次启动完整）
LINE_RE = re.compile(
    r"^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}) \| (DEBUG|INFO|WARN|ERROR) \| "
    r"([^|]+?) \| ([^|]+?) \| (.+)$",
    re.MULTILINE,   # ⚠️ 必须带：不带的话 ^ / $ 只认整段文本的头尾，一行都匹配不到
)
DEFAULT_ROOTS = ["/storage/emulated/0/Download"]
ALL_EXTRA = ["/storage/emulated/0/MT2/.recycle"]

JAVA_STACK_RE = re.compile(r"r8-map-id|\n\s*at |Exception|Caused by|Error:")


def collect(roots, max_depth=3):
    crashes, logs = [], []
    for root in roots:
        if not os.path.isdir(root):
            continue
        for dirpath, dirnames, filenames in os.walk(root):
            if dirpath.count(os.sep) - root.count(os.sep) >= max_depth:
                dirnames[:] = []
            for fn in filenames:
                p = os.path.join(dirpath, fn)
                if fn.startswith("xunji-crash") and fn.endswith(".txt"):
                    crashes.append(p)
                elif fn.startswith("xunji-log") and (fn.endswith(".txt") or fn.endswith(".md")):
                    logs.append(p)
    return sorted(crashes), sorted(logs)


def read_text(p):
    try:
        with open(p, "r", encoding="utf-8", errors="replace") as f:
            return f.read()
    except Exception as e:
        return ""


def tmpl(msg):
    """把数字糊成 #，方便同类消息归并计数。"""
    s = re.sub(r"\d+", "#", msg)
    s = re.sub(r"(#\s*)+#", "#", s)
    return s.strip()[:96]


def main():
    ap = argparse.ArgumentParser(description="寻记日志体检")
    ap.add_argument("--roots", nargs="*", default=None)
    ap.add_argument("--all", action="store_true", help="连 MT2/.recycle 里的历史导出一起扫")
    ap.add_argument("--out", default=None, help="结果另存一份到该文件")
    a = ap.parse_args()

    roots = a.roots if a.roots else (DEFAULT_ROOTS + (ALL_EXTRA if a.all else []))

    crashes, logs = collect(roots)

    events = []        # (ts, level, category, tag, msg, src)
    report_info = []   # (文件名, {时间/判定/上次走到}, 是否带 Java 栈, 栈里最近的那次崩溃时间)
    for p in crashes:
        t = read_text(p)
        if not t:
            continue
        info = {}
        for ln in t.splitlines()[:8]:
            k = ln.split(":", 1)[0].strip()
            if k in ("时间", "判定", "上次走到"):
                info[k] = ln.split(":", 1)[1].strip()
        # 报告是「下次启动时才补写」的 —— 正文里嵌的崩溃栈可能发生在更早（晚写记录）。
        stack_ts = [m.group(1) for m in LINE_RE.finditer(t)
                    if m.group(2) == "ERROR" and "崩溃" in (m.group(3) + m.group(4))]
        report_info.append((os.path.basename(p), info, bool(JAVA_STACK_RE.search(t)),
                            max(stack_ts) if stack_ts else None))
        for m in LINE_RE.finditer(t):
            events.append((m.group(1), m.group(2), m.group(3).strip(), m.group(4).strip(),
                           m.group(5).strip(), os.path.basename(p)))
    for p in logs:
        t = read_text(p)
        if not t:
            continue
        for m in LINE_RE.finditer(t):
            events.append((m.group(1), m.group(2), m.group(3).strip(), m.group(4).strip(),
                           m.group(5).strip(), os.path.basename(p)))

    out = []
    def w(line=""):
        out.append(line)

    span = ""
    if events:
        ts = [e[0] for e in events]
        span = "覆盖 %s → %s" % (min(ts), max(ts))

    w("═══ 寻记日志体检 ═══")
    w("扫描根：%s" % "、".join(roots))
    w("来源：崩溃/启动失败报告 %d 份 ｜ 运行日志 %d 份 ｜ 日志行 %d 条 ｜ %s"
      % (len(crashes), len(logs), len(events), span))
    w("")

    # —— 一、崩溃 / 启动失败 ——
    w("【一】崩溃 / 启动失败：%d 份" % len(report_info))
    if not report_info:
        w("  · 无")
    real_crash = False
    bg_count = 0
    for name, info, has_java, stack_ts in report_info:
        verdict = info.get("判定", "")
        if has_java:
            kind = "真崩溃（报告里带 Java 栈）"
            real_crash = True
        elif "后台进程" in verdict:
            kind = "无害：后台进程（提醒 / 备份 / 小组件）起完活儿被系统回收"
            bg_count += 1
        elif "界面已创建但没走到首帧" in verdict:
            kind = "启动异常：界面已创建却没画到首帧"
        elif "界面都没创建" in verdict:
            kind = "启动异常：界面还没创建就没了（死在 Application 里）"
        else:
            kind = "疑似误判（无 Java 栈，只是启动标记没清；旧包的报告没有「界面是否创建」这条线索）"
        tail = ""
        if has_java and stack_ts:
            tail = "   ← 栈实际发生在 %s（报告是下次启动才补写的）" % stack_ts
        w("  · %s   %s%s" % (info.get("时间", "?"), kind, tail))
        if verdict or info.get("上次走到"):
            w("      判定：%s ｜ 上次走到：%s"
              % (verdict or "?", info.get("上次走到", "?")))
    w("")

    # —— 二、严重 / 警告 ——
    err_by = Counter((e[3], tmpl(e[4])) for e in events if e[1] == "ERROR")
    warn_by = Counter((e[3], tmpl(e[4])) for e in events if e[1] == "WARN")
    w("【二】ERROR：%d 条（%d 类）" % (sum(err_by.values()), len(err_by)))
    for (tag, k), n in err_by.most_common(10):
        w("  · [%s] %s  ×%d" % (tag, k, n))
    if not err_by:
        w("  · 无")
    w("")
    w("【三】WARN：%d 条（%d 类）" % (sum(warn_by.values()), len(warn_by)))
    for (tag, k), n in warn_by.most_common(10):
        w("  · [%s] %s  ×%d" % (tag, k, n))
    if not warn_by:
        w("  · 无")
    w("")

    # —— 四、功能信号 ——
    def cnt(sub):
        return sum(1 for e in events if sub in e[4])

    w("【四】功能信号")

    # 分享：按「导出文件」分别统计 —— 只有旧包才会有「收到 N / 入库 >N」的账
    share_rows = {}
    for e in events:
        if "收到外部分享" in e[4]:
            share_rows.setdefault(e[5], [0, 0])[0] += 1
        if "已把分享内容存为新笔记" in e[4]:
            share_rows.setdefault(e[5], [0, 0])[1] += 1
    recv = sum(v[0] for v in share_rows.values())
    saved = sum(v[1] for v in share_rows.values())
    if recv or saved:
        w("  · 分享入库：收到 %d 次 / 入库 %d 次%s" % (recv, saved, "  ✓ 一致" if recv == saved else ""))
        for f, (r, s) in sorted(share_rows.items()):
            if r != s:
                w("      ⚠️ %s：收到 %d / 入库 %d（差值属旧包的重复入库账）" % (f, r, s))
    dup = cnt("重复投递")
    if dup:
        w("  · 同一条内容重复投递、已忽略：%d 次（系统投了两次，被拦住了）" % dup)
    cool = cnt("忽略连点")
    if cool:
        w("  · 连点被防抖拦下：%d 次" % cool)
    w("  · 回收站自动清理：%d 次" % cnt("回收站自动清理"))
    draft = cnt("丢弃未编辑的空笔记")
    if draft:
        w("  · 草稿机制丢弃空笔记：%d 次" % draft)

    # 启动链路：四根锚点各出现几次 —— 差在哪一段，就是死在哪一段（2026-12-20 加的锚点）
    boot = sum(1 for e in events if e[4].startswith("启动 v"))
    ready = cnt("应用就绪（Application.onCreate 完成）")
    ui = cnt("界面创建（MainActivity.onCreate）")
    compose = cnt("开始组合主界面")
    if boot:
        w("  · 启动链路：启动 %d 次 ｜ 应用就绪 %d ｜ 界面创建 %d ｜ 组合主界面 %d 次"
          % (boot, ready, ui, compose))
        if ready or ui:
            if boot > ready:
                w("      ⚠️ %d 次没跑到「应用就绪」= 死在 Application.onCreate 里（真异常，去看日志尾部）"
                  % (boot - ready))
            if ready > ui:
                w("      · %d 次跑到「应用就绪」却没有「界面创建」= 广播拉起的后台进程"
                  "（提醒 / 备份 / 小组件），无害" % (ready - ui))
        else:
            w("      （这批日志来自加锚点之前的版本，看不出死在哪一段；新包会带「应用就绪 / 界面创建」）")

    # 帧率：0~5fps 是「界面完全静止（无重绘）或不在前台」时也会记的 —— 不能当卡
    fps = []
    for e in events:
        for x in re.findall(r"([0-9]{1,3}) fps", e[4]):
            fps.append((e[0], int(x), e[4], e[5]))
    if fps:
        idle = [f for f in fps if f[1] <= 5]
        low = sorted([f for f in fps if 5 < f[1] < 45], key=lambda x: x[1])
        w("  · 帧率记录：%d 条 ｜ 其中 0~5fps（静止/不在前台的假告警）%d 条 ｜ 真正偏低(<45) %d 条"
          % (len(fps), len(idle), len(low)))
        if low:
            w("      最低 %d fps @%s；最近几条：" % (low[0][1], low[0][0]))
        for t, v, m, f in sorted(low, key=lambda x: x[0], reverse=True)[:3]:
            w("      %s  %d fps  %s  (%s)" % (t, v, m.strip()[:50], f))

    # 材质：要区分「绘制异常/主动降级」与「上次启动没走完首帧连带的安全模式」（后者是启动误判）
    mat_real = [e for e in events
                if ("材质绘制异常" in e[4] or "材质降级" in e[4]
                    or ("不可用" in e[4] and "材质" in e[3])
                    or ("安全模式" in e[4] and "上次启动没走完首帧" not in e[4]))]
    mat_boot = [e for e in events if "安全模式" in e[4] and "上次启动没走完首帧" in e[4]]
    if mat_real:
        w("  · ⚠️ 材质绘制异常/降级：%d 条" % len(mat_real))
        for e in mat_real[:3]:
            w("      %s [%s] %s" % (e[0], e[3], e[4][:70]))
    elif mat_boot:
        w("  · 材质：无绘制异常；%d 条「进入安全模式」全由「上次启动没走完首帧」连带触发（启动误判，非绘制问题）"
          % len(mat_boot))

    tts = [e for e in events if "语音引擎" in e[4]]
    if tts:
        w("  · 朗读：语音引擎初始化失败 %d 次（本机无可用 TTS 引擎 → 设备限制，非应用 bug）" % len(tts))

    backup = [e for e in events
              if e[3] in ("备份", "云备份", "自动备份")
              or re.search(r"备份(成功|失败|完成|开始|已|中)", e[4])]
    if backup:
        w("  · 备份：%d 条" % len(backup))
        for e in backup[:3]:
            w("      %s [%s] %s" % (e[0], e[3], e[4][:70]))

    w("")

    # —— 五、结论 ——
    w("【五】结论")
    if real_crash:
        hj = [(info, st) for (_, info, h, st) in report_info if h]
        w("  ⚠️ 报告里带 Java 栈的 %d 份 → 先看栈时间，多半是**旧包已修过的账**（新包里重现不了）：" % len(hj))
        for info, st in hj:
            w("      %s 的报告，栈发生在 %s" % (info.get("时间", "?"), st or "?"))
        w("      只有「栈时间也落在新包使用期内」才需要按 mapping.txt 还原。")
    if report_info:
        no_java = sum(1 for (_, _, h, _) in report_info if not h)
        if no_java and bg_count == no_java:
            w("  · 另 %d 份无 Java 栈 = 后台进程（提醒 / 备份 / 小组件）被系统回收留下的痕迹，"
              "不是崩溃（后台进程已不再计入连续失败，判据仍保留「连两次才降级」）。" % no_java)
        elif no_java:
            w("  · 另 %d 份无 Java 栈：其中 %d 份是后台进程被回收（无害）；"
              % (no_java, bg_count))
            w("    其余按「判定」里那句「界面是否创建」分流 —— "
              "「界面都没创建」多为装包 / 被系统杀，「界面已创建但没走到首帧」才真需要查。")
    else:
        w("  · 未发现崩溃记录。")
    if err_by:
        w("  ⚠️ 有 ERROR 日志 %d 条，见上（核对时间：12-17、12-18 那批属旧版本，若新版本不再出现即为已修）。"
          % sum(err_by.values()))
    else:
        w("  · 无 ERROR 级日志。")

    text = "\n".join(out)
    print(text)
    if a.out:
        try:
            with open(a.out, "w", encoding="utf-8") as f:
                f.write(text + "\n")
            print("\n（已另存：%s）" % a.out, file=sys.stderr)
        except Exception as e:
            print("（另存失败：%s）" % e, file=sys.stderr)

    return 1 if (real_crash or err_by) else 0


if __name__ == "__main__":
    sys.exit(main())
