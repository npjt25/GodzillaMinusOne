#version 150

// (the game's own position_tex_color leaves out whatever's under a tenth solid, which is all of a soft edge)
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 at;
in vec4 tint;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, at) * tint * ColorModulator;
}
