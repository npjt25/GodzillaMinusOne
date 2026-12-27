#version 150

uniform sampler2D Sampler0;     // the four grey puffs of the mod's mushroom cloud (textures/effect/storm_billows.png)
uniform vec4 ColorModulator;    // its opacity (a)
uniform vec4 Spacing;           // (w) how high the whole of it is, as many times 50 blocks
uniform vec4 Haze;              // the air between, and how far off it takes over (blocks)
uniform vec4 Lamp0;             // lightning inside it: where (x, height, z), how bright
uniform vec4 Lamp1;
uniform vec4 Lamp2;
uniform vec4 Lamp3;
uniform vec4 Tint;              // that light's colour, when it isn't lightning's; (a) how much of it is
uniform vec4 Clock;             // (y) how dark it is, (z) how light the day is, (w) 0: what's solid of it, 1: its soft edges, over that

in vec2 corner;
in vec2 sprite;
in vec2 grain_at;
in vec3 across;
in vec3 right;
in vec3 up;
in vec3 to;
in float light;
in float deep;
in float thin;

out vec4 fragColor;

float speck(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float soft(vec2 p) {
    vec2 i = floor(p);
    vec2 f = smoothstep(0.0, 1.0, p - i);
    return mix(mix(speck(i), speck(i + vec2(1.0, 0.0)), f.x), mix(speck(i + vec2(0.0, 1.0)), speck(i + vec2(1.0, 1.0)), f.x), f.y);
}

// from its deepest crevices to the edges the light catches: 080B10 10141B 181D25 252B34 343B46 484F59 606874
vec3 smoke(float t) {
    t = clamp(t, 0.0, 1.0) * 6.0;
    vec3 c = mix(vec3(0.031, 0.043, 0.063), vec3(0.063, 0.078, 0.106), clamp(t, 0.0, 1.0));
    c = mix(c, vec3(0.094, 0.114, 0.145), clamp(t - 1.0, 0.0, 1.0));
    c = mix(c, vec3(0.145, 0.169, 0.204), clamp(t - 2.0, 0.0, 1.0));
    c = mix(c, vec3(0.204, 0.231, 0.275), clamp(t - 3.0, 0.0, 1.0));
    c = mix(c, vec3(0.282, 0.310, 0.349), clamp(t - 4.0, 0.0, 1.0));
    return mix(c, vec3(0.376, 0.408, 0.455), clamp(t - 5.0, 0.0, 1.0));
}

float lamp(vec4 at) {
    return at.w * exp(-length(across - at.xyz) * 0.030);
}

void main() {
    vec4 puff = texture(Sampler0, sprite);
    // (its outline's eaten into: no two edges alike, for all there are only four of them)
    float ragged = soft(grain_at * 0.21);
    float a = puff.a - 0.22 * ragged * (1.0 - puff.a * 0.6);
    bool edges = Clock.w > 0.5;
    // (still on its way in, or off: nothing of it's solid, it's a drift of haze, thicker and thicker the nearer it is to its place)
    float body = mix(0.42, 1.4, smoothstep(0.0, 0.35, thin));
    if (edges ? a < 0.03 || a >= body : a < body) {
        discard;
    }
    float r2 = dot(corner, corner);
    float lobe = sqrt(max(0.0, 1.0 - r2));
    float fine = 0.6 * soft(grain_at * 0.085 + 7.0) + 0.4 * soft(grain_at * 0.33);
    float grain = speck(floor(grain_at * 2.6));
    vec3 n = normalize(right * corner.x + up * corner.y - to * (lobe + 0.05));
    float height = clamp(across.y / (62.0 * Spacing.w), 0.0, 1.0);
    // dark beneath and in between, lighter towards the top and wherever it bulges out
    float t = 0.235 + 0.29 * height + 0.46 * (puff.r - 0.50) + 0.40 * (fine - 0.5) + 0.055 * (grain - 0.5)
            + 0.13 * n.y + 0.42 * (light - 0.42);
    t *= 0.42 + 0.58 * smoothstep(0.12, 0.68, lobe);
    vec3 colour = smoke(pow(max(t, 0.0), Clock.y)) * Clock.z;
    colour = mix(colour, Haze.rgb, smoothstep(0.25, 1.0, deep / Haze.a) * 0.72);
    // lightning in it: gold where it is, amber further off, its creases still dark
    float lit = lamp(Lamp0) + lamp(Lamp1) + lamp(Lamp2) + lamp(Lamp3);
    float shows = (0.25 + 1.0 * puff.r * fine + 0.35 * fine) * (1.35 - 0.85 * lobe);
    colour += mix(mix(vec3(0.85, 0.36, 0.05), vec3(1.0, 0.74, 0.30), clamp(lit, 0.0, 1.0)), Tint.rgb, Tint.a) * lit * shows * 1.25;
    float alpha = ColorModulator.a * (1.0 - 0.34 * clamp(lit * 1.4 - 0.12, 0.0, 1.0));
    if (edges) {
        alpha *= smoothstep(0.03, body, a) * 0.9 * (1.0 - smoothstep(0.35, 1.0, thin));
    }
    fragColor = vec4(min(colour, vec3(1.0)), alpha);
}
