"""Draw our small N monogram at the two supported iPhone home-screen sizes."""
import struct
import zlib


def chunk(name, data):
    return (struct.pack(">I", len(data)) + name + data
            + struct.pack(">I", zlib.crc32(name + data)))


def icon(size):
    pixels = bytearray()
    for iy in range(size):
        pixels.append(0)
        for ix in range(size):
            x, y = (ix + 0.5) / size, (iy + 0.5) / size
            # Antialias the stroke with a one-pixel soft edge.
            distance = 1
            for x0, y0, x1, y1 in ((.26, .76, .26, .24),
                                    (.26, .24, .74, .76),
                                    (.74, .76, .74, .42)):
                dx, dy = x1 - x0, y1 - y0
                t = max(0, min(1, ((x-x0)*dx + (y-y0)*dy)/(dx*dx + dy*dy)))
                distance = min(distance, ((x-x0-t*dx)**2 + (y-y0-t*dy)**2)**.5)
            n = max(0, min(1, (.063 - distance)*size + .5))
            dot = max(0, min(1, (.072 - ((x-.74)**2 + (y-.215)**2)**.5)*size + .5))
            shade = (x + 1-y)*.5
            bg = (7 + 15*shade, 20 + 60*shade, 39 + 110*shade)
            for a, b, c, d in zip(bg, (106, 235, 213), (252, 255, 255), (87, 244, 205)):
                pixels.append(round(a*(1-n-dot) + (b*x + c*(1-x))*n + d*dot))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels, 9)) + chunk(b"IEND", b""))
