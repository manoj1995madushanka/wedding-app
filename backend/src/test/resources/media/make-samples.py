"""Makes the sample files in this folder. Run on a Mac: python3 make-samples.py (needs Pillow 11, cwebp and heif-enc).

Every picture is drawn here, so nobody's real photo is used. The four corners have different colours, which shows
whether a picture was turned the right way: red, green / blue, yellow. The GPS position is the middle of Kandy Lake.
"""
import subprocess
from PIL import Image, ImageCms, ImageDraw, ImageOps

PROFILES = "/System/Library/ColorSync/Profiles/"
TURN = {1: None, 2: Image.Transpose.FLIP_LEFT_RIGHT, 3: Image.Transpose.ROTATE_180, 4: Image.Transpose.FLIP_TOP_BOTTOM,
        5: Image.Transpose.TRANSPOSE, 6: Image.Transpose.ROTATE_90, 7: Image.Transpose.TRANSVERSE,
        8: Image.Transpose.ROTATE_270}  # how the camera held the picture for each EXIF orientation
XMP = b'<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">' \
      b'<rdf:Description xmlns:dc="http://purl.org/dc/elements/1.1/" dc:source="SecretOwner"/></rdf:RDF></x:xmpmeta>'


def corners(width, height, mode="RGB"):
    picture = Image.new("RGB", (width, height))
    draw = ImageDraw.Draw(picture)
    for left, top, colour in ((0, 0, "#dc1e1e"), (1, 0, "#1eb41e"), (0, 1, "#1e1edc"), (1, 1, "#e6dc1e")):
        x, y = left * width // 2, top * height // 2
        draw.rectangle((x, y, x + width // 2, y + height // 2), fill=colour)
    return picture.convert(mode)


def metadata(orientation):
    exif = Image.Exif()
    exif[0x010F], exif[0x0110], exif[0x0112] = "SecretMaker", "SecretCamera", orientation
    exif[0x013B] = "SecretOwner"
    exif[0x8825] = {1: "N", 2: (7.0, 17.0, 29.0), 3: "E", 4: (80.0, 38.0, 31.0)}
    return exif


def turned(picture, orientation):
    return picture if TURN[orientation] is None else picture.transpose(TURN[orientation])


wide = corners(2000, 1500)
wide.save("gps.jpg", quality=80, exif=metadata(1), xmp=XMP, comment="SecretComment")

wide.save("progressive.jpg", quality=80, progressive=True)

for orientation in TURN:
    turned(corners(400, 300), orientation).save(f"orientation-{orientation}.jpg", quality=80, exif=metadata(orientation))

turned(corners(1200, 900), 6).save("turned.jpg", quality=95, exif=metadata(6), xmp=XMP)
subprocess.run(["sips", "-s", "format", "heic", "turned.jpg", "--out", "iphone.heic"], check=True, capture_output=True)
subprocess.run(["heif-enc", "turned.jpg", "orientation-1.jpg", "-o", "two-pictures.heic"], check=True,
               capture_output=True)  # as in spatial photos, which hold one picture for each eye
subprocess.run(["cwebp", "-quiet", "-metadata", "all", "turned.jpg", "-o", "turned.webp"], check=True)
turned(corners(400, 300), 6).save("turned.png", exif=metadata(6))
subprocess.run(["rm", "turned.jpg"], check=True)

clear = corners(400, 300, "RGBA")
clear.paste((0, 0, 0, 0), (150, 100, 250, 200))  # a hole in the middle
clear.save("transparent.png", exif=metadata(1))
clear.save("transparent.webp", lossless=True)

p3 = ImageCms.getOpenProfile(PROFILES + "Display P3.icc")
in_p3 = ImageCms.profileToProfile(corners(400, 300), ImageCms.createProfile("sRGB"), p3)
in_p3.save("display-p3.jpg", quality=95, icc_profile=p3.tobytes())
cmyk = ImageCms.getOpenProfile(PROFILES + "Generic CMYK Profile.icc")
in_cmyk = ImageCms.profileToProfile(corners(400, 300), ImageCms.createProfile("sRGB"), cmyk, outputMode="CMYK")
in_cmyk.save("cmyk.jpg", quality=95)

corners(400, 300, "L").save("grey.jpg", quality=80)
corners(400, 300).save("not-accepted.gif")
corners(400, 300).save("not-accepted.tiff", compression="tiff_lzw")
corners(400, 300).save("document.pdf")
