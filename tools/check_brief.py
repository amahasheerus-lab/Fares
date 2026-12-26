"""Check research coding and draft content only. No Android or network needed."""
import csv
from collections import Counter
from pathlib import Path

root = Path(__file__).resolve().parents[1]
def rows(path):
    with (root / path).open(encoding="utf-8", newline="") as handle:
        return list(csv.DictReader(handle))

reviews = rows("research/play-sample.csv")
assert len({r["id"] for r in reviews}) == len(reviews) == 40
for prefix in ("P","T"):
    group = [r for r in reviews if r["id"].startswith(prefix)]
    assert len(group) == 20
    assert all(r["stars"] in ("1","2","3","4","5") for r in group)
    print(prefix, "stars", sorted(Counter(r["stars"] for r in group).items()))
tags = Counter(t for r in reviews for t in r["tags"].split("|"))
print("review tags", dict(tags))
assert (tags["pay"], tags["activation"], tags["email"], tags["letters"]) == (5,3,3,2)
letters = rows("content/letters.csv")
assert "".join(r["letter"] for r in letters) == "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"
assert len({r["id"] for r in letters}) == len(letters) == 28
for r in letters:
    assert all(r.values()), r
    assert r["word"][0] == r["letter"] or r["letter"] == "ا", r
    assert r["connects_to_next"] == ("no" if r["letter"] in "ادذرزو" else "yes"), r
    assert int(r["above"]) + int(r["below"]) <= 3, r
print("28 draft letters checked. Human writing and pronunciation review pending.")
