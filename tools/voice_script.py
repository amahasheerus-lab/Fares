"""يولّد content/voice.csv: نص كل مقطع صوتي ومفتاحه. لا يغيّر الملفات الصوتية."""
import csv
from pathlib import Path

root = Path(__file__).resolve().parents[1]
read = lambda f: list(csv.DictReader((root / "content" / f).open(encoding="utf-8")))
letters, lessons = read("letters.csv"), {r["id"]: r for r in read("lessons.csv")}
SUN = set("تثدذرزسشصضطظلن")
PHRASES = {
    "hello": "مَرْحَبًا! أَنَا فَارِس.",
    "watch": "اُنْظُرْ كَيْفَ يَمْشِي الْقَلَم.",
    "your_turn": "الْآنَ دَوْرُك.",
    "continue_here": "أَكْمِلْ مِنْ هُنَا.",
    "well_1": "أَحْسَنْت!",
    "well_2": "رَائِع!",
    "well_3": "مَا أَجْمَلَ هَذَا الْحَرْف!",
    "calm": "نُجَرِّبُ مَرَّةً أُخْرَى بِهُدُوء.",
    "dot_same": "هُنَا نُقْطَة. ضَعِ الْأُخْرَى بِجَانِبِهَا.",
    "dots_1_above": "نُقْطَةٌ وَاحِدَةٌ فَوْق.",
    "dots_1_below": "نُقْطَةٌ وَاحِدَةٌ تَحْت.",
    "dots_1_inside": "نُقْطَةٌ وَاحِدَةٌ فِي الدَّاخِل.",
    "dots_2_above": "نُقْطَتَانِ فَوْق.",
    "dots_2_below": "نُقْطَتَانِ تَحْت.",
    "dots_3_above": "ثَلَاثُ نِقَاطٍ فَوْق.",
    "put_dots": "ضَعِ النِّقَاطَ لِحَرْف",
    "listen_again": "اِسْمَعْ مَرَّةً أُخْرَى.",
    "look": "اُنْظُرْ إِلَى الْحَرْف.",
    "free": "اُرْسُمِ الْحَرْفَ كَمَا تُحِبّ.",
    "compare": "قَارِنْ رَسْمَكَ بِالْمِثَال.",
    "rest": "هَيَّا نَسْتَرِيحُ قَلِيلًا.",
    "station": "رَتِّبِ الْحُرُوفَ لِنَكْتُبَ: فَارِس.",
    "fares": "فَارِس.",
    "fa_short": "فَ",
    "fa_long": "فَا",
    "fa_forms": "الْفَاءُ وَحْدَهَا لَهَا ذَيْل، وَفِي فَارِس تُمْسِكُ بِالْأَلِف.",
}

rows = [(k, v, "إرشاد") for k, v in PHRASES.items()]
for r in letters:
    i, l, name = r["id"], lessons[r["id"]], r["name"]
    definite = "الْ" + name if r["letter"] not in SUN else "ال" + name[0] + "\u0651" + name[1:]
    rows.append((f"name_{i}", name, "اسم الحرف"))
    rows.append((f"find_{i}", f"أَيْنَ حَرْفُ {definite}؟", "سؤال"))
    rows.append((f"syl_{i}", l["word_syllable"], "مقطع الكلمة"))
    rows.append((f"word_{i}", r["word"], "كلمة"))
    for n, s in enumerate(l["syllables"].split()):
        rows.append((f"syl_{i}_{'aiu'[n]}", s, "حركة قصيرة"))
    if l["long_word"]:
        rows.append((f"long_{i}", f"{l['long_syllable']}، {l['long_word']}", "مدّ"))
assert len({r[0] for r in rows}) == len(rows)
with (root / "content/voice.csv").open("w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, lineterminator="\n")
    w.writerow(["key", "text", "kind"])
    w.writerows(rows)
print(len(rows), "clips")
