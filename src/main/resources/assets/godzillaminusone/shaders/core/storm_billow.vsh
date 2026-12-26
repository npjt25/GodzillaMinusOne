#version 150

// King Ghidorah's storm, its billows (storm.StormBillows has the same sums): each is one sprite, turned to whoever's looking. The
// mesh never changes: they're carried round with their layer, drift, swell, roll and part round him in here.

in vec3 Position;   // the middle of its box's cell (x, z), how far up that box it is (y)
in vec2 UV0;        // which of its corners this is (-1 or 1 each way)
in vec4 Color;      // its box's own two numbers, its layer (0, 0.5, 1), how much it hangs
in vec3 Normal;     // how far off its box's middle it is (x, z: in widths), its radius (as a share of 44 blocks)

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Turned;        // (these four as in storm_cloud.vsh)
uniform vec4 Spacing;
uniform vec4 Fading;
uniform vec4 Opening;
uniform vec4 Clock;         // how long it's been going (seconds, at its own pace); (storm_billow.fsh: the rest)

out vec2 corner;
out vec2 sprite;
out vec2 grain_at;
out vec3 across;
out vec3 right;
out vec3 up;
out vec3 to;
out float light;
out float deep;
out float thin;      // how far it is from being in its place yet (0: there): so much the wispier

void main() {
    int layer = int(Color.b * 2.0 + 0.5);
    float spacing = layer == 0 ? Spacing.x : layer == 1 ? Spacing.y : Spacing.z;
    float turn = layer == 0 ? Turned.x : layer == 1 ? Turned.y : Turned.z;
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

    float own = k * 51.3 + v * 97.7 + Normal.x * 31.0 + Normal.y * 17.0 + Normal.z * 11.0 + 60.0;
    float radius = Normal.z * 44.0;
    float c = cos(turn);
    float s = sin(turn);
    vec2 middle = mat2(c, s, -s, c) * (cell + Normal.xy * spacing);
    // coming together out of nothing (or coming apart into it): each drifts in from further out, round and in, growing as it comes
    float together = 1.0 - Fading.x;
    float whose = fract(own * 0.377);
    float come = smoothstep(0.0, 1.0, clamp((together - 0.55 * whose) / 0.45, 0.0, 1.0));
    if (come < 1.0) {
        float left = 1.0 - come;
        float round_by = left * 0.9;
        vec2 out_to = middle + (length(middle) > 0.01 ? normalize(middle) : vec2(1.0, 0.0)) * left * (70.0 + 110.0 * fract(whose * 7.3));
        middle = mat2(cos(round_by), sin(round_by), -sin(round_by), cos(round_by)) * out_to;
    }
    radius *= 0.45 + 0.55 * come;
    if (Opening.z > 0.0) {
        vec2 from = middle - Opening.xy;
        float away = length(from);
        float depth = clamp(1.0 - abs(mix(low, high, 0.5) * Spacing.w - Opening.w) / 60.0, 0.0, 1.0);
        float wide = Opening.z * smoothstep(0.0, 0.6, depth);
        if (away < wide) {
            float out_to = mix(away, wide, 0.86);
            middle = Opening.xy + (away > 0.01 ? from / away : vec2(cos(k * 6.2832), sin(k * 6.2832))) * out_to;
            radius *= mix(1.0, 0.5, 1.0 - away / wide);
        }
    }
    float sway = radius * 0.13;
    vec3 at = vec3(middle.x + cos(own + Clock.x * 0.14) * sway,
            mix(low, high, Position.y) * Spacing.w + sin(own * 1.7 + Clock.x * 0.11) * sway * 0.6,
            middle.y + sin(own * 2.0 + Clock.x * 0.17) * sway);
    at.y += (1.0 - come) * (fract(whose * 3.7) - 0.3) * 40.0;
    thin = 1.0 - come;
    radius *= 1.0 + 0.05 * sin(Clock.x * 0.33 + own);

    // turned to where it's looked at from, not to the screen: turning your head doesn't turn it. (And by the shortest way
    // round from flat on its back, so nothing spins as it goes by overhead.)
    vec3 eye = -(transpose(mat3(ModelViewMat)) * ModelViewMat[3].xyz);
    vec3 way = at - eye;
    float far = max(length(way), 0.01);
    to = way / far;
    float round = max(1.0 + to.y, 0.002);
    vec3 flat_x = vec3(1.0 - to.x * to.x / round, -to.x, -to.x * to.z / round);
    vec3 flat_z = vec3(-to.x * to.z / round, -to.z, 1.0 - to.z * to.z / round);
    float roll = own * 5.0 + Clock.x * (sin(own) < 0.0 ? -0.02 : 0.02);
    right = flat_x * cos(roll) + flat_z * sin(roll);
    up = flat_z * cos(roll) - flat_x * sin(roll);
    at += radius * (right * UV0.x + up * UV0.y) - to * min(radius * 0.39, far * 0.4);

    vec4 seen = ModelViewMat * vec4(at, 1.0);
    gl_Position = ProjMat * seen;
    corner = UV0;
    float which = floor(mod(own * 3.7, 4.0));
    sprite = (vec2(mod(which, 2.0), floor(which * 0.5)) + 0.5 + UV0 * 0.49) * 0.5;
    grain_at = UV0 * radius + own * 13.0;
    across = at;
    light = 0.45 * bill + 0.35 * k + 0.2 * v;
    deep = length(seen.xyz);
}
