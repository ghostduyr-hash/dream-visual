#version 150

// a water surface quad, in world space relative to a nearby origin; Shift moves it to camera space
in vec3 Position;

uniform mat4 ViewProj;
uniform vec3 Shift;

out vec3 View;

void main() {
    vec3 p = Position + Shift;
    View = p;
    gl_Position = ViewProj * vec4(p, 1.0);
}
