"""Writes six months of made-up but plausible history, ending today, for the demo (debug) app.

Shared causes drive every habit, as in real life: good and bad days, weekends, a trip,
a flu, the holidays, motivation that fades and returns.
"""
import datetime as D
import json
import math
import random
import sys

random.seed(27)
TODAY = D.date.today()
START = TODAY - D.timedelta(days=184)
EPOCH = D.date(1970, 1, 1)
day = lambda n: START + D.timedelta(days=n)          # n days after the start
ms = lambda d, h=8, m=0: int(D.datetime(d.year, d.month, d.day, h, m).timestamp() * 1000)
TRIP, FLU, HOLIDAYS = range(84, 94), range(129, 135), range(174, 184)

mood, m = {}, 0.0
for n in range(185):                                  # good and bad spells last a few days
    m = 0.65 * m + random.gauss(0, 0.45)
    mood[n] = m

habits, entries, relapses = [], {}, []

def habit(name, type, color, start, target=1, unit="times", step=1, period="DAY", hour=8):
    habits.append(dict(id=len(habits) + 1, name=name, type=type, color=color - (1 << 32), target=target, unit=unit,
                       step=step, period=period, startedAt=ms(day(start), hour)))
    return len(habits)

def log(h, n, v):
    if v > 0:
        entries[h, n] = int(v)

def chance(n, base, start, trip=-1.5, flu=-2.5, holidays=-0.9, weekend=0.0, learn=0.6):
    """Probability of doing it: early enthusiasm, a dip after a few weeks, then a steadier routine."""
    age = n - start
    x = math.log(base / (1 - base)) + 1.2 * math.exp(-age / 12) - 0.7 * math.exp(-((age - 38) / 14) ** 2) + learn * age / 180
    x += mood[n] + (trip if n in TRIP else 0) + (flu if n in FLU else 0) + (holidays if n in HOLIDAYS else 0)
    x += weekend if day(n).weekday() >= 5 else 0
    return 1 / (1 + math.exp(-x))

def did(*a, **k):
    return random.random() < chance(*a, **k)

water = habit("Drink water", "COUNT", 0xFF64B5F6, 0, 8, "cups")
for n in range(0, 184):
    p = chance(n, 0.72, 0, trip=-0.8, flu=0.4, weekend=-0.7)
    log(water, n, 0 if random.random() < 0.03 else min(11, max(1, round(random.gauss(4.6 + 4.2 * p, 1.1)))))

read = habit("Read", "COUNT", 0xFFEF7373, 0, 20, "pages", 5)
for n in range(0, 184):
    if did(n, 0.68, 0, trip=1.0, flu=-0.8, holidays=0.5, weekend=0.3):
        log(read, n, random.choice([20, 20, 22, 25, 30, 24, 20, 35, 42]) if random.random() < 0.8 else random.randint(5, 18))

gym = habit("Work out", "COUNT", 0xFF4DB6AC, 5, 3, period="WEEK")
for n in range(5, 184):
    likely = {0: 0.78, 2: 0.72, 4: 0.6, 5: 0.35}.get(day(n).weekday(), 0.06)
    if did(n, likely, 5, trip=-3):
        log(gym, n, 1)

language = habit("Practice a language", "DURATION", 0xFF81C784, 19, 15, step=5)
for n in range(19, 184):
    if did(n, 0.66, 19, trip=0.6, weekend=-0.9):
        log(language, n, random.choice([15, 15, 15, 20, 25, 30]) if random.random() < 0.82 else random.choice([5, 10]))

meditate = habit("Meditate", "DURATION", 0xFF45C4D6, 40, 10, step=5)
for n in range(40, 184):
    if did(n, 0.55, 40, trip=-0.5, weekend=-0.3, learn=1.4):
        log(meditate, n, random.choice([10, 10, 10, 15, 20]) if random.random() < 0.85 else 5)

early = habit("Wake up early", "COUNT", 0xFFF6C95C, 62)
for n in range(62, 184):
    if did(n, 0.78, 62, weekend=-2.4, holidays=-1.8):
        log(early, n, 1)

run = habit("Run", "COUNT", 0xFF8290DC, 75, 15, "km", period="WEEK")
for n in range(75, 184):
    w, age = day(n).weekday(), (n - 75) / 108
    if w in (1, 3, 6) and did(n, {1: 0.72, 3: 0.55, 6: 0.8}[w], 75, trip=-2):
        log(run, n, round(random.gauss(7 + 4 * age if w == 6 else 4 + 2 * age, 0.9)))

vitamins = habit("Take vitamins", "COUNT", 0xFFF7A35C, 92)
for n in range(92, 184):
    if did(n, 0.9, 92, trip=-2, flu=0.5, weekend=-0.5):
        log(vitamins, n, 1)

smoking = habit("Quit smoking", "QUIT", 0xFF8A9BA5, 14, hour=7)
sugar = habit("Quit sugar", "QUIT", 0xFFA1887F, 132, hour=9)
for h, n, hour, minute in [(smoking, 17, 22, 40), (smoking, 26, 18, 15), (smoking, 45, 23, 5), (smoking, 87, 21, 30),
                           (sugar, 144, 16, 20), (sugar, 158, 20, 45), (sugar, 176, 20, 10)]:
    relapses.append(dict(id=len(relapses) + 1, habitId=h, at=ms(day(n), hour, minute)))

# Today is still under way.
log(water, 184, 5); log(read, 184, 10); log(language, 184, 15); log(early, 184, 1); log(vitamins, 184, 1)

json.dump(dict(app="myTraker", version=1, exportedAt=int(D.datetime.now().timestamp() * 1000), habits=habits,
               entries=[dict(habitId=h, day=(day(n) - EPOCH).days, value=v) for (h, n), v in sorted(entries.items())],
               relapses=relapses), open(sys.argv[1], "w"))
print(START, "to", TODAY, len(habits), "habits", len(entries), "entries")
for h in habits:
    vs = [v for (i, n), v in entries.items() if i == h["id"] and n < 184]
    if vs and h["period"] == "DAY":
        span = 184 - (D.datetime.fromtimestamp(h["startedAt"] / 1000).date() - START).days
        print(f'{h["name"]:22} goal met {sum(v >= h["target"] for v in vs) / span:.0%}, some {len(vs) / span:.0%}')
