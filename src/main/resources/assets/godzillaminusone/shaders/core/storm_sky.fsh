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
    // a ceiling of cloud, billow against billow, soft (and only the broad of it far off, or it'd shimmer)
    vec2 at = to.xz / (up + 0.09) * Drift.z + Drift.xy;
    float near = smoothstep(0.04, 0.3, up);
    vec2 bent = at + 26.0 * vec2(soft(at * 0.021 + 5.0), soft(at * 0.021 + 47.0));
    float rolls = 0.55 * abs(2.0 * soft(bent * 0.019) - 1.0) + 0.30 * near * abs(2.0 * soft(bent * 0.047 + 9.0) - 1.0)
            + 0.15 * near * soft(bent * 0.15);
    float tone = 1.25 * rolls + 0.22 * soft(at * 0.006 + 31.0);
    vec3 colour = mix(Dark.rgb, Pale.rgb, clamp(tone, 0.0, 1.0));
    colour = mix(Haze.rgb, colour, smoothstep(0.02, 0.42, up));
    // a strip of paler sky along the horizon, under the far edge of it
    colour += vec3(0.10, 0.12, 0.15) * (1.0 - smoothstep(0.0, 0.035, up));
    colour += vec3(0.5, 0.36, 0.16) * Drift.w * (0.35 + 0.65 * tone);
    fragColor = vec4(min(colour, vec3(1.0)), ColorModulator.a);
}
