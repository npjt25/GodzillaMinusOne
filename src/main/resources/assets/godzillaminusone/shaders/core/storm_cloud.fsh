#version 150

uniform vec4 ColorModulator;    // its opacity (a)
uniform vec4 Dark;              // the colour of its darkest
uniform vec4 Pale;              // ...and of its lightest
uniform vec4 Haze;              // the air between, and how far off it takes over (blocks)
uniform vec4 Lamp0;             // lightning inside it: where (x, height, z), how bright
uniform vec4 Lamp1;
uniform vec4 Lamp2;
uniform vec4 Lamp3;
uniform vec4 Tint;              // that light's colour, when it isn't lightning's; (a) how much of it is
uniform vec4 Fading;            // (z) how far whoever's looking is from being under it: 0 there, 1 well outside it; (w) 1: only what's inside its billows, all as dark as their creases

in vec3 local;
in vec3 across;
in vec3 facing;
in float light;
in float deep;

out vec4 fragColor;

float speck(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float soft(vec2 p) {
    vec2 i = floor(p);
    vec2 f = smoothstep(0.0, 1.0, p - i);
    return mix(mix(speck(vec3(i, 7.0)), speck(vec3(i + vec2(1.0, 0.0), 7.0)), f.x),
            mix(speck(vec3(i + vec2(0.0, 1.0), 7.0)), speck(vec3(i + vec2(1.0, 1.0), 7.0)), f.x), f.y);
}

float lamp(vec4 at) {
    vec3 d = across - at.xyz;
    return at.w / (1.0 + dot(d, d) * 0.00024 * 2.2);
}

void main() {
    if (Fading.w > 0.5) {
        fragColor = vec4(mix(Dark.rgb, Haze.rgb, smoothstep(0.25, 1.0, deep / Haze.a) * 0.72), ColorModulator.a);
        return;
    }
    vec3 n = normalize(facing);
    float shade = clamp(dot(n, vec3(-0.43, 0.82, 0.31)) * 0.38 + 0.79, 0.37, 1.18);
    // its tone goes by small square flecks, each all of one tone, in broad soft patches: a patch's edge is ragged, a few
    // flecks of the next one's tone in among its own
    vec3 fleck = floor(local / 2.6 + n * 0.02);
    vec2 patch_at = (fleck.xz + vec2(fleck.y * 0.5)) * 2.6;
    float grain = speck(fleck);
    float tone = 0.62 * soft(patch_at * 0.0125) + 0.30 * soft(patch_at * 0.041 + 19.0) + 0.24 * (light - 0.35)
            + 0.20 * (shade - 0.79) + 0.16 * (grain - 0.5);
    // (from outside it every box stands out from the next, its sides and its top: from beneath it's all one dark ceiling)
    tone += Fading.z * smoothstep(-0.9, -0.2, n.y) * (1.5 * (light - 0.5) + 1.6 * (shade - 0.79));
    tone = mix(tone, floor(tone * 7.0 + 0.5) / 7.0, 0.6);
    vec3 colour = mix(Dark.rgb, Pale.rgb, clamp(tone, -0.6, 2.2));
    colour = mix(colour, Haze.rgb, smoothstep(0.2, 1.0, deep / Haze.a) * 0.8);
    float lit = lamp(Lamp0) + lamp(Lamp1) + lamp(Lamp2) + lamp(Lamp3);
    colour += mix(vec3(1.0, 0.62, 0.20), Tint.rgb, Tint.a) * lit * (0.5 + 0.5 * clamp(tone, 0.0, 1.0));
    // (lit from inside it thins: whatever's in there shows through, darkly)
    float alpha = ColorModulator.a * (1.0 - 0.34 * clamp(lit * 1.4 - 0.12, 0.0, 1.0));
    fragColor = vec4(min(colour, vec3(1.0)), alpha);
}
