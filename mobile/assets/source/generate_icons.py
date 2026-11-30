import math, sys
def pent(cx, cy, r, rot=-90):
    pts=[(cx+r*math.cos(math.radians(rot+72*k)), cy+r*math.sin(math.radians(rot+72*k))) for k in range(5)]
    return " ".join(f"{x:.1f},{y:.1f}" for x,y in pts), pts

def ball(cx, cy, R):
    """Classic football seen face-on: centre pentagon, five outer pentagons, hexagon seams."""
    ink="#0E2A20"; sw=R*0.05
    pr=R*0.29                      # pentagon "radius"
    poly, ipts = pent(cx, cy, pr)
    parts=[f'<circle cx="{cx}" cy="{cy}" r="{R}" fill="url(#ballShade)"/>',
           f'<polygon points="{poly}" fill="{ink}"/>']
    outer=[]
    for k in range(5):
        a=-90+72*k
        ox, oy = cx+R*0.93*math.cos(math.radians(a)), cy+R*0.93*math.sin(math.radians(a))
        p, pts = pent(ox, oy, pr, rot=a+180)      # one vertex points at the centre
        outer.append(pts)
        parts.append(f'<polygon points="{p}" fill="{ink}" clip-path="url(#ballClip)"/>')
        # seam: centre pentagon vertex -> outer pentagon's inner vertex
        (vx, vy), (ix, iy) = ipts[k], pts[0]
        parts.append(f'<line x1="{vx:.1f}" y1="{vy:.1f}" x2="{ix:.1f}" y2="{iy:.1f}" stroke="{ink}" stroke-width="{sw:.1f}" stroke-linecap="round"/>')
    for k in range(5):
        a=math.radians(-90+72*k+36)
        qx, qy = cx+R*0.80*math.cos(a), cy+R*0.80*math.sin(a)
        # nearest vertices of the two neighbouring outer pentagons meet in Q, then Q runs to the rim
        for pts in (outer[k], outer[(k+1)%5]):
            vx, vy = min(pts, key=lambda v: (v[0]-qx)**2+(v[1]-qy)**2)
            parts.append(f'<line x1="{vx:.1f}" y1="{vy:.1f}" x2="{qx:.1f}" y2="{qy:.1f}" stroke="{ink}" stroke-width="{sw:.1f}" stroke-linecap="round" clip-path="url(#ballClip)"/>')
        ex, ey = cx+R*1.02*math.cos(a), cy+R*1.02*math.sin(a)
        parts.append(f'<line x1="{qx:.1f}" y1="{qy:.1f}" x2="{ex:.1f}" y2="{ey:.1f}" stroke="{ink}" stroke-width="{sw:.1f}" clip-path="url(#ballClip)"/>')
    parts.append(f'<circle cx="{cx}" cy="{cy}" r="{R-5}" fill="none" stroke="{ink}" stroke-width="10"/>')
    parts.append(f'<ellipse cx="{cx-R*0.38}" cy="{cy-R*0.45}" rx="{R*0.22}" ry="{R*0.12}" fill="#fff" opacity="0.45" transform="rotate(-35 {cx-R*0.38} {cy-R*0.45})"/>')
    return "\n".join(parts)

def mark(scale=1.0, dx=0, dy=0):
    # "9" + ball, designed on a 1024 canvas around its centre
    R=205
    bx, by = 668, 520
    return f'''<g transform="translate({dx} {dy}) translate(512 512) scale({scale}) translate(-512 -512)">
  <defs>
    <clipPath id="ballClip"><circle cx="{bx}" cy="{by}" r="{R}"/></clipPath>
  </defs>
  <text x="352" y="712" text-anchor="middle" font-family="Inter Display" font-weight="900" font-size="600"
        fill="url(#gold)" stroke="#0A2A1F" stroke-width="10" paint-order="stroke" letter-spacing="-10">9</text>
  {ball(bx, by, R)}
</g>'''

DEFS='''<defs>
  <radialGradient id="bg" cx="50%" cy="38%" r="75%">
    <stop offset="0" stop-color="#1F7D54"/><stop offset="0.55" stop-color="#11452F"/><stop offset="1" stop-color="#082419"/>
  </radialGradient>
  <linearGradient id="gold" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#FFE07A"/><stop offset="0.5" stop-color="#FFC83D"/><stop offset="1" stop-color="#E39B0B"/>
  </linearGradient>
  <radialGradient id="ballShade" cx="40%" cy="35%" r="75%">
    <stop offset="0" stop-color="#FFFFFF"/><stop offset="0.7" stop-color="#EEF3F0"/><stop offset="1" stop-color="#C5D3CB"/>
  </radialGradient>
</defs>'''

def pitch():
    l='stroke="#FFFFFF" stroke-opacity="0.07" stroke-width="10" fill="none"'
    return f'''<g>
  <line x1="0" y1="512" x2="1024" y2="512" {l}/>
  <circle cx="512" cy="512" r="300" {l}/>
  <rect x="262" y="-10" width="500" height="150" {l}/>
  <rect x="262" y="884" width="500" height="150" {l}/>
</g>'''

kind=sys.argv[1]
if kind=='icon':
    body=f'<rect width="1024" height="1024" fill="url(#bg)"/>{pitch()}{mark(0.98)}'
elif kind=='foreground':   # Android adaptive: keep inside the central ~66% safe zone
    body=mark(0.60)
elif kind=='splash':
    body=mark(0.80)
print(f'<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">{DEFS}{body}</svg>')
