#version 150

// The sky as it is under King Ghidorah's storm, out past the storm's own edge: a dome round whoever's looking.

in vec3 Position;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 way;

void main() {
    way = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
