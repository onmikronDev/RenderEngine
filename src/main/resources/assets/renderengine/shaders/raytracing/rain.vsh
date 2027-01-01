#version 450
// Drops that fall, what they throw up where they land, and what drips from edges. All of it from the number of the corner and the time.

const int FALLING = 0;
const int SPLASHES = 1;
const int DRIPS = 2;
const int BODIES = 3;
/** What players and mobs throw up, and puddles that pour into a hole. See Splashes. */
const int BURSTS = 4;
const int SPILLS = 5;
const int DROPS_A_BURST = 90;
const int DROPS_A_SPILL = 700;
const float BOX = 32.0;

uniform int uMode;
uniform mat4 uView;
uniform vec3 uEye;
uniform ivec3 uBase;
uniform vec3 uInBlock;
uniform float uTime;
uniform vec2 uWind;
/** Of a pixel, one block away. */
uniform float uPixel;
/** For each column what rain meets first: how high it is, and 1 for rain, 2 for snow, + 4 for water, + 8 for soft ground. */
uniform sampler2D uTops;
/** Middle, top and half the width of players and mobs. */
uniform vec4 uBodies[24];
uniform int uBodyCount;
/** Where it is and how old, then how strong, how wide and its number. */
uniform vec4 uBursts[24];
/** Lower corner at the old top and how old, then sides, water of its own, floor and number. */
uniform vec4 uSpills[12];

out vec2 vAt;
out float vStrength;
flat out int vRound;

float hash(uvec2 v) {
    v = v * 1664525u + 1013904223u;
    v.x += v.y * 1664525u;
    v.y += v.x * 1664525u;
    v ^= v >> 16u;
    v.x += v.y * 1664525u;
    v ^= v >> 16u;
    return float(v.x >> 8u) / 16777216.0;
}

float random(int id, int turn, int which) {
    return hash(uvec2(uint(id) * 16u + uint(which), uint(turn)));
}

/** Stays where it is in the world while the viewer moves, and comes back on the other side. */
vec2 inBox(vec2 place) {
    return mod(place - vec2(uBase.xz & 1023) - uInBlock.xz, BOX) - BOX * 0.5 + uInBlock.xz;
}

vec2 topAt(vec2 p) {
    vec2 top = texelFetch(uTops, (ivec2(floor(p)) + uBase.xz) & 63, 0).rg;
    return vec2(top.x - float(uBase.y), top.y);
}

bool rains(float kind) {
    return (int(kind + 0.5) & 3) == 1;
}

void hide() {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    vStrength = 0.0;
}

/** A corner of something long or round. */
void show(vec3 p, vec3 way, float longer, float wide, float strength) {
    vec3 eye = uEye + uInBlock;
    float dist = distance(p, eye);
    // Thinner than a pixel is a weaker pixel.
    float least = dist * uPixel * 1.1;
    float width = max(wide, least);
    vec3 side = normalize(cross(way, eye - p));
    vec3 up = longer > 0.0 ? way * longer : normalize(cross(side, eye - p)) * width;
    vec3 at = p + side * vAt.x * width + up * vAt.y;
    vStrength = strength * min(1.0, wide / width * 1.6) * smoothstep(0.35, 1.2, dist) * (1.0 - smoothstep(BOX * 0.36, BOX * 0.5, length((p - eye).xz)));
    gl_Position = uView * vec4(at - uInBlock, 1.0);
}

/** One of the droplets that jump up. */
void jump(int id, int turn, vec3 from, float age, float power) {
    float angle = random(id, turn, 5) * 6.2831853;
    float out2 = (0.35 + 0.8 * random(id, turn, 6)) * power;
    float up = (1.3 + 1.5 * random(id, turn, 7)) * power;
    vec3 speed = vec3(cos(angle) * out2, up - 9.8 * age, sin(angle) * out2);
    vec3 p = from + vec3(speed.x * age, up * age - 4.9 * age * age, speed.z * age);
    if (p.y < from.y) {
        hide();
        return;
    }
    vRound = 1;
    show(p, normalize(speed), 0.012 + length(speed) * 0.006, 0.007 + 0.008 * random(id, turn, 8), 0.85);
}

/** A crown of drops around what has hit the water, and some that go straight up. */
void burst(int id) {
    vec4 place = uBursts[id / DROPS_A_BURST * 2];
    vec4 how = uBursts[id / DROPS_A_BURST * 2 + 1];
    int turn = int(how.z);
    float power = sqrt(how.x);
    if (random(id, turn, 1) > how.x * 1.1 + 0.15) {
        hide();
        return;
    }
    bool crown = random(id, turn, 2) < 0.7;
    float angle = random(id, turn, 3) * 6.2831853;
    vec2 way = vec2(cos(angle), sin(angle));
    float aside = (crown ? 0.9 + 1.1 * random(id, turn, 4) : 0.5 * random(id, turn, 4)) * power;
    float up = (crown ? 1.3 + 1.7 * random(id, turn, 5) : 2.2 + 2.0 * random(id, turn, 5)) * power;
    float age = place.w - 0.06 * random(id, turn, 6);
    vec3 p = place.xyz + vec3(way.x, 0.0, way.y) * (how.y * (crown ? 1.0 : 0.4) + aside * age);
    p.y += up * age - 4.9 * age * age;
    if (age < 0.0 || p.y < place.y) {
        hide();
        return;
    }
    vec3 speed = vec3(way.x * aside, up - 9.8 * age, way.y * aside);
    vRound = 1;
    float large = (0.010 + 0.020 * random(id, turn, 7) * random(id, turn, 8)) * (0.7 + 0.5 * power);
    show(p, normalize(speed), large + length(speed) * 0.009, large, 0.95);
}

/** Water from around a broken block runs over the edge and down, less and less of it. What stood on the block falls at once. */
void spill(int id) {
    vec4 place = uSpills[id / DROPS_A_SPILL * 2];
    vec4 how = uSpills[id / DROPS_A_SPILL * 2 + 1];
    int one = id % DROPS_A_SPILL;
    int turn = int(how.w);
    float deep = place.y - how.z;
    float falls = sqrt(max(deep, 0.02) / 4.9);
    vec3 from;
    vec3 speed = vec3(0.0);
    float age;
    float strength = 1.0;
    if (one < 130) {
        if (random(one, turn, 1) > how.y * 1.3) {
            hide();
            return;
        }
        from = place.xyz + vec3(0.08 + 0.84 * random(one, turn, 2), -0.12 * random(one, turn, 3), 0.08 + 0.84 * random(one, turn, 4));
        age = place.w - 0.10 * random(one, turn, 5);
    } else {
        int side = one & 3;
        float period = falls + 0.35;
        float clock = place.w / period - random(one, turn, 1);
        int round_ = int(floor(clock));
        float started = (float(round_) + random(one, turn, 1)) * period;
        // For four seconds
        float left = 1.0 - started / 4.0;
        if ((int(how.x) >> side & 1) == 0 || round_ < 0 || random(one, turn + round_ * 7, 2) > left) {
            hide();
            return;
        }
        // As the water finds its way, in a few streams that wander.
        float stream = float(one >> 2 & 3);
        float along = 0.14 + stream * 0.24 + 0.05 * sin(started * 2.3 + stream * 2.1) + (random(one, turn + round_, 3) - 0.5) * 0.12 * left;
        vec2 inwards = vec2[4](vec2(-1.0, 0.0), vec2(1.0, 0.0), vec2(0.0, -1.0), vec2(0.0, 1.0))[side];
        vec2 edge = vec2(0.5) - inwards * 0.49 + abs(inwards.yx) * (along - 0.5);
        from = place.xyz + vec3(edge.x, 0.02, edge.y);
        speed = vec3(inwards.x, 0.0, inwards.y) * (0.15 + 0.45 * random(one, turn + round_, 4)) * (0.4 + 0.6 * left);
        age = fract(clock) * period;
        strength = 0.6 + 0.4 * left;
    }
    if (age < 0.0) {
        hide();
        return;
    }
    falls = sqrt(max(from.y - how.z, 0.0) / 4.9);
    if (age > falls) {
        // It has landed, and some of it jumps up again.
        if (random(one, turn, 6) > 0.35 || age - falls > 0.35) {
            hide();
            return;
        }
        vec3 ground = from + speed * falls;
        jump(one, turn, vec3(ground.x, how.z + 0.02, ground.z), age - falls, 0.75);
        return;
    }
    vec3 p = from + speed * age - vec3(0.0, 4.9 * age * age, 0.0);
    vec3 way = speed - vec3(0.0, 0.6 + 9.8 * age, 0.0);
    vRound = 2;
    show(p, normalize(way), 0.06 + 0.045 * length(way), 0.007 + 0.010 * random(one, turn, 7), strength);
}

void main() {
    int id = gl_VertexID / 6;
    vAt = vec2[6](vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(1.0, 1.0), vec2(-1.0, -1.0), vec2(1.0, 1.0), vec2(-1.0, 1.0))[gl_VertexID % 6];
    vRound = 0;
    if (uMode == BURSTS) {
        burst(id);
    } else if (uMode == SPILLS) {
        spill(id);
    } else if (uMode == FALLING) {
        float fast = 13.0 + 7.0 * random(id, 0, 1);
        vec3 speed = vec3(uWind.x, -fast, uWind.y);
        vec3 p;
        p.xz = inBox(vec2(random(id, 0, 2), random(id, 0, 3)) * BOX + uWind * uTime);
        float high = 26.0;
        p.y = mod(random(id, 0, 4) * high - fast * uTime - float(uBase.y) - uInBlock.y, high) - high * 0.4 + uInBlock.y;
        vec2 top = topAt(p.xz);
        if (!rains(top.y) || p.y < top.x) {
            hide();
            return;
        }
        show(p, normalize(speed), fast * 0.016, 0.006 + 0.005 * random(id, 0, 5), 0.6 + 0.4 * random(id, 0, 6));
    } else if (uMode == SPLASHES) {
        int spot = id / 5;
        float clock = uTime / 0.5 + random(spot, 0, 1);
        int turn = int(floor(clock));
        vec2 at = inBox(vec2(random(spot, turn, 2), random(spot, turn, 3)) * BOX);
        vec2 top = topAt(at);
        int kind = int(top.y + 0.5);
        // Grass and wool swallow most of it.
        if (!rains(top.y) || (kind & 8) != 0 && id % 5 > 0) {
            hide();
            return;
        }
        jump(id, turn, vec3(at.x, top.x + 0.01, at.y), fract(clock) * 0.5, (kind & 8) != 0 ? 0.55 : (kind & 4) != 0 ? 1.1 : 0.9);
    } else if (uMode == BODIES) {
        if (uBodyCount == 0) {
            hide();
            return;
        }
        int spot = id / 3;
        vec4 body = uBodies[spot % uBodyCount];
        float clock = uTime / 0.4 + random(spot, 0, 1);
        int turn = int(floor(clock));
        vec2 at = body.xz + (vec2(random(spot, turn, 2), random(spot, turn, 3)) * 2.0 - 1.0) * body.w;
        vec2 top = topAt(at);
        if (!rains(top.y) || top.x > body.y) {
            hide();
            return;
        }
        jump(id, turn, vec3(at.x, body.y, at.y), fract(clock) * 0.4, 0.8);
    } else {
        // Along edges with nothing for two blocks below them
        vec2 cell = floor(inBox(floor(vec2(random(id, 0, 1), random(id, 0, 2)) * BOX) + 0.5));
        vec2 way = vec2[4](vec2(1.0, 0.0), vec2(-1.0, 0.0), vec2(0.0, 1.0), vec2(0.0, -1.0))[id & 3];
        vec2 middle = cell + 0.5;
        vec2 roof = topAt(middle);
        vec2 ground = topAt(middle + way);
        if (!rains(roof.y) || roof.x - ground.x < 2.0) {
            hide();
            return;
        }
        float period = 0.9 + 2.2 * random(id, 0, 3);
        float clock = uTime / period + random(id, 0, 4);
        float age = fract(clock) * period;
        float from = ceil(roof.x) - 1.0;
        float y = from - 4.9 * age * age;
        if (y < ground.x) {
            hide();
            return;
        }
        vec2 at = middle + way * 0.54 + way.yx * (random(id, 0, 5) - 0.5);
        vRound = 1;
        show(vec3(at.x, y, at.y), vec3(0.0, -1.0, 0.0), 0.02 + age * 0.12, 0.012, 1.0);
    }
}
