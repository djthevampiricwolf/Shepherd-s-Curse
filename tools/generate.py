"""Generates GiantSpiderModel.java, its textures, and preview.png (needs numpy and Pillow).
Run from the project folder: python3 tools/generate.py"""
import math, random
import numpy as np
from PIL import Image, ImageDraw

random.seed(3)
HEIGHT_BLOCKS = 2.25   # 2.5x a vanilla spider (0.9 blocks)
MORPH_PREVIEW = [0.0, 0.25, 0.45, 0.65, 1.0]

# material -> texture origin (128x64 sheet)
UV = {'black': (0, 0), 'red': (64, 0), 'eye': (96, 0), 'wool': (0, 32), 'face': (64, 32)}

class Part:
    def __init__(s, name, pos=(0, 0, 0), rot=(0, 0, 0)):
        s.name, s.pos, s.rot, s.boxes, s.kids = name, pos, rot, [], []
    def box(s, mat, x, y, z, w, h, d):
        s.boxes.append((mat, x, y, z, w, h, d)); return s
    def child(s, *a, **k):
        p = Part(*a, **k); s.kids.append(p); return p

root = Part('root')

# ---------------- sheep (disguise at the start of the morph) ----------------
sheep = root.child('sheep', (0, 24, 0))
sheep.child('wool_body', (0, -15, 0)).box('wool', -6, -5, -9, 12, 10, 18)
h = sheep.child('sheep_head', (0, -18, -8))
h.box('face', -3, -4, -6, 6, 6, 8)
h.box('wool', -3.5, -4.5, -3, 7, 7, 6)
for i, (x, z) in enumerate([(-3, 7), (3, 7), (-3, -5), (3, -5)]):
    leg = sheep.child(f'sheep_leg{i}', (x, -12, z))
    leg.box('face', -2, 0, -2, 4, 12, 4)
    leg.box('wool', -2.5, -.5, -2.5, 5, 6, 5)

# ---------------- spider ----------------
spider = root.child('spider', (0, 24, 0))
thorax = spider.child('thorax', (0, -9, -2))
thorax.box('black', -3.5, -2, -5, 7, 4, 9).box('black', -2.5, -3, -3.5, 5, 6, 6)
head = thorax.child('head', (0, 0, -5))
head.box('black', -2.5, -2, -3, 5, 4, 3)
# eight eyes: two big ones in front, six small around them
for x in (-1.3, .3):
    head.box('eye', x, -1.4, -3.35, 1, 1, .4)
for x, y in [(-2.2, -1.7), (-1.0, -2.1), (.5, -2.1), (1.7, -1.7), (-2.3, -.6), (1.8, -.6)]:
    head.box('eye', x, y, -3.3, .5, .5, .4)
for s in (-1, 1):
    head.box('black', s * 1.2 - .7, 1, -3.5, 1.4, 3.5, 1.4)          # chelicerae
    head.box('red', s * 1.1 - .25, 4.5, -3.2, .5, 1.5, .5)           # fangs
    head.box('black', s * 3.0 - .5, .5, -5, 1, 1, 4)                 # palps
    head.box('black', s * 3.0 - .5, 1.5, -5, 1, 3, 1)

ab = spider.child('abdomen', (0, -10, 2))
# stacked boxes make a rounded bulb; centre is (0, -3, 9)
cy, cz = -3, 9
def ball(w, hh, d): ab.box('black', -w / 2, cy - hh / 2, cz - d / 2, w, hh, d)
ab.box('black', -1.5, -2, -1, 3, 3, 4)
ball(14, 8, 12); ball(10, 13, 12); ball(10, 8, 16); ball(12.5, 11, 10.5); ball(12.5, 9.5, 14)
ball(8, 11.5, 15); ball(4, 5, 18)
# red hourglass on the back (seen from above) and underneath
for yy in (cy - 6.5 - .25, cy + 6.5):
    for k, w in enumerate([6, 4.5, 3, 1.5, 3, 4.5, 6]):
        ab.box('red', -w / 2, yy, cz - 4.2 + k * 1.2, w, .25, 1.2)
for k in range(46):  # fine short hairs
    x, z = random.uniform(-4.5, 4.5), cz + random.uniform(-5.5, 5.5)
    if abs(x) < 3.5 and abs(z - cz) < 5: x = math.copysign(random.uniform(3.6, 4.7), x or 1)
    ab.box('black', x, cy - 7.5, z, .15, 1.1, .15)

# eight jointed legs: yaw part -> femur -> tibia -> tarsus
A1, A2, A3 = -1.10, 0.35, 1.25          # absolute pitch of each segment (negative = up)
pairs = [  # forward angle, attach z, femur, tibia
    (1.05, -5.0, 19, 15), (0.40, -3.0, 16, 12), (-0.30, -1.0, 13, 10), (-0.95, 1.0, 18, 13)]
feet_z = []
for p, (fwd, az, l1, l2) in enumerate(pairs):
    l3 = (9 + l1 * -math.sin(A1) - l2 * math.sin(A2)) / math.sin(A3)   # reaches the ground
    for side, d in enumerate((-1, 1)):
        i = p * 2 + side
        base = spider.child(f'leg{i}', (d * 3, -9, az), (0, d * fwd, 0))
        def seg(parent, name, off, angle, length, thick, hairs):
            q = parent.child(name, off, (0, 0, d * angle))
            q.box('black', 0 if d > 0 else -length, -thick / 2, -thick / 2, length, thick, thick)
            for k in range(1, hairs + 1):
                u = d * length * k / (hairs + 1)
                q.box('black', u, -thick / 2 - .8, -.07, .14, .8, .14)
            return q
        f = seg(base, f'femur{i}', (0, 0, 0), A1, l1, 1.8, 5)
        f.box('black', d * l1 - 1.1, -1.1, -1.1, 2.2, 2.2, 2.2)        # knee
        t = seg(f, f'tibia{i}', (d * l1, 0, 0), A2 - A1, l2, 1.3, 4)
        t.box('black', d * l2 - .8, -.8, -.8, 1.6, 1.6, 1.6)           # ankle
        seg(t, f'tarsus{i}', (d * l2, 0, 0), A3 - A2, round(l3, 2), .8, 3)
knee = 9 + max(p[2] for p in pairs) * -math.sin(A1) + 1.1
SIZE = HEIGHT_BLOCKS * 16 / knee

# ---------------- animation (mirrored in Java below) ----------------
def smooth(a, b, x):
    t = min(1, max(0, (x - a) / (b - a))); return t * t * (3 - 2 * t)

def morph_scales(m):
    s = {'spider': SIZE * (.45 + .55 * smooth(.4, 1, m)),
         'thorax': smooth(.2, .6, m), 'abdomen': smooth(.3, .8, m),
         'wool_body': 1 - smooth(.45, .75, m), 'sheep_head': 1 - smooth(.35, .6, m)}
    for i in range(4): s[f'sheep_leg{i}'] = 1 - smooth(.35, .65, m)
    for i in range(8): s[f'leg{i}'] = smooth(.1 + i * .045, .35 + i * .045, m)
    if m <= 0: s['spider'] = 0
    return s

# ---------------- textures ----------------
def noise(d, x0, y0, w, hh, base, var):
    for x in range(x0, x0 + w):
        for y in range(y0, y0 + hh):
            n = random.randint(-var, var)
            d.point((x, y), tuple(max(0, min(255, c + n)) for c in base) + (255,))

wool_colours = dict(white=(233,236,236), orange=(240,118,19), magenta=(189,68,179), light_blue=(58,175,217),
    yellow=(248,197,39), lime=(112,185,25), pink=(237,141,172), gray=(62,68,71), light_gray=(142,142,134),
    cyan=(21,137,145), purple=(121,42,172), blue=(53,57,157), brown=(114,71,40), green=(84,109,27),
    red=(160,39,34), black=(25,22,24))
import os
out = 'src/main/resources/assets/mimicsheep/textures/entity/morph'
os.makedirs(out, exist_ok=True)
for name, col in wool_colours.items():
    random.seed(11)
    im = Image.new('RGBA', (128, 64)); d = ImageDraw.Draw(im)
    noise(d, 0, 0, 64, 32, (16, 15, 18), 5)
    for _ in range(90): d.point((random.randrange(64), random.randrange(32)), (62, 66, 78, 255))  # gloss
    noise(d, 64, 0, 32, 16, (214, 20, 18), 12)
    d.rectangle([96, 0, 111, 15], (255, 255, 255, 255))
    noise(d, 0, 32, 64, 32, col, 9)
    noise(d, 64, 32, 64, 32, (184, 155, 130), 6)
    for x in (72, 76):  # sheep face: front of head starts at (72, 40)
        d.point((x, 42), (255,) * 4); d.point((x + 1, 42), (20, 20, 20, 255))
    d.rectangle([74, 44, 75, 45], (222, 150, 140, 255))
    im.save(f'{out}/{name}.png')

# glow layer: transparent apart from the eyes
glow = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
ImageDraw.Draw(glow).rectangle([96, 0, 111, 15], (255, 255, 255, 255))
glow.save('src/main/resources/assets/mimicsheep/textures/entity/giant_spider_eyes.png')

# ---------------- Java ----------------
def f(v): return f'{v:.3f}'.rstrip('0').rstrip('.') + 'f'
lines = []
def emit(p, parent):
    var = p.name
    cubes = ''.join(f'\n\t\t\t\t.texOffs({UV[m][0]}, {UV[m][1]}).addBox({", ".join(f(v) for v in b)})' for m, *b in p.boxes)
    pose = f'PartPose.offsetAndRotation({", ".join(f(v) for v in (*p.pos, *p.rot))})'
    lines.append(f'\t\tPartDefinition {var} = {parent}.addOrReplaceChild("{p.name}", CubeListBuilder.create(){cubes},\n\t\t\t\t{pose});')
    for k in p.kids: emit(k, var)
for k in root.kids: emit(k, 'root')

java = '''package dev.mimic.client;

// Generated by tools/generate.py - edit that script rather than this file.
import dev.mimic.MimicSheepMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class GiantSpiderModel extends EntityModel<GiantSpiderRenderState> {
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(MimicSheepMod.id("giant_spider"), "main");

	private static final float SIZE = @SIZE@;
	// Shorter legs take more steps over the same distance. 0.8 and 3.0 were tuned at SIZE 2.397.
	private static final float STRIDE_SCALE = 2.397f / SIZE;
	private static final float WALK_SPEED = 0.8f * STRIDE_SCALE; // higher = faster leg cycle

	private final ModelPart sheep;
	private final ModelPart woolBody;
	private final ModelPart sheepHead;
	private final ModelPart[] sheepLegs = new ModelPart[4];
	private final ModelPart spider;
	private final ModelPart thorax;
	private final ModelPart head;
	private final ModelPart abdomen;
	private final ModelPart[] legs = new ModelPart[8];
	private final ModelPart[] femurs = new ModelPart[8];
	private final ModelPart[] tibias = new ModelPart[8];

	public GiantSpiderModel(ModelPart root) {
		super(root);
		sheep = root.getChild("sheep");
		woolBody = sheep.getChild("wool_body");
		sheepHead = sheep.getChild("sheep_head");
		for (int i = 0; i < 4; i++) {
			sheepLegs[i] = sheep.getChild("sheep_leg" + i);
		}
		spider = root.getChild("spider");
		thorax = spider.getChild("thorax");
		head = thorax.getChild("head");
		abdomen = spider.getChild("abdomen");
		for (int i = 0; i < 8; i++) {
			legs[i] = spider.getChild("leg" + i);
			femurs[i] = legs[i].getChild("femur" + i);
			tibias[i] = femurs[i].getChild("tibia" + i);
		}
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

@PARTS@

		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(GiantSpiderRenderState state) {
		super.setupAnim(state);
		float m = state.morph; // 0 = sheep, 1 = spider

		// On a ceiling: the whole model turns over about the middle of the hitbox (model y = 6),
		// so the feet end up at the top of the hitbox, against the roof.
		if (state.ceiling > 0.001f) {
			float turn = Mth.PI * state.ceiling;
			root.zRot = turn;
			root.x = 6.0f * Mth.sin(turn);
			root.y = 6.0f * (1.0f - Mth.cos(turn));
		}

		// Sheep shrinks away
		scale(woolBody, (1 - smooth(0.45f, 0.75f, m)) * (state.sheared ? 0.75f : 1.0f));
		scale(sheepHead, 1 - smooth(0.35f, 0.6f, m));
		for (ModelPart leg : sheepLegs) {
			scale(leg, 1 - smooth(0.35f, 0.65f, m));
		}

		// Spider grows out of it, legs sprouting one at a time
		scale(spider, m <= 0 ? 0 : SIZE * (0.45f + 0.55f * smooth(0.4f, 1.0f, m)));
		if (state.crouching) {
			spider.yScale *= 0.82f; // squat before a pounce
		}
		scale(thorax, smooth(0.2f, 0.6f, m));
		scale(abdomen, smooth(0.3f, 0.8f, m));
		for (int i = 0; i < 8; i++) {
			scale(legs[i], smooth(0.1f + i * 0.045f, 0.35f + i * 0.045f, m));
		}

		// Convulse while changing
		float shake = Mth.sin(m * Mth.PI) * 0.12f;
		sheep.zRot = Mth.sin(state.ageInTicks * 2.3f) * shake;
		spider.zRot = Mth.sin(state.ageInTicks * 1.9f) * shake;
		sheepHead.xRot = Mth.sin(state.ageInTicks * 1.7f) * shake * 3;

		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5f;

		// Walk cycle: alternating tetrapod gait. Legs 0, 3, 4, 7 step together while 1, 2, 5, 6
		// are planted, then they swap. A stepping foot lifts and swings forward; a planted foot
		// pushes back.
		float climb = state.climbBlend;
		float grip = Math.max(climb, state.ceiling); // on a wall or a roof the legs hold on
		float pos = Mth.lerp(climb, state.walkAnimationPos * WALK_SPEED, state.climbPhase * STRIDE_SCALE);
		float amp = Math.max(Math.min(1.0f, state.walkAnimationSpeed * 2.0f), climb);
		float[] reach = {0.40f, 0.30f, 0.30f, 0.40f}; // front legs stretch furthest
		float idle = state.ageInTicks * 0.09f;
		for (int i = 0; i < 8; i++) {
			int pair = i / 2;
			int dir = i % 2 == 0 ? -1 : 1;
			float cycle = pos + ((pair + i % 2) % 2 == 0 ? 0.0f : Mth.PI);
			float swing = -Mth.cos(cycle) * reach[pair] * amp * (1.0f + 0.3f * state.scuttle + 0.4f * climb);
			float lift = Math.max(0.0f, Mth.sin(cycle)) * amp;
			float twitch = Mth.sin(state.ageInTicks * 1.3f + i * 2) * shake * 2
					+ Mth.sin(idle * 1.3f + i * 1.9f) * 0.03f // restless legs, even when still
					+ state.scuttle * Mth.sin(state.ageInTicks * 2.1f + i * 1.7f) * 0.05f; // skittering

			legs[i].yRot += swing * dir;
			femurs[i].zRot -= (lift * 0.38f + twitch) * dir;
			tibias[i].zRot -= lift * 0.22f * dir;

			// Gripping: a foot that is down on a wall or a roof digs its claw in (the tip hooks
			// toward the surface and the leg flexes under the body's weight); the one that is
			// swinging forward feels out the next hold with its tip stretched out.
			float planted = 1.0f - Mth.clamp(lift * 2.5f, 0.0f, 1.0f);
			tibias[i].zRot += (planted * 0.34f - lift * 0.10f) * grip * dir;
			femurs[i].zRot += planted * 0.10f * grip * dir;
		}

		// Body sways and bobs with the steps, and the abdomen breathes.
		spider.y += Mth.cos(pos * 2.0f) * 0.9f * amp;
		spider.zRot += Mth.sin(pos) * 0.03f * amp;
		abdomen.yRot = Mth.sin(pos) * 0.07f * amp;
		abdomen.xRot += Mth.sin(idle) * 0.025f;
		spider.yScale *= 1.0f - 0.06f * state.scuttle; // stays low while scuttling

		// Climbing: lie flat on the wall, belly to the surface and head up, legs fanned out in the
		// wall's plane. The same gait as walking drives the legs, with "forward" now meaning "up".
		if (climb > 0.001f) {
			spider.xRot -= 1.45f * climb;
			spider.y -= 18.0f * climb; // centre the body in the hitbox
			spider.z -= 28.0f * climb; // feet reach the wall in front of it
			for (int i = 0; i < 8; i++) {
				int dir = i % 2 == 0 ? -1 : 1;
				femurs[i].zRot += 0.2f * climb * dir; // legs lie flatter against the wall
			}
		}
	}

	private static float smooth(float from, float to, float x) {
		float t = Mth.clamp((x - from) / (to - from), 0.0f, 1.0f);
		return t * t * (3 - 2 * t);
	}

	private static void scale(ModelPart part, float scale) {
		part.visible = scale > 0.01f;
		part.xScale = scale;
		part.yScale = scale;
		part.zScale = scale;
	}
}
'''
open('src/client/java/dev/mimic/client/GiantSpiderModel.java', 'w').write(
    java.replace('@SIZE@', f(SIZE)).replace('@PARTS@', '\n'.join(lines)))

# ---------------- preview (own tiny renderer, not the game) ----------------
def rot(rx, ry, rz):
    c, s = math.cos, math.sin
    X = np.array([[1,0,0],[0,c(rx),-s(rx)],[0,s(rx),c(rx)]])
    Y = np.array([[c(ry),0,s(ry)],[0,1,0],[-s(ry),0,c(ry)]])
    Z = np.array([[c(rz),-s(rz),0],[s(rz),c(rz),0],[0,0,1]])
    return Z @ Y @ X

colour = {'black': (34,32,40), 'red': (220,25,22), 'eye': (255,255,255), 'wool': (233,236,236), 'face': (184,155,130)}
def quads(p, M, t, scales, acc):
    t = t + M @ np.array(p.pos, float)
    M = M @ rot(*p.rot) * scales.get(p.name, 1)
    if scales.get(p.name, 1) <= .01: return
    for mat, x, y, z, w, hh, d in p.boxes:
        c = [t + M @ np.array([x + w*(i&1), y + hh*(i>>1&1), z + d*(i>>2&1)]) for i in range(8)]
        for idx in [(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]:
            acc.append(([c[i] for i in idx], colour[mat]))
    for k in p.kids: quads(k, M, t, scales, acc)

def render(m, W, H, ppb, yaw=-0.75, pitch=0.42, night=False):
    acc = []; quads(root, np.eye(3), np.zeros(3), morph_scales(m), acc)
    view = rot(pitch, 0, 0) @ rot(0, yaw, 0)   # model space: y down, front = -z
    img = np.zeros((H, W, 3)) + ((9, 11, 18) if night else (196, 178, 150)); depth = np.full((H, W), 1e9)
    for pts, col in acc:
        v = [view @ (q - (0, 24, 0)) for q in pts]
        n = np.cross(v[1] - v[0], v[2] - v[0]); n /= np.linalg.norm(n) + 1e-9
        shade = .55 + .75 * abs(n @ np.array([.3, -.85, -.42]))
        s = [np.array([W/2 + a[0]*ppb/16, H*.72 + a[1]*ppb/16, a[2]]) for a in v]
        if night:
            shade = shade if col == colour['eye'] else shade * .3
        if col == colour['eye']: shade = 1
        for tri in ((s[0], s[1], s[2]), (s[0], s[2], s[3])):
            a, b, c = tri
            den = (b[1]-c[1])*(a[0]-c[0]) + (c[0]-b[0])*(a[1]-c[1])
            if abs(den) < 1e-9: continue
            x0, x1 = max(0, int(min(q[0] for q in tri))), min(W-1, int(max(q[0] for q in tri))+1)
            y0, y1 = max(0, int(min(q[1] for q in tri))), min(H-1, int(max(q[1] for q in tri))+1)
            if x1 < x0 or y1 < y0: continue
            X, Y = np.meshgrid(np.arange(x0, x1+1), np.arange(y0, y1+1))
            l1 = ((b[1]-c[1])*(X-c[0]) + (c[0]-b[0])*(Y-c[1])) / den
            l2 = ((c[1]-a[1])*(X-c[0]) + (a[0]-c[0])*(Y-c[1])) / den
            l3 = 1 - l1 - l2
            z = l1*a[2] + l2*b[2] + l3*c[2]
            mask = (l1 >= -1e-6) & (l2 >= -1e-6) & (l3 >= -1e-6) & (z < depth[y0:y1+1, x0:x1+1])
            depth[y0:y1+1, x0:x1+1][mask] = z[mask]
            img[y0:y1+1, x0:x1+1][mask] = np.minimum(255, np.array(col) * shade)
    return Image.fromarray(img.astype(np.uint8))

sheet = Image.new('RGB', (2400, 1560), (196, 178, 150))
for k, m in enumerate(MORPH_PREVIEW[:4]):
    sheet.paste(render(m, 600, 520, 66), (k * 600, 0))
sheet.paste(render(1.0, 1200, 1040, 92), (0, 520))
sheet.paste(render(1.0, 1200, 1040, 70, yaw=0.0, pitch=1.35), (1200, 520))
d = ImageDraw.Draw(sheet)
for k, t in enumerate(['1. sheep', '2. legs sprout', '3. tearing out', '4. growing']):
    d.text((k * 600 + 20, 20), t, (20, 20, 20), font_size=34)
d.text((20, 540), '5. final form', (20, 20, 20), font_size=34)
d.text((1220, 540), 'from above', (20, 20, 20), font_size=34)
sheet.save('preview.png')
render(1.0, 1400, 900, 150, yaw=-0.35, pitch=0.12, night=True).save('preview_night.png')
print('SIZE', SIZE)


# ---------------- walk-cycle preview (mirrors the Java above) ----------------
parts = {}
def collect(p):
    parts[p.name] = p
    for k in p.kids: collect(k)
collect(root)
orig = {n: p.rot for n, p in parts.items()}
reach = [0.40, 0.30, 0.30, 0.40]
def pose(pos, amp=1.0, grip=0.0):
    for n, p in parts.items(): p.rot = orig[n]
    for i in range(8):
        pair, d = i // 2, (-1 if i % 2 == 0 else 1)
        c = pos + (0 if (pair + i % 2) % 2 == 0 else math.pi)
        swing = -math.cos(c) * reach[pair] * amp
        lift = max(0, math.sin(c)) * amp
        planted = 1 - min(1, max(0, lift * 2.5))
        b = parts[f'leg{i}']; b.rot = (0, orig[b.name][1] + swing * d, 0)
        f = parts[f'femur{i}']; f.rot = (0, 0, orig[f.name][2] - lift * .38 * d + planted * .10 * grip * d)
        t = parts[f'tibia{i}']; t.rot = (0, 0, orig[t.name][2] - lift * .22 * d + (planted * .34 - lift * .10) * grip * d)
walk = Image.new('RGB', (2400, 1100), (196, 178, 150))
for k in range(4):
    pose(k * math.pi / 2)
    walk.paste(render(1.0, 600, 540, 40, yaw=0.0, pitch=1.35), (k * 600, 0))
    walk.paste(render(1.0, 600, 560, 40, yaw=-1.57, pitch=0.12), (k * 600, 540))
d = ImageDraw.Draw(walk)
for k in range(4):
    d.text((k * 600 + 20, 15), f'step {k + 1}/4 (from above)', (20, 20, 20), font_size=30)
    d.text((k * 600 + 20, 555), f'step {k + 1}/4 (side)', (20, 20, 20), font_size=30)
walk.save('preview_walk.png')

# gripping (on a wall or a roof): the same steps with the claws hooked in
gripimg = Image.new('RGB', (2400, 560), (196, 178, 150))
for k in range(4):
    pose(k * math.pi / 2, grip=1.0)
    gripimg.paste(render(1.0, 600, 560, 40, yaw=-1.57, pitch=0.12), (k * 600, 0))
d = ImageDraw.Draw(gripimg)
for k in range(4):
    d.text((k * 600 + 20, 15), f'grip, step {k + 1}/4 (side)', (20, 20, 20), font_size=30)
gripimg.save('preview_grip.png')


# ---------------- climbing preview (mirrors the Java above) ----------------
def pose_climb(phase):
    for n, p in parts.items(): p.rot = orig[n]
    sp = parts['spider']; sp.rot = (-1.45, 0, 0); sp.pos = (0, 6, -28)
    for i in range(8):
        pair, d = i // 2, (-1 if i % 2 == 0 else 1)
        c = phase + (0 if (pair + i % 2) % 2 == 0 else math.pi)
        swing = -math.cos(c) * reach[pair] * 1.4
        lift = max(0, math.sin(c))
        b, f, t = parts[f'leg{i}'], parts[f'femur{i}'], parts[f'tibia{i}']
        b.rot = (0, orig[b.name][1] + swing * d, 0)
        planted = 1 - min(1, max(0, lift * 2.5))
        f.rot = (0, 0, orig[f.name][2] - lift * .38 * d + .2 * d + planted * .10 * d)
        t.rot = (0, 0, orig[t.name][2] - lift * .22 * d + (planted * .34 - lift * .10) * d)
climb = Image.new('RGB', (2400, 1120), (190, 186, 178))
for k in range(4):
    pose_climb(k * math.pi / 2)
    climb.paste(render(1.0, 600, 560, 34, yaw=math.pi, pitch=0.0), (k * 600, 0))
    climb.paste(render(1.0, 600, 560, 34, yaw=-1.57, pitch=0.0), (k * 600, 560))
d = ImageDraw.Draw(climb)
for k in range(4):
    d.text((k * 600 + 20, 15), f'step {k + 1}/4 (facing the wall from outside)', (20, 20, 20), font_size=26)
    d.text((k * 600 + 20, 575), f'step {k + 1}/4 (side; wall on the right)', (20, 20, 20), font_size=26)
climb.save('preview_climb.png')
parts['spider'].pos = (0, 24, 0)
