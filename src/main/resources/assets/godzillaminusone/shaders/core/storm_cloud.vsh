#version 150

// King Ghidorah's storm (storm.StormShape has the same sums): each box's corners, from the middle of its cell. The mesh never
// changes: its layers are turned, its undersides heave and it opens round him in here.

in vec3 Position;   // the middle of its cell, before its layer's turned (x, z); its bottom (0) or its top (1)
in vec2 UV0;        // which way this corner is from there (-1 or 1 each way)
in vec4 Color;      // two numbers of its own, its layer (0, 0.5, 1), how much it hangs
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Turned;        // how far each layer's turned; how far its heaving's got
uniform vec4 Spacing;       // how far apart each layer's boxes are; how high the whole of it is, as many times 50 blocks
uniform vec4 Fading;        // how far its layers have come apart (0: together); how much it churns; (storm_cloud.fsh: z); 1: only what's inside its billows, drawn in
uniform vec4 Opening;       // where it's open round him (x, z), how wide, how high up in it

out vec3 local;
out vec3 across;
out vec3 facing;
out float light;
out float deep;

float turned(int layer) {
    return layer == 0 ? Turned.x : layer == 1 ? Turned.y : Turned.z;
}

void main() {
    int layer = int(Color.b * 2.0 + 0.5);
    float spacing = layer == 0 ? Spacing.x : layer == 1 ? Spacing.y : Spacing.z;
    float turn = turned(layer);
    float k = Color.r;
    float v = Color.g;
    float hang = Color.a;
    vec2 cell = Position.xz;
    vec2 off = cell + vec2(0.0001, 0.0);
    float bill = (sin(atan(off.y, off.x) * 4.0 + length(cell) / spacing * 0.6 + turn * 3.0)
            + cos(dot(cell, vec2(0.67, 0.54)) / spacing + Turned.w) + 2.0) * 0.25;
    bill = clamp(bill + Fading.y * 0.22 * sin(Turned.w * 7.0 + k * 40.0), 0.0, 1.0);
    float low = (float(layer) * 12.0 + (1.0 - bill) * 11.0 + v * 2.0) * (1.0 - hang);
    float high = low + 10.0 + 10.0 * bill + 5.0 * v + 8.0 * hang;
    float half_wide = spacing * (1.11 + 0.42 * k) * 0.5;

    // (hidden in its billows: well inside them)
    half_wide *= 1.0 - 0.40 * Fading.w;
    low += 7.0 * Fading.w;
    high = mix(high, max(low + 2.0, high - 9.0), Fading.w);

    float c = cos(turn);
    float s = sin(turn);
    mat2 turning = mat2(c, s, -s, c);
    vec2 middle = turning * cell;
    // coming together out of nothing (or coming apart into it): each drifts in from further out, round and in, growing as it comes
    float together = 1.0 - Fading.x;
    float whose = fract(k * 5.3 + v * 3.1);
    float come = smoothstep(0.0, 1.0, clamp((together - 0.55 * whose) / 0.45, 0.0, 1.0));
    if (Fading.w > 0.5) {
        come = smoothstep(0.80, 1.0, together);     // (hidden inside its billows: not till they're there to hide it)
    } else {
        if (come < 1.0) {
            float left = 1.0 - come;
            float round_by = left * 0.9;
            vec2 out_to = middle + (length(middle) > 0.01 ? normalize(middle) : vec2(1.0, 0.0)) * left * (70.0 + 110.0 * fract(whose * 7.3));
            middle = mat2(cos(round_by), sin(round_by), -sin(round_by), cos(round_by)) * out_to;
        }
    }
    half_wide *= come;
    float core = mix(low, high, 0.5);
    low = mix(core, low, come);
    high = mix(core, high, come);
    // parted round him: what's nearest is pushed furthest, all of it out to the edge of the opening
    if (Opening.z > 0.0) {
        vec2 from = middle - Opening.xy;
        float away = length(from);
        float depth = clamp(1.0 - abs(mix(low, high, 0.5) * Spacing.w - Opening.w) / 60.0, 0.0, 1.0);
        float wide = Opening.z * smoothstep(0.0, 0.6, depth);
        if (away < wide) {
            float to = mix(away, wide, 0.86);
            middle = Opening.xy + (away > 0.01 ? from / away : vec2(cos(k * 6.2832), sin(k * 6.2832))) * to;
            half_wide *= mix(1.0, 0.62, 1.0 - away / wide);
        }
    }
    vec3 at = vec3(middle.x, mix(low, high, Position.y) * Spacing.w, middle.y);
    at.xz += turning * (UV0 * half_wide);

    vec4 seen = ModelViewMat * vec4(at, 1.0);
    gl_Position = ProjMat * seen;
    local = vec3(cell.x + UV0.x * half_wide, mix(low, high, Position.y), cell.y + UV0.y * half_wide);
    across = at;
    facing = vec3(turning * Normal.xz, Normal.y).xzy;
    light = 0.15 * float(layer) + 0.20 * k + 0.50 * bill;
    deep = length(seen.xyz);
}
