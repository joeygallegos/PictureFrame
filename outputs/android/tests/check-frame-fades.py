import io
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from functools import lru_cache
from pathlib import Path

from PIL import Image


adb, serial, output = sys.argv[1:]
colors = {"red": (214, 37, 54), "green": (30, 153, 78), "blue": (25, 86, 205)}


def classification(pixel):
    for label, rgb in colors.items():
        factor = sum(a * b for a, b in zip(pixel, rgb)) / sum(b * b for b in rgb)
        if 0.12 <= factor <= 1.05 and max(abs(a - factor * b) for a, b in zip(pixel, rgb)) < 9:
            return label, factor
    return None, 0.0


def png(pipe):
    signature = pipe.read(8)
    if not signature:
        return None
    assert signature == b"\x89PNG\r\n\x1a\n", signature
    chunks = [signature]
    while True:
        header = pipe.read(8)
        assert len(header) == 8, header
        size = int.from_bytes(header[:4], "big") + 4
        assert size < 16_000_000, size
        chunk = pipe.read(size)
        assert len(chunk) == size, len(chunk)
        chunks.extend((header, chunk))
        if header[4:] == b"IEND":
            return b"".join(chunks)


def one_frame(command="screencap -p"):
    data = subprocess.run([adb, "-s", serial, "exec-out", command],
                          check=True, capture_output=True, timeout=15).stdout
    with Image.open(io.BytesIO(data)) as image:
        assert image.size == (1280, 800), image.size
        return classification(image.convert("RGB").getpixel((640, 400)))


@lru_cache(maxsize=1)
def library_position():
    remote_xml = "/data/local/tmp/picframe-fade-ui.xml"
    subprocess.run([adb, "-s", serial, "shell", "uiautomator", "dump", remote_xml],
                   check=True, capture_output=True, timeout=15)
    xml = subprocess.run([adb, "-s", serial, "exec-out", "cat", remote_xml],
                         check=True, capture_output=True, timeout=8).stdout
    buttons = ET.fromstring(xml).findall(".//node[@text='Library'][@package='local.smartframe.photo']")
    assert len(buttons) == 1, "Could not identify the slideshow Library button."
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", buttons[0].get("bounds", ""))
    assert bounds, "Library button bounds were not available."
    left, top, right, bottom = map(int, bounds.groups())
    return (left + right) // 2, (top + bottom) // 2


def timed_transition(delay):
    x, y = library_position()
    for _ in range(5):
        before, start_level = one_frame()
        if before and start_level > 0.96:
            break
    else:
        raise AssertionError("The slideshow must be visible before the timed fade check.")
    # Open and dismiss it to start a fresh eight-second slideshow timer.
    subprocess.run([adb, "-s", serial, "shell", "input", "tap", str(x), str(y)],
                   check=True, capture_output=True, timeout=8)
    time.sleep(0.35)
    middle, level = one_frame(f"input keyevent 4; sleep {delay}; screencap -p")
    time.sleep(0.65)
    after, end_level = one_frame()
    if before != after and after and end_level > 0.96 and 0.18 < level < 0.94:
        flight = (middle, [round(level, 2)])
        if middle == before:
            fade_out.append(flight)
        elif middle == after:
            fade_in.append(flight)
    print(f"Timed sample {delay}s: {before} to {after}, {middle} at {level:.2f}", flush=True)


remote = 'i=0; while [ "$i" -lt 180 ]; do screencap -p || exit; i=$((i+1)); done'
origin = time.monotonic()
sequence = []
stable = {}
observations = []
fade_in = []
fade_out = []
capture = subprocess.Popen([adb, "-s", serial, "exec-out", remote], stdout=subprocess.PIPE)
try:
    while time.monotonic() - origin < 40:
        data = png(capture.stdout)
        if data is None:
            break
        with Image.open(io.BytesIO(data)) as image:
            assert image.size == (1280, 800), image.size
            frame = image.convert("RGB")
        elapsed = time.monotonic() - origin
        pixel = frame.getpixel((640, 400))
        label, level = classification(pixel)
        if label and level > 0.96:
            if not sequence or label != sequence[-1]:
                print(f"{elapsed:.2f}s full {label} {pixel}", flush=True)
                sequence.append(label)
                stable.setdefault(label, frame)
                departing = [v for _, name, v in observations if len(sequence) >= 2 and name == sequence[-2]]
                arriving = [v for _, name, v in observations if name == label]
                if departing:
                    fade_out.append((sequence[-2], departing))
                if arriving:
                    fade_in.append((label, arriving))
            observations = []
        elif label and 0.18 < level < 0.88:
            observations.append((elapsed, label, round(level, 2)))
        if len(sequence) >= 4 and fade_in and fade_out:
            break
finally:
    capture.terminate()
    capture.wait(timeout=4)

assert len(sequence) >= 4 and set(sequence[:3]) == set(colors) and sequence[3] == sequence[0], sequence
for delay in (8.16, 7.80, 8.47, 7.94, 8.57, 7.67, 8.07, 8.24, 8.65):
    if fade_in and fade_out:
        break
    if (delay >= 8.16 and not fade_in) or (delay < 8.16 and not fade_out):
        timed_transition(delay)
assert fade_in and fade_out, (fade_in, fade_out)


def near(label, position, expected):
    pixel = stable[label].getpixel(position)
    assert max(abs(a - b) for a, b in zip(pixel, expected)) <= 14, (label, position, pixel, expected)


near("red", (65, 65), (255, 255, 255))
near("green", (815, 65), (255, 255, 255))
near("green", (465, 65), colors["green"])
near("blue", (404, 65), (255, 255, 255))
for name in ("green", "blue"):
    near(name, (100, 400), (0, 0, 0))

evidence = Path(output)
evidence.mkdir(exist_ok=True)
for name, frame in stable.items():
    frame.save(evidence / f"{name}.png")
print(f"Verified three rendered slides, wrap, portrait aspect, and EXIF rotation. Fade-in: {fade_in}. Fade-out: {fade_out}.")
