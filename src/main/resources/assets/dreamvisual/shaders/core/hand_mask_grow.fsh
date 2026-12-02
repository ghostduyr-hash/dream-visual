#version 150

// Grows the hands' mask along one axis by the reach of the glow or the flames, so a pixel tells in one tap whether
// any hand is close enough to light it. Run once across and once down.
layout(std140) uniform HandMask {
    vec4 Params; // xy: one texel along the axis, z: how many texels to reach
};

uniform sampler2D Sampler0;

in vec2 vNdc;

out vec4 OutColor;

void main() {
    vec2 uv = vNdc * 0.5 + 0.5;
    int reach = int(Params.z + 0.5);
    float a = texture(Sampler0, uv).r;
    for (int i = 1; i <= 64; i++) {
        if (i > reach || a > 0.0) break;
        a = max(a, texture(Sampler0, uv + Params.xy * float(i)).r);
        a = max(a, texture(Sampler0, uv - Params.xy * float(i)).r);
    }
    OutColor = vec4(a, a, a, 1.0);
}
