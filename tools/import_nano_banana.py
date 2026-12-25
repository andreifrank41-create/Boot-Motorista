#!/usr/bin/env python3
"""
import_nano_banana.py
Recorta grades 2x2 geradas no Nano Banana 3 (/sdcard/Download/Gemini_Generated_Image*),
aplica remocao de fundo externo por flood-fill (preservando brancos internos do carro!),
converte para WebP leve e instala diretamente em res/drawable-nodpi/.

Exemplos de uso:
  python3 tools/import_nano_banana.py --pack car --src /sdcard/Download/Gemini_Generated_Image_xxx.png
  python3 tools/import_nano_banana.py --pack cards --src /sdcard/Download/Gemini_Generated_Image_yyy.png
  python3 tools/import_nano_banana.py --pack logo --pick 1 --src /sdcard/Download/Gemini_Generated_Image_zzz.png
"""
from __future__ import annotations

import argparse
from collections import deque
from pathlib import Path
from PIL import Image

PROJECT_DIR = Path(__file__).resolve().parent.parent
OUT_DRAWABLE = PROJECT_DIR / "res" / "drawable-nodpi"
DOWNLOADS_DIR = Path("/sdcard/Download")


def find_latest_gemini_image() -> Path:
    exts = {".png", ".jpg", ".jpeg", ".webp"}
    candidates = [
        p for p in DOWNLOADS_DIR.iterdir()
        if p.is_file() and p.suffix.lower() in exts and "gemini" in p.name.lower()
    ]
    if not candidates:
        candidates = [p for p in DOWNLOADS_DIR.iterdir() if p.is_file() and p.suffix.lower() in exts]
    if not candidates:
        raise FileNotFoundError(f"Nenhuma imagem encontrada em {DOWNLOADS_DIR}")
    return max(candidates, key=lambda p: p.stat().st_mtime)


def flood_fill_transparent_bg(im: Image.Image, tolerance: int = 34) -> Image.Image:
    """Remove apenas o fundo externo conectado as bordas (preserva branco interno do desenho)."""
    rgba = im.convert("RGBA")
    w, h = rgba.size
    px = rgba.load()

    # Amostra a cor media dos 4 cantos como cor de fundo
    corners = [px[2, 2], px[w - 3, 2], px[2, h - 3], px[w - 3, h - 3]]
    bg_r = sum(c[0] for c in corners) // 4
    bg_g = sum(c[1] for c in corners) // 4
    bg_b = sum(c[2] for c in corners) // 4

    def is_bg(r: int, g: int, b: int) -> bool:
        return (abs(r - bg_r) + abs(g - bg_g) + abs(b - bg_b)) <= tolerance * 3

    visited = bytearray(w * h)
    q: deque[tuple[int, int]] = deque()

    for x in range(w):
        q.append((x, 0))
        q.append((x, h - 1))
    for y in range(h):
        q.append((0, y))
        q.append((w - 1, y))

    while q:
        x, y = q.popleft()
        idx = y * w + x
        if visited[idx]:
            continue
        r, g, b, a = px[x, y]
        if not is_bg(r, g, b):
            continue
        visited[idx] = 1
        px[x, y] = (r, g, b, 0)
        if x > 0: q.append((x - 1, y))
        if x + 1 < w: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y + 1 < h: q.append((x, y + 1))

    # Suaviza 1px de anti-alias adjacente ao fundo transparente
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if visited[y * w + x]:
                continue
            r, g, b, a = px[x, y]
            dist = (abs(r - bg_r) + abs(g - bg_g) + abs(b - bg_b)) / 3.0
            if dist < tolerance * 1.45:
                if visited[y * w + (x - 1)] or visited[y * w + (x + 1)] or visited[(y - 1) * w + x] or visited[(y + 1) * w + x]:
                    new_a = int(max(0, min(255, (dist / (tolerance * 1.45)) * 255)))
                    px[x, y] = (r, g, b, new_a)

    # Recorta bbox transparente com pequena margem
    bbox = rgba.getbbox()
    if bbox:
        rgba = rgba.crop(bbox)
    return rgba


def slice_2x2(path: Path, trim_px: int = 8) -> list[Image.Image]:
    im = Image.open(path).convert("RGBA")
    w, h = im.size
    cw, ch = w // 2, h // 2
    tiles = []
    for r in range(2):
        for c in range(2):
            tiles.append(im.crop((
                c * cw + trim_px,
                r * ch + trim_px,
                (c + 1) * cw - trim_px,
                (r + 1) * ch - trim_px,
            )))
    return tiles


def save_webp(im: Image.Image, dst: Path, max_side: int) -> None:
    im.thumbnail((max_side, max_side), Image.Resampling.LANCZOS)
    dst.parent.mkdir(parents=True, exist_ok=True)
    im.save(dst, "WEBP", quality=88, method=6)
    print(f"[ok] {dst.name} ({im.size[0]}x{im.size[1]}, {dst.stat().st_size // 1024} KB)")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", required=True, choices=["car", "cards", "logo"])
    ap.add_argument("--src", default="", help="Caminho da grade 2x2 (padrao: imagem mais recente do Gemini em /sdcard/Download)")
    ap.add_argument("--pick", type=int, default=1, help="Para --pack logo: qual quadrante (1..4) escolher")
    ap.add_argument("--tolerance", type=int, default=34, help="Tolerancia de flood-fill de fundo")
    args = ap.parse_args()

    src = Path(args.src) if args.src else find_latest_gemini_image()
    print(f"[nano-banana] Lendo {src}")
    tiles = slice_2x2(src)

    if args.pack == "car":
        for i, tile in enumerate(tiles, start=1):
            clean = flood_fill_transparent_bg(tile, args.tolerance)
            save_webp(clean, OUT_DRAWABLE / f"nb_car_{i:02d}.webp", 360)
    elif args.pack == "cards":
        # Quadrante 1: card noturno escuro (mantem fundo escuro!); 2..4: sprites transparentes
        save_webp(tiles[0], OUT_DRAWABLE / "nb_card_night.webp", 380)
        save_webp(flood_fill_transparent_bg(tiles[1], args.tolerance), OUT_DRAWABLE / "nb_card_day.webp", 380)
        save_webp(flood_fill_transparent_bg(tiles[2], args.tolerance), OUT_DRAWABLE / "nb_accepted.webp", 360)
        save_webp(flood_fill_transparent_bg(tiles[3], args.tolerance), OUT_DRAWABLE / "nb_empty.webp", 360)
    elif args.pack == "logo":
        idx = max(1, min(4, args.pick)) - 1
        clean = flood_fill_transparent_bg(tiles[idx], args.tolerance)
        save_webp(clean, OUT_DRAWABLE / "nb_logo.webp", 256)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
