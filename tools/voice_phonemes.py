"""نطق كل مقطع في content/voice.csv كأصوات صريحة، بوقف ساكن آخر المقطع.

محلل espeak-ng يقرأ الحرف المفرد المشكول كاسم الحرف (بَ ← باء) ويضيف إعرابًا عند الوقف،
لذلك لا نمرر له النص. الرموز هي رموز النموذج نفسها. النقطة بعد الحركة علامة التفخيم فيه.
"""
import re

C = dict(zip("بتثجحخدذرزسشعغفقكلمنهويءأإؤئ",
             "b t θ dʒ ħ χ d ð r z s ʃ ʕ ɣ f q k l m n h w j ʔ ʔ ʔ ʔ ʔ".split()))
EMPH = {"ص": "s\u032a", "ض": "dˤ", "ط": "t\u032a", "ظ": "ð"}
V = {"\u064e": "a", "\u064f": "u", "\u0650": "i"}
TAN = {"\u064b": "a", "\u064c": "u", "\u064d": "i"}
SH, SUK = "\u0651", "\u0652"
LONG = {"a": "ا", "u": "و", "i": "ي"}


def segments(word):
    """[(ساكن، مفخم، حركة، طويلة)] والحركة None عند السكون. آخر الكلمة موقوف عليه."""
    out, i = [], 0
    while i < len(word):
        ch = word[i]
        i += 1
        marks = ""
        while i < len(word) and word[i] in "\u064b\u064c\u064d\u064e\u064f\u0650\u0651\u0652":
            marks += word[i]
            i += 1
        if ch == "آ":
            out.append(["ʔ", False, "a", True])
            continue
        if ch == "ة":
            ch = "ه"
        if ch == "ا":
            v = next((V[m] for m in marks if m in V), None)
            if v:
                out.append(["ʔ", False, v, False])
            continue
        if ch == "ى":
            continue
        c, emph = (EMPH[ch], True) if ch in EMPH else (C[ch], False)
        if SH in marks:
            out.append([c, emph, None, False])
        v = next((V[m] for m in marks if m in V), None)
        long = False
        if v and i < len(word):
            nxt = word[i]
            after = word[i + 1] if i + 1 < len(word) else ""
            if nxt in "اى" and v == "a" or nxt == LONG[v] and after not in V and after not in (SH, SUK):
                long = True
                i += 1
        out.append([c, emph, v, long])
    return out


def say(word, stress=True):
    seg = segments(word)
    nuclei = [k for k, s in enumerate(seg) if s[2]]
    pick = None
    if stress and nuclei:
        coda = lambda k: (nuclei[nuclei.index(k) + 1] if k != nuclei[-1] else len(seg) + 1) - k - 2
        last = nuclei[-1]
        tail = len(seg) - 1 - last
        if len(nuclei) == 1 or tail >= 2 or (tail >= 1 and seg[last][3]):
            pick = last
        elif len(nuclei) == 2 or seg[nuclei[-2]][3] or coda(nuclei[-2]) >= 1:
            pick = nuclei[-2]
        else:
            pick = nuclei[-3]
    s = ""
    for k, (c, emph, v, long) in enumerate(seg):
        s += c
        if v:
            s += ("ˈ" if k == pick else "") + v + ("." if emph else "") + ("ː" if long else "")
    return s


# جُمل الإرشاد مكتوبة أصواتًا كاملة لأن الوصل والوقف يحتاجان قرارًا لا قاعدة.
PHRASES = {
    "hello": "mˈarħabaː! ʔˈanaː fˈaːris.",
    "watch": "ʔˈunðu.r kˈaifa jˈamʃiː alqˈalam.",
    "your_turn": "alʔˈaːna dˈauruk.",
    "continue_here": "ʔˈakmil mˈin hˈunaː.",
    "well_1": "ʔˈaħsant!",
    "well_2": "rˈaːʔiʕ!",
    "well_3": "mˈaː ʔˈadʒmala hˈaːðaː alħˈarf!",
    "calm": "nudʒˈarribu mˈarratan ʔˈuχraː bihudˈuːʔ.",
    "dot_same": "hˈunaː nˈuqt̪a.h. dˤˈa.ʕi alʔˈuχraː bidʒˈaːnibihaː.",
    "dots_1_above": "nˈuqt̪a.tun waːħˈidatun fˈauq.",
    "dots_1_below": "nˈuqt̪a.tun waːħˈidatun tˈaħt.",
    "dots_1_inside": "nˈuqt̪a.tun waːħˈidatun fiː addˈaːχil.",
    "dots_2_above": "nuqt̪a.tˈaːni fˈauq.",
    "dots_2_below": "nuqt̪a.tˈaːni tˈaħt.",
    "dots_3_above": "θalˈaːθu niqˈaːt̪in fˈauq.",
    "put_dots": "dˤˈa.ʕi anniqˈaːt̪a. liħˈarf",
    "listen_again": "ʔˈismaʕ mˈarratan ʔˈuχraː.",
    "look": "ʔˈunðu.r ʔˈilaː alħˈarf.",
    "free": "ʔˈursumi alħˈarfa kˈamaː tuħˈibb.",
    "compare": "qˈaːrin mˈaʕa almiθˈaːl.",
    "rest": "hˈajjaː nastarˈiːħu qalˈiːlaː.",
    "station": "rˈattibi alħurˈuːfa linˈaktuba: fˈaːris.",
    "fares": "fˈaːris.",
    "fa_forms": "alfˈaːʔu wˈaħdahaː lˈahaː ðˈail, wafiː fˈaːris tˈumsiku bilʔˈalif.",
}


def phonemes(key, text):
    if key in PHRASES:
        return PHRASES[key]
    if key.startswith("find_"):
        name = text.rstrip("؟").split()[-1]
        name = name[2:]
        body = say(re.sub("^\u0652|\u0651", "", name))
        first = segments(name.replace("\u0652", "", 1))[0][0]
        # ال الشمسية تُدغم فيها اللام.
        sun = "\u0651" in name[:3]
        return f"ʔˈaina ħˈarfu a{first if sun else 'l'}{body}."  # سؤال «أين» ينزل صوته، وعلامة الاستفهام تضيف صوتًا بعد الهمزة
    end = "" if key.startswith("syl_") or key in ("fa_short", "fa_long") else "."
    return "، ".join(say(w) for w in text.split("، ")).replace("،", ",") + end
