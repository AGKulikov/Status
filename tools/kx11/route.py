# SPDX-License-Identifier: GPL-3.0-or-later
"""Deterministic synthetic drive. Distances to maneuvers are arc lengths, in meters."""
from math import pi, cos, sin, sqrt, ceil
from pathlib import Path
from bisect import bisect_right

TURNS = [(800,1),(1900,-1),(2600,1),(3450,1),(4100,-1),(5000,2)]
STEP = 4 / 3  # seconds per Android sample. 4 video frames per sample at 24 fps, 8x.
RADIUS = 32.
HALF = pi * RADIUS / 4


def generate(folder):
    folder = Path(folder)
    folder.mkdir(parents=True,exist_ok=True)
    profile = [62, 70, 54, 61, 53, 66]
    speeds, coords = [], []
    x, y = 0., 0.
    def heading(s):
        return -pi/2 + sum(d*pi/2 * max(0.,min(1.,(s-z+HALF)/(2*HALF)))
                           for z,d in TURNS[:-1])
    for s in range(5001):
        coords.append(f'{x:.5f},{y:.5f},{heading(s):.6f}\n')
        x += cos(heading(s+0.5))
        y += sin(heading(s+0.5))
        i = min(len(profile)-1,bisect_right([z for z,_ in TURNS], s))
        speeds.append(min([profile[i]/3.6, sqrt(2*1.65*s), sqrt(2*1.85*(5000-s))]
                          + [sqrt((26/3.6)**2 + 2*(1.85 if s<z else 1.55)*max(0.,abs(s-z)-HALF))
                             for z,_ in TURNS[:-1]]))
    times = [0.]
    for a,b in zip(speeds,speeds[1:]):
        times.append(times[-1]+2/(a+b))
    samples = []
    count = ceil(times[-1] / STEP)
    for k in range(count+1):
        t = times[-1]*k/count
        a = min(4999,bisect_right(times,t)-1)
        w = (t-times[a])/(times[a+1]-times[a])
        s = round(a+w)
        speed = round(3.6*((1-w)*speeds[a]+w*speeds[a+1])*times[-1]/(count*STEP))
        distance, direction = next(((z-s,d) for z,d in TURNS if z>s),(0,2))
        samples.append((k,s,speed,distance,direction))
    if samples[0][1:3] != (0,0) or samples[-1][1:] != (5000,0,0,2):
        raise ValueError('Invalid start or arrival')
    if any(b[1] <= a[1] or abs(b[2]-a[2])>11 for a,b in zip(samples,samples[1:])):
        raise ValueError('Nonmonotone distance or implausible acceleration')
    (folder/'route.csv').write_text(''.join(','.join(map(str,row))+'\n' for row in samples))
    (folder/'path.csv').write_text(''.join(coords))
    (folder/'turns.csv').write_text(''.join(f'{s},{d}\n' for s,d in TURNS))
    return samples


if __name__ == '__main__':
    import sys
    series = generate(sys.argv[1])
    print(len(series),series[0],series[-1],(len(series)-1)*STEP)
