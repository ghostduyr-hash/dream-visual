#version 150

// Where the hands are, at an eighth of the size: each texel covers an 8x8 block of the captured hands and keeps the
// strongest alpha in it (16 filtered taps, each the average of 2x2 pixels).
uniform sampler2D Sampler0;

in vec2 vNdc;

out vec4 OutColor;

void main() {
    vec2 px = 1.0 / vec2(textureSize(Sampler0, 0));
    vec2 uv = vNdc * 0.5 + 0.5;
    // the block's corner in full-size pixels, then the centres of its 2x2 quads
    vec2 corner = uv - 4.0 * px;
    float a = 0.0;
    for (int y = 0; y < 4; y++) {
        for (int x = 0; x < 4; x++) {
            a = max(a, texture(Sampler0, corner + (vec2(x, y) * 2.0 + 1.0) * px).a);
        }
    }
    OutColor = vec4(a, a, a, 1.0);
}
