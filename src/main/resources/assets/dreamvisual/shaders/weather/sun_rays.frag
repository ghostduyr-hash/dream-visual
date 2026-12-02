#version 150

// Sun rays (light shafts): from every pixel a few samples are taken along the way to the sun on screen; the open sky
// they meet adds light, blocks in the way cut it. Gives the beams through leaves and round the edges of hills.

in vec2 TexCoord;

uniform sampler2D Sampler0; // the frame
uniform sampler2D Sampler1; // its depth

uniform vec2 SunUV;       // the sun (or the moon) on screen, 0..1
uniform float Visible;    // 0..1, fades as it leaves the screen or sets
uniform float Strength;   // 0..1.5
uniform float Length;     // 0.2..1, how far the beams reach
uniform float Aspect;     // width / height
uniform vec3 RayColour;

out vec4 OutColor;

const int STEPS = 48;

float noise(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

void main() {
    vec4 src = texture(Sampler0, TexCoord);
    if (Visible <= 0.001) { OutColor = src; return; }
    vec2 delta = (TexCoord - SunUV) * Length / float(STEPS);
    vec2 uv = TexCoord - delta * noise(gl_FragCoord.xy);
    float light = 0.0, decay = 1.0;
    for (int i = 0; i < STEPS; i++) {
        uv -= delta;
        if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) break;
        float open = texture(Sampler1, uv).r >= 1.0 ? 1.0 : 0.0;
        // only the open sky round the sun gives light, so the beams start at the sun
        float near = exp(-length((uv - SunUV) * vec2(Aspect, 1.0)) * 7.0);
        light += open * near * decay;
        decay *= 0.962;
    }
    light /= float(STEPS) * 0.10;
    // soft knee instead of a hard cap, so there is no ring round the sun
    float soft = 1.0 - exp(-light * 0.9);
    vec3 rays = clamp(RayColour * soft * Strength * Visible * 0.6, 0.0, 1.0);
    // screen blend: bright parts of the picture do not burn out
    OutColor = vec4(1.0 - (1.0 - src.rgb) * (1.0 - rays), src.a);
}
