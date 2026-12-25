#version 150

uniform vec4 ColorModulator;    // how much of it there is (a)
uniform vec4 Dark;              // as in storm_cloud.fsh
uniform vec4 Pale;
uniform vec4 Haze;
uniform vec4 Drift;             // how far it's drifted by (x, z), how high up it is (blocks); how lit up it is

in vec3 way;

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

void main() {
    vec3 to = normalize(way);
    float up = max(to.y, 0.0);
    // a ceiling of cloud, in the same small square flecks (bigger the further off, or they'd shimmer)
    vec2 at = to.xz / (up + 0.09) * Drift.z + Drift.xy;
    float size = 2.6 * exp2(floor(max(0.0, log2(0.32 / (up + 0.03)))));
    vec2 fleck = floor(at / size) * size;
    float tone = 0.62 * soft(fleck * 0.0125) + 0.30 * soft(fleck * 0.041 + 19.0) + 0.16 * (speck(fleck) - 0.5) + 0.02;
    tone = mix(tone, floor(tone * 7.0 + 0.5) / 7.0, 0.6);
    vec3 colour = mix(Dark.rgb, Pale.rgb, clamp(tone, 0.0, 1.0));
    colour = mix(Haze.rgb, colour, smoothstep(0.02, 0.42, up));
    // a strip of paler sky along the horizon, under the far edge of it
    colour += vec3(0.10, 0.12, 0.15) * (1.0 - smoothstep(0.0, 0.035, up));
    colour += vec3(0.5, 0.36, 0.16) * Drift.w * (0.35 + 0.65 * tone);
    fragColor = vec4(min(colour, vec3(1.0)), ColorModulator.a);
}
