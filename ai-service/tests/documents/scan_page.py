"""Draws a page the way a scanner would return it: a grey picture with no text layer."""

from PIL import Image, ImageDraw, ImageFont

SIZE = (1654, 2339)  # A4 at 200 dots per inch.


def blank() -> Image.Image:
    return Image.new("L", SIZE, 255)


def write(image: Image.Image, x: int, y: int, words: str) -> None:
    ImageDraw.Draw(image).text((x, y), words, fill=0, font=ImageFont.load_default(34))


def write_sign(image: Image.Image, x: int, y: int, sign: str, *, bar: bool) -> None:
    """Draws < or >, and the bar that makes it ≤ or ≥, because the default font may lack those two."""
    tip, open_side = (x, x + 20) if sign == "<" else (x + 20, x)
    draw = ImageDraw.Draw(image)
    draw.line([(open_side, y + 8), (tip, y + 17), (open_side, y + 26)], fill=0, width=3)
    if bar:
        draw.line([(x, y + 32), (x + 20, y + 32)], fill=0, width=3)


def grid(image: Image.Image, columns: list[int], rows: list[int]) -> None:
    draw = ImageDraw.Draw(image)
    for x in columns:
        draw.line([(x, rows[0]), (x, rows[-1])], fill=0, width=3)
    for y in rows:
        draw.line([(columns[0], y), (columns[-1], y)], fill=0, width=3)


def scanned_table() -> Image.Image:
    image = blank()
    write(image, 200, 200, "Evaluation criteria for this tender package")
    grid(image, [200, 750, 1400], [300, 480, 620])
    write(image, 220, 320, "Delivery time")
    write(image, 220, 370, "of the goods")
    write(image, 770, 320, "Finished within")
    write_sign(image, 1030, 320, "<", bar=True)
    write(image, 1070, 320, "60 days")
    write(image, 770, 370, "after signing")
    write(image, 220, 500, "Number of keys")
    write(image, 770, 500, "Not enough if")
    write_sign(image, 1030, 500, "<", bar=False)
    write(image, 1070, 500, "201 keys")
    return image
