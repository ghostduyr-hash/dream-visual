#version 150

// The sky shaded at half size, laid over the frame; its colour is already multiplied by its alpha.
uniform sampler2D Sampler0;

in vec2 vNdc;

out vec4 OutColor;

void main() {
    OutColor = texture(Sampler0, vNdc * 0.5 + 0.5);
}
