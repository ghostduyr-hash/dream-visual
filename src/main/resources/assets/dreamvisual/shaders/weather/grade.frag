#version 150

// Colour grading over the world: brightness, contrast, saturation, vibrance and temperature.

in vec2 TexCoord;

uniform sampler2D Sampler0; // the frame

uniform float Brightness;  // -1..1
uniform float Contrast;    // 0..2
uniform float Saturation;  // 0..2
uniform float Vibrance;    // 0..1
uniform float Temperature; // -1..1, cold to warm

out vec4 OutColor;

void main() {
    vec4 src = texture(Sampler0, TexCoord);
    vec3 c = src.rgb;
    // brightness: lifts or lowers the whole picture, more in the lights than in the shadows
    c = c * (1.0 + Brightness * 0.55) + Brightness * 0.04;
    // contrast round middle grey
    c = (c - 0.5) * Contrast + 0.5;
    // saturation
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, Saturation);
    // vibrance: lifts the dull colours, leaves the vivid ones
    float mx = max(c.r, max(c.g, c.b)), mn = min(c.r, min(c.g, c.b));
    float sat = mx - mn;
    c = mix(vec3(l), c, 1.0 + Vibrance * (1.0 - sat) * 0.9);
    // temperature
    c *= vec3(1.0 + Temperature * 0.12, 1.0 + Temperature * 0.02, 1.0 - Temperature * 0.12);
    OutColor = vec4(clamp(c, 0.0, 1.0), src.a);
}
