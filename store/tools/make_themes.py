#!/usr/bin/env python3
"""Generates the starter themes of the TeslaGram theme store from Telegram's built-in day/night themes.

Usage: python3 store/tools/make_themes.py  (from the repository root)
Writes store/themes/*.attheme and store/themes.json.
"""
import colorsys, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "TMessagesProj", "src", "main", "assets")
OUT = os.path.join(ROOT, "store")
RAW = "https://raw.githubusercontent.com/tesj1aoff-dot/TeslaGram/main/store/themes/"


def load(name):
    values = {}
    for line in open(os.path.join(ASSETS, name), encoding="utf-8"):
        line = line.strip()
        if "=" not in line or line.startswith("WPS") or line.startswith("WLS"):
            continue
        k, v = line.split("=", 1)
        try:
            values[k] = int(v) & 0xFFFFFFFF
        except ValueError:
            pass
    return values


def split(c):
    return (c >> 24) & 255, ((c >> 16) & 255) / 255, ((c >> 8) & 255) / 255, (c & 255) / 255


def join(a, r, g, b):
    f = lambda x: max(0, min(255, round(x * 255)))
    return (a << 24) | (f(r) << 16) | (f(g) << 8) | f(b)


def transform(values, hue=None, tint=None, tint_sat=0.0, darken=None, desaturate=False):
    out = {}
    for k, c in values.items():
        a, r, g, b = split(c)
        h, s, v = colorsys.rgb_to_hsv(r, g, b)
        if s > 0.25 and hue is not None:
            h = hue / 360.0                      # accents take the new hue
        elif s <= 0.25:
            if desaturate:
                s = 0.0
            if tint is not None and v < 0.5:     # dark neutrals get a slight tint
                h, s = tint / 360.0, max(s, tint_sat)
            if darken is not None and v < 0.35:  # AMOLED: dark neutrals go to black
                v *= darken
        r, g, b = colorsys.hsv_to_rgb(h, s, v)
        out[k] = join(a, r, g, b)
    return out


def hexc(c):
    return "#%08X" % c


def write(theme_id, values, overrides=None):
    if overrides:
        for k, v in overrides.items():
            values[k] = int(v.lstrip("#"), 16) if isinstance(v, str) else v
    lines = []
    for k, c in values.items():
        signed = c - (1 << 32) if c >= (1 << 31) else c
        lines.append(f"{k}={signed}")
    with open(os.path.join(OUT, "themes", theme_id + ".attheme"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    bg = values.get("chat_wallpaper", values.get("windowBackgroundWhite", 0xFFFFFFFF))
    return [hexc(bg), hexc(values.get("chat_inBubble", 0xFF333333)),
            hexc(values.get("chat_outBubble", 0xFF3390EC)), hexc(values.get("chats_actionBackground", 0xFF3390EC))]


night, day = load("night.attheme"), load("day.attheme")
catalog = []


def add(theme_id, name, description, values, overrides=None):
    preview = write(theme_id, values, overrides)
    catalog.append({"id": theme_id, "name": name, "author": "TeslaGram", "description": description,
                    "url": RAW + theme_id + ".attheme", "preview": preview})


os.makedirs(os.path.join(OUT, "themes"), exist_ok=True)
add("teslagram_night", "TeslaGram Night", "Тёмная фиолетовая тема в цветах иконки TeslaGram",
    transform(night, hue=258, tint=250, tint_sat=0.35))
add("amoled_black", "AMOLED Black", "Чисто чёрный фон — экономит батарею на AMOLED-экранах",
    transform(night, darken=0.15, desaturate=True))
add("ios_dark", "iOS Dark", "Как тёмная тема Telegram на iPhone",
    transform(night, hue=211, darken=0.2, desaturate=True),
    {"chat_outBubble": "#FF0A84FF", "chat_outBubbleSelected": "#FF0A6FD6", "chat_inBubble": "#FF262628",
     "chat_messageTextOut": "#FFFFFFFF", "chat_wallpaper": "#FF000000"})
add("ios_light", "iOS Light", "Как светлая тема Telegram на iPhone",
    transform(day, hue=211),
    {"chat_outBubble": "#FF007AFF", "chat_outBubbleSelected": "#FF0062CC", "chat_inBubble": "#FFFFFFFF",
     "chat_messageTextOut": "#FFFFFFFF", "chat_wallpaper": "#FFEFEFF4"})
add("rose_night", "Rose Night", "Тёмная тема с розовыми акцентами", transform(night, hue=338, tint=338, tint_sat=0.2))
add("forest_night", "Forest", "Тёмно-зелёная спокойная тема", transform(night, hue=148, tint=150, tint_sat=0.25))
add("sunset_day", "Sunset", "Светлая тёплая тема с оранжевыми акцентами", transform(day, hue=24))

with open(os.path.join(OUT, "themes.json"), "w", encoding="utf-8") as f:
    json.dump({"version": 1, "themes": catalog}, f, ensure_ascii=False, indent=2)
print(f"{len(catalog)} themes written")
