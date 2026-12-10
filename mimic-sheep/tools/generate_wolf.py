"""Generates WolfSpiderModel.java, the wolf spider textures and the wolf previews (needs numpy and Pillow).
Run from the project folder: python3 tools/generate_wolf.py

This is separate from generate.py on purpose, so the Black Widow model is never touched by it.
The wolf spider is a low, bulky, striped spider: carapace with a pale centre stripe, big oval
abdomen, banded tan legs, and the wolf-spider eye pattern (four small eyes in a row, two large
ones above them, two more on top), all glowing white."""
import math, random, os
import numpy as np
from PIL import Image, ImageDraw

random.seed(5)
HITBOX_W = 4.5          # blocks: 3.2x a vanilla spider (1.4)
HITBOX_H = 1.9          # blocks: lower than the black widow (2.25)
HEIGHT_BLOCKS = HITBOX_H

UV = {'brown': (0, 0), 'dark': (64, 0), 'eye': (112, 0), 'tan': (64, 48), 'pale': (104, 48),
      'wool': (0, 32), 'face': (64, 32)}

class Part:
    def __init__(s, name, pos=(0, 0, 0), rot=(0, 0, 0)):
        s.name, s.pos, s.rot, s.boxes, s.kids, s.tip = name, pos, rot, [], [], None
    def box(s, mat, x, y, z, w, h, d):
        s.boxes.append((mat, x, y, z, w, h, d)); return s
    def child(s, *a, **k):
        p = Part(*a, **k); s.kids.append(p); return p

root = Part('root')

# ---------------- sheep (disguise at the start of the morph; same as the black widow's) ----------------
sheep = root.child('sheep', (0, 24, 0))
sheep.child('wool_body', (0, -15, 0)).box('wool', -6, -5, -9, 12, 10, 18)
h = sheep.child('sheep_head', (0, -18, -8))
h.box('face', -3, -4, -6, 6, 6, 8)
h.box('wool', -3.5, -4.5, -3, 7, 7, 6)
for i, (x, z) in enumerate([(-3, 7), (3, 7), (-3, -5), (3, -5)]):
    leg = sheep.child(f'sheep_leg{i}', (x, -12, z))
    leg.box('face', -2, 0, -2, 4, 12, 4)
    leg.box('wool', -2.5, -.5, -2.5, 5, 6, 5)

# ---------------- wolf spider ----------------
HIP = 7.0   # height of the legs' attachment above the ground (unscaled): a low stance
spider = root.child('spider', (0, 24, 0))
thorax = spider.child('thorax', (0, -HIP, -1))
# carapace: long oval, widest in the middle, with a raised ridge down the centre
thorax.box('dark', -4.75, -2.75, -7.25, 9.5, 5.5, 14.5)
thorax.box('dark', -3.5, -4.5, -5.75, 7, 1.75, 12)
thorax.box('dark', -6, -1.5, -3.5, 12, 4, 8)
# pale stripe down the middle and pale margins (two short pieces each, to stay inside the texture)
for z0, ln in ((-5.75, 6.0), (0.25, 6.0)):
    thorax.box('pale', -0.75, -4.75, z0, 1.5, .25, ln)
for sx in (-4.75, 3.85):
    for z0, ln in ((-6.5, 6.5), (0.0, 6.5)):
        thorax.box('pale', sx, -3.0, z0, .9, .25, ln)
# dark radiating streaks on each side of the stripe
for k in range(4):
    z0 = -4.6 + k * 2.4
    for sx in (-1, 1):
        thorax.box('brown', sx * 2.3 - .9, -4.6, z0, 1.8, .15, .7)

head = thorax.child('head', (0, .5, -7.25))
head.box('dark', -3.5, -2.6, -4, 7, 4.7, 4)
# eyes: a row of four small ones, two big ones above, two more on top (all glow)
for cx in (-2.1, -.7, .7, 2.1):
    head.box('eye', cx - .45, .2, -4.35, .9, .9, .4)
for cx in (-1.4, 1.4):
    head.box('eye', cx - .95, -2.2, -4.5, 1.9, 1.9, .5)
for cx in (-2.3, 2.3):
    head.box('eye', cx - .6, -2.85, -2.8, 1.2, .4, 1.2)
for sx in (-1, 1):
    head.box('brown', sx * 1.35 - .9, 1.6, -3.9, 1.8, 3.6, 1.8)            # chelicerae
    head.box('dark', sx * 1.35 - .35, 5.0, -3.5, .7, 1.4, .7)               # fangs
    head.box('tan', sx * 3.5 - .5, .6, -6.0, 1, 1, 3.5)                     # palps
    head.box('tan', sx * 3.5 - .5, 1.6, -6.0, 1, 2, 1)

ab = spider.child('abdomen', (0, -HIP - 1, 3))
cy, cz = -3, 10.5
def ball(w, hh, d, mat='brown'): ab.box(mat, -w / 2, cy - hh / 2, cz - d / 2, w, hh, d)
ab.box('brown', -1.8, -2, -1, 3.6, 3.6, 3)
ball(14, 8, 14); ball(11, 12, 14); ball(11, 9, 18); ball(14.5, 11, 12); ball(8.5, 10, 21); ball(5.5, 6, 23)
# pale lance-shaped stripe on top, dark chevrons on either side
top = cy - 12 / 2 - .25
for k, w in enumerate([1.4, 2.4, 3.2, 3.0, 2.4, 1.8, 1.2]):
    ab.box('pale', -w / 2, top, cz - 5.6 + k * 1.6, w, .25, 1.6)
for k in range(5):
    for sx in (-1, 1):
        ab.box('dark', sx * 3.6 - 1.6 + (1.0 if sx < 0 else -1.0), top, cz - 4.5 + k * 2.3, 3.2, .2, .9)
for k in range(30):  # fine pale hairs round the edge
    x = random.choice((-1, 1)) * random.uniform(6.0, 7.5)
    ab.box('pale', x, cy - random.uniform(-2, 3), cz + random.uniform(-8, 8), .15, .9, .15)

# eight jointed legs: yaw part -> femur -> tibia -> tarsus
A1, A2, A3 = -0.85, 0.30, 1.20           # absolute pitch of each segment (negative = up)
pairs = [  # forward angle, attach z, femur, tibia
    (1.00, -5.0, 14, 14), (0.40, -3.0, 13, 13), (-0.25, -1.0, 12, 12), (-0.85, 1.0, 14, 14)]
LEG = []
for p, (fwd, az, l1, l2) in enumerate(pairs):
    l3 = (HIP + l1 * -math.sin(A1) - l2 * math.sin(A2)) / math.sin(A3)   # reaches the ground
    for side, d in enumerate((-1, 1)):
        i = p * 2 + side
        base = spider.child(f'leg{i}', (d * 4.0, -HIP, az), (0, d * fwd, 0))
        def seg(parent, name, off, angle, length, thick, hairs, mat, band=None):
            q = parent.child(name, off, (0, 0, d * angle))
            q.box(mat, 0 if d > 0 else -length, -thick / 2, -thick / 2, length, thick, thick)
            if band:  # a dark band near the far end of the segment
                bl = length * .22
                q.box('dark', (length - bl) if d > 0 else -length, -thick / 2 - .05, -thick / 2 - .05, bl, thick + .1, thick + .1)
            for k in range(1, hairs + 1):
                u = d * length * k / (hairs + 1)
                q.box('tan', u, -thick / 2 - .8, -.07, .14, .8, .14)
            q.tip = (d * length, 0, 0)
            return q
        f = seg(base, f'femur{i}', (0, 0, 0), A1, l1, 2.5, 3, 'tan', band=True)
        f.box('dark', d * l1 - 1.5, -1.5, -1.5, 3.0, 3.0, 3.0)        # knee
        t = seg(f, f'tibia{i}', (d * l1, 0, 0), A2 - A1, l2, 1.9, 3, 'tan', band=True)
        t.box('dark', d * l2 - 1.0, -1.0, -1.0, 2.0, 2.0, 2.0)           # ankle
        seg(t, f'tarsus{i}', (d * l2, 0, 0), A3 - A2, round(l3, 2), 1.2, 2, 'dark')
        LEG.append((l1, l2, l3))
KNEE = HIP + max(p[2] for p in pairs) * -math.sin(A1) + 1.5
SIZE = HEIGHT_BLOCKS * 16 / KNEE

# ---------------- animation (mirrored in the Java below) ----------------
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

parts = {}
def collect(p):
    parts[p.name] = p
    for k in p.kids: collect(k)
collect(root)
orig = {n: (p.rot, p.pos) for n, p in parts.items()}

def rot(rx, ry, rz):
    c, s = math.cos, math.sin
    X = np.array([[1,0,0],[0,c(rx),-s(rx)],[0,s(rx),c(rx)]])
    Y = np.array([[c(ry),0,s(ry)],[0,1,0],[-s(ry),0,c(ry)]])
    Z = np.array([[c(rz),-s(rz),0],[s(rz),c(rz),0],[0,0,1]])
    return Z @ Y @ X

# ---- pose parameters (these numbers are copied into the Java) ----
REACH = [0.40, 0.30, 0.30, 0.40]
LEAP_SHIFT = [0.50, 0.35, -0.10, -0.45]   # legs swing forward (front pairs) and back (rear pairs) in a leap
CROUCH_DROP = 6.5                          # model px the body drops in the crouch
CROUCH = None                              # (femur raise, tibia, tarsus), solved below
LEAP_FEMUR, LEAP_TIBIA, LEAP_TARSUS, LEAP_PITCH = 0.55, 0.30, 0.25, 0.38

def reset():
    for n, p in parts.items(): p.rot, p.pos = orig[n]

def pose(pos=0.0, amp=0.0, crouch=0.0, leap=0.0, grip=0.0):
    reset()
    cr = CROUCH or (0, 0, 0)
    for i in range(8):
        pair, d = i // 2, (-1 if i % 2 == 0 else 1)
        c = pos + (0 if (pair + i % 2) % 2 == 0 else math.pi)
        swing = -math.cos(c) * REACH[pair] * amp
        lift = max(0, math.sin(c)) * amp
        planted = 1 - min(1, max(0, lift * 2.5))
        b, f, t, ta = (parts[f'{n}{i}'] for n in ('leg', 'femur', 'tibia', 'tarsus'))
        b.rot = (0, b.rot[1] + swing * d + d * LEAP_SHIFT[pair] * leap, 0)
        f.rot = (0, 0, f.rot[2] - lift * .38 * d + planted * .10 * grip * d - (cr[0] * crouch + LEAP_FEMUR * leap) * d)
        t.rot = (0, 0, t.rot[2] - lift * .22 * d + (planted * .34 - lift * .10) * grip * d - (cr[1] * crouch + LEAP_TIBIA * leap) * d)
        ta.rot = (0, 0, ta.rot[2] - (cr[2] * crouch + LEAP_TARSUS * leap) * d)
    sp = parts['spider']
    sp.pos = (0, 24 + CROUCH_DROP * crouch, 0)
    sp.rot = (-LEAP_PITCH * leap, 0, 0)

def tips(scales):
    """World position of every foot (model space, y down, ground at y = 24)."""
    out = []
    def walk(p, M, t):
        t = t + M @ np.array(p.pos, float)
        M = M @ rot(*p.rot) * scales.get(p.name, 1)
        if p.tip is not None and p.name.startswith('tarsus'):
            out.append(t + M @ np.array(p.tip, float))
        for k in p.kids: walk(k, M, t)
    walk(root, np.eye(3), np.zeros(3))
    return np.array(out)

# Solve the crouch: the body sinks CROUCH_DROP px and the knees fold up so the feet stay on the ground
# and about as far out as when standing.
SC = morph_scales(1.0)
pose()
base_reach = np.hypot(tips(SC)[:, 0], tips(SC)[:, 2])
best = None
for x in np.arange(0.0, 1.61, 0.05):
    for u in np.arange(-0.8, 1.01, 0.05):
        for w in np.arange(-0.8, 0.81, 0.05):
            CROUCH = (x, u, w); pose(crouch=1.0)
            tp = tips(SC)
            err = float(np.max(np.abs(tp[:, 1] - 24)))
            spread = float(np.max(np.abs(np.hypot(tp[:, 0], tp[:, 2]) - base_reach)))
            score = err + .06 * spread
            if best is None or score < best[0]: best = (score, x, u, w, err)
CROUCH = (round(best[1], 2), round(best[2], 2), round(best[3], 2))
pose(crouch=1.0)
print('crouch', CROUCH, 'max foot error px', round(float(np.max(np.abs(tips(SC)[:, 1] - 24))), 2))
pose()
print('stand foot error px', round(float(np.max(np.abs(tips(SC)[:, 1] - 24))), 2))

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
out = 'src/main/resources/assets/mimicsheep/textures/entity/wolf_morph'
os.makedirs(out, exist_ok=True)
for name, col in wool_colours.items():
    random.seed(17)
    im = Image.new('RGBA', (128, 64)); d = ImageDraw.Draw(im)
    noise(d, 0, 0, 64, 32, (104, 86, 66), 12)                  # abdomen: mottled brown
    for _ in range(160):                                        # darker flecks and pale hairs
        d.point((random.randrange(64), random.randrange(32)), (62, 50, 40, 255))
    for _ in range(90):
        d.point((random.randrange(64), random.randrange(32)), (150, 128, 100, 255))
    noise(d, 64, 0, 48, 32, (52, 40, 30), 7)                    # carapace: dark brown
    d.rectangle([112, 0, 127, 15], (255, 255, 255, 255))        # eyes
    noise(d, 64, 48, 40, 16, (166, 126, 90), 10)                # legs: tan
    noise(d, 104, 48, 24, 16, (216, 190, 150), 7)               # pale stripes
    noise(d, 0, 32, 64, 32, col, 9)                             # sheep wool
    noise(d, 64, 32, 64, 16, (184, 155, 130), 6)                # sheep face
    for x in (72, 76):  # sheep face: front of head starts at (72, 40)
        d.point((x, 42), (255,) * 4); d.point((x + 1, 42), (20, 20, 20, 255))
    d.rectangle([74, 44, 75, 45], (222, 150, 140, 255))
    im.save(f'{out}/{name}.png')

glow = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
ImageDraw.Draw(glow).rectangle([112, 0, 127, 15], (255, 255, 255, 255))
glow.save('src/main/resources/assets/mimicsheep/textures/entity/wolf_spider_eyes.png')

# ---------------- Java ----------------
def f(v): return f'{v:.3f}'.rstrip('0').rstrip('.') + 'f'
lines = []
def emit(p, parent):
    var = p.name
    cubes = ''.join(f'\n\t\t\t\t.texOffs({UV[m][0]}, {UV[m][1]}).addBox({", ".join(f(v) for v in b)})' for m, *b in p.boxes)
    pose_ = f'PartPose.offsetAndRotation({", ".join(f(v) for v in (*p.pos, *p.rot))})'
    lines.append(f'\t\tPartDefinition {var} = {parent}.addOrReplaceChild("{p.name}", CubeListBuilder.create(){cubes},\n\t\t\t\t{pose_});')
    for k in p.kids: emit(k, var)
reset()
for k in root.kids: emit(k, 'root')

java = '''package dev.mimic.client;

// Generated by tools/generate_wolf.py - edit that script rather than this file.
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

/** The wolf spider: low and bulky, with a crouch before a pounce and legs flung out in the leap. */
public class WolfSpiderModel extends EntityModel<GiantSpiderRenderState> {
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(MimicSheepMod.id("wolf_spider"), "main");

	private static final float SIZE = @SIZE@;
	// Hitbox is @HW@ wide and @HH@ tall (see MimicSheepMod); the model is turned about its middle on ceilings.
	private static final float HITBOX_HALF_WIDTH = @HW2@;   // model px
	private static final float HITBOX_MIDDLE = @HM@;        // model px above the feet
	private static final float STRIDE_SCALE = 2.397f / SIZE;
	private static final float WALK_SPEED = 0.9f * STRIDE_SCALE; // higher = faster leg cycle

	// Pounce poses (solved in tools/generate_wolf.py so the feet stay on the ground in the crouch).
	private static final float CROUCH_DROP = @DROP@;
	private static final float CROUCH_FEMUR = @CF@, CROUCH_TIBIA = @CT@, CROUCH_TARSUS = @CA@;
	private static final float LEAP_FEMUR = @LF@, LEAP_TIBIA = @LT@, LEAP_TARSUS = @LA@, LEAP_PITCH = @LP@;
	private static final float[] LEAP_SHIFT = {@LS@}; // front legs reach forward, rear legs push back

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
	private final ModelPart[] tarsi = new ModelPart[8];

	public WolfSpiderModel(ModelPart root) {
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
			tarsi[i] = tibias[i].getChild("tarsus" + i);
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
		float crouch = state.crouch; // 0..1: lowering itself before a pounce
		float leap = state.leap;     // 0..1: in the air

		// On a ceiling: the whole model turns over about the middle of the hitbox.
		if (state.ceiling > 0.001f) {
			float turn = Mth.PI * state.ceiling;
			float middle = 24.0f - HITBOX_MIDDLE;
			root.zRot = turn;
			root.x = middle * Mth.sin(turn);
			root.y = middle * (1.0f - Mth.cos(turn));
		}

		// Sheep shrinks away
		scale(woolBody, (1 - smooth(0.45f, 0.75f, m)) * (state.sheared ? 0.75f : 1.0f));
		scale(sheepHead, 1 - smooth(0.35f, 0.6f, m));
		for (ModelPart leg : sheepLegs) {
			scale(leg, 1 - smooth(0.35f, 0.65f, m));
		}

		// Spider grows out of it, legs sprouting one at a time
		scale(spider, m <= 0 ? 0 : SIZE * (0.45f + 0.55f * smooth(0.4f, 1.0f, m)));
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

		// Walk cycle: alternating tetrapod gait (legs 0, 3, 4, 7 together, then 1, 2, 5, 6).
		float climb = state.climbBlend;
		float grip = Math.max(climb, state.ceiling); // on a wall or a roof the legs hold on
		float pos = Mth.lerp(climb, state.walkAnimationPos * WALK_SPEED, state.climbPhase * STRIDE_SCALE);
		float amp = Math.max(Math.min(1.0f, state.walkAnimationSpeed * 2.0f), climb) * (1.0f - crouch);
		float[] reach = {0.40f, 0.30f, 0.30f, 0.40f}; // front legs stretch furthest
		float idle = state.ageInTicks * 0.09f;
		for (int i = 0; i < 8; i++) {
			int pair = i / 2;
			int dir = i % 2 == 0 ? -1 : 1;
			float cycle = pos + ((pair + i % 2) % 2 == 0 ? 0.0f : Mth.PI);
			float swing = -Mth.cos(cycle) * reach[pair] * amp * (1.0f + 0.35f * state.scuttle + 0.4f * climb);
			float lift = Math.max(0.0f, Mth.sin(cycle)) * amp;
			float twitch = Mth.sin(state.ageInTicks * 1.3f + i * 2) * shake * 2
					+ Mth.sin(idle * 1.3f + i * 1.9f) * 0.03f * (1.0f - crouch) // restless legs, even when still
					+ state.scuttle * Mth.sin(state.ageInTicks * 2.1f + i * 1.7f) * 0.05f;

			legs[i].yRot += swing * dir + dir * LEAP_SHIFT[pair] * leap;
			femurs[i].zRot -= (lift * 0.38f + twitch + CROUCH_FEMUR * crouch + LEAP_FEMUR * leap) * dir;
			tibias[i].zRot -= (lift * 0.22f + CROUCH_TIBIA * crouch + LEAP_TIBIA * leap) * dir;
			tarsi[i].zRot -= (CROUCH_TARSUS * crouch + LEAP_TARSUS * leap) * dir;

			// Gripping a wall or roof: a planted foot digs its claw in.
			float planted = 1.0f - Mth.clamp(lift * 2.5f, 0.0f, 1.0f);
			tibias[i].zRot += (planted * 0.34f - lift * 0.10f) * grip * dir;
			femurs[i].zRot += planted * 0.10f * grip * dir;
		}

		// Body sways with the steps (less than the black widow: it stays low), and the abdomen breathes.
		spider.y += Mth.cos(pos * 2.0f) * 0.6f * amp + CROUCH_DROP * crouch;
		spider.zRot += Mth.sin(pos) * 0.025f * amp;
		spider.xRot -= LEAP_PITCH * leap; // nose up in the leap
		abdomen.yRot = Mth.sin(pos) * 0.06f * amp;
		abdomen.xRot += Mth.sin(idle) * 0.025f + 0.10f * crouch; // abdomen cocked up behind a crouch
		spider.yScale *= 1.0f - 0.08f * state.scuttle; // flattens out in a burst

		// Climbing: lie flat on the wall, belly to the surface and head up (the body is centred in the hitbox).
		if (climb > 0.001f) {
			spider.xRot -= 1.45f * climb;
			spider.y -= HITBOX_MIDDLE * climb;
			spider.z -= HITBOX_HALF_WIDTH * climb;
			for (int i = 0; i < 8; i++) {
				int dir = i % 2 == 0 ? -1 : 1;
				femurs[i].zRot += 0.2f * climb * dir;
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
java = (java.replace('@SIZE@', f(SIZE)).replace('@HW@', str(HITBOX_W)).replace('@HH@', str(HITBOX_H))
        .replace('@HW2@', f(HITBOX_W * 8)).replace('@HM@', f(HITBOX_H * 8))
        .replace('@DROP@', f(CROUCH_DROP)).replace('@CF@', f(CROUCH[0])).replace('@CT@', f(CROUCH[1]))
        .replace('@CA@', f(CROUCH[2])).replace('@LF@', f(LEAP_FEMUR)).replace('@LT@', f(LEAP_TIBIA))
        .replace('@LA@', f(LEAP_TARSUS)).replace('@LP@', f(LEAP_PITCH))
        .replace('@LS@', ', '.join(f(v) for v in LEAP_SHIFT))
        .replace('@PARTS@', '\n'.join(lines)))
open('src/client/java/dev/mimic/client/WolfSpiderModel.java', 'w').write(java)

# ---------------- previews (own tiny renderer, not the game) ----------------
colour = {'brown': (104,86,66), 'dark': (52,40,30), 'tan': (166,126,90), 'pale': (216,190,150),
          'eye': (255,255,255), 'wool': (233,236,236), 'face': (184,155,130)}
def quads(p, M, t, scales, acc):
    t = t + M @ np.array(p.pos, float)
    M = M @ rot(*p.rot) * scales.get(p.name, 1)
    if scales.get(p.name, 1) <= .01: return
    for mat, x, y, z, w, hh, d in p.boxes:
        c = [t + M @ np.array([x + w*(i&1), y + hh*(i>>1&1), z + d*(i>>2&1)]) for i in range(8)]
        for idx in [(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]:
            acc.append(([c[i] for i in idx], colour[mat]))
    for k in p.kids: quads(k, M, t, scales, acc)

def render(m, W, H, ppb, yaw=-0.75, pitch=0.42, night=False, bg=(196, 178, 150), floor=True):
    acc = []; quads(root, np.eye(3), np.zeros(3), morph_scales(m), acc)
    view = rot(pitch, 0, 0) @ rot(0, yaw, 0)
    img = np.zeros((H, W, 3)) + (((9, 11, 18)) if night else bg); depth = np.full((H, W), 1e9)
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

MORPH_PREVIEW = [0.0, 0.25, 0.45, 0.65]
sheet = Image.new('RGB', (2400, 1560), (196, 178, 150))
reset()
for k, m in enumerate(MORPH_PREVIEW):
    sheet.paste(render(m, 600, 520, 66), (k * 600, 0))
sheet.paste(render(1.0, 1200, 1040, 86), (0, 520))
sheet.paste(render(1.0, 1200, 1040, 62, yaw=0.0, pitch=1.35), (1200, 520))
d = ImageDraw.Draw(sheet)
for k, t in enumerate(['1. sheep', '2. legs sprout', '3. tearing out', '4. growing']):
    d.text((k * 600 + 20, 20), t, (20, 20, 20), font_size=34)
d.text((20, 540), '5. final form', (20, 20, 20), font_size=34)
d.text((1220, 540), 'from above', (20, 20, 20), font_size=34)
sheet.save('preview_wolf.png')
render(1.0, 1400, 900, 140, yaw=-0.35, pitch=0.12, night=True).save('preview_wolf_night.png')

# pounce sequence: stalk, crouch (1 s telegraph), leap
poses = [('stalking', dict(pos=0.6, amp=1.0)), ('crouch 50%', dict(crouch=.5)), ('crouch 100%', dict(crouch=1.0)),
         ('leap', dict(leap=1.0))]
seq = Image.new('RGB', (2400, 1100), (196, 178, 150))
for k, (label, kw) in enumerate(poses):
    pose(**kw)
    seq.paste(render(1.0, 600, 540, 40, yaw=-1.57, pitch=0.12), (k * 600, 0))
    seq.paste(render(1.0, 600, 560, 40, yaw=-0.8, pitch=0.5), (k * 600, 540))
    ImageDraw.Draw(seq).text((k * 600 + 20, 15), label + ' (side)', (20, 20, 20), font_size=30)
    ImageDraw.Draw(seq).text((k * 600 + 20, 555), label + ' (3/4 view)', (20, 20, 20), font_size=30)
seq.save('preview_wolf_pounce.png')

# walk steps and climbing
walk = Image.new('RGB', (2400, 1100), (196, 178, 150))
for k in range(4):
    pose(pos=k * math.pi / 2, amp=1.0)
    walk.paste(render(1.0, 600, 540, 36, yaw=0.0, pitch=1.35), (k * 600, 0))
    walk.paste(render(1.0, 600, 560, 36, yaw=-1.57, pitch=0.12), (k * 600, 540))
    ImageDraw.Draw(walk).text((k * 600 + 20, 15), f'step {k + 1}/4 (from above)', (20, 20, 20), font_size=30)
walk.save('preview_wolf_walk.png')

def pose_climb(phase):
    pose(pos=phase, amp=1.4, grip=1.0)
    sp = parts['spider']; sp.rot = (-1.45, 0, 0); sp.pos = (0, 24 - HITBOX_H * 8, -HITBOX_W * 8)
climb = Image.new('RGB', (2400, 1120), (190, 186, 178))
for k in range(4):
    pose_climb(k * math.pi / 2)
    # the wall is the plane z = spider z; draw the side view with the wall on the right
    climb.paste(render(1.0, 600, 560, 30, yaw=-1.57, pitch=0.0), (k * 600, 0))
    climb.paste(render(1.0, 600, 560, 30, yaw=math.pi, pitch=0.0), (k * 600, 560))
    ImageDraw.Draw(climb).text((k * 600 + 20, 15), f'climb {k + 1}/4 (side)', (20, 20, 20), font_size=26)
climb.save('preview_wolf_climb.png')
reset()
print('SIZE', round(SIZE, 3), 'KNEE', round(KNEE, 2))
