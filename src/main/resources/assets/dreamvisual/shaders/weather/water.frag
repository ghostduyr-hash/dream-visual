#version 150

// Shader-style water on top of the game's water: rolling waves, the world and sky reflected in it (screen-space), the
// bottom seen through it bent by the waves, a Fresnel blend between the two and a hot glint of the sun.

in vec3 View;

uniform sampler2D Sampler0; // the frame before the water
uniform sampler2D Sampler1; // its depth

uniform mat4 ViewProj;
uniform mat4 InvViewProj;
uniform vec3 CamPos;
uniform vec3 SkyTint;
uniform vec3 SunDir;
uniform vec3 Tint;
uniform vec2 Screen;
uniform float Time;
uniform float Reflect;
uniform float Waves;

out vec4 OutColor;

vec3 worldFromDepth(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 pos = InvViewProj * clip;
    return pos.xyz / pos.w;
}

// a few travelling waves; returns the slope of the surface
vec2 slope(vec2 p, float t) {
    vec2 g = vec2(0.0);
    vec4 w[5] = vec4[5](
        vec4(normalize(vec2(1.0, 0.3)), 0.9, 1.1),
        vec4(normalize(vec2(-0.6, 1.0)), 1.4, 1.5),
        vec4(normalize(vec2(0.2, -1.0)), 2.3, 1.9),
        vec4(normalize(vec2(-1.0, -0.4)), 3.7, 2.6),
        vec4(normalize(vec2(0.7, 0.7)), 5.9, 3.3));
    float amp[5] = float[5](0.05, 0.035, 0.022, 0.014, 0.009);
    for (int i = 0; i < 5; i++) {
        float ph = dot(w[i].xy, p) * w[i].z + t * w[i].w;
        g += w[i].xy * w[i].z * amp[i] * cos(ph);
    }
    return g;
}

void main() {
    vec2 uv = gl_FragCoord.xy / Screen;
    float sceneDepth = texture(Sampler1, uv).r;
    if (gl_FragCoord.z > sceneDepth + 0.00003) discard; // something stands in front of this water

    vec3 world = CamPos + View;
    vec2 g = slope(world.xz, Time) * Waves;
    vec3 n = normalize(vec3(-g.x, 1.0, -g.y));
    vec3 inc = normalize(View);
    float dist = length(View);

    // the bottom, bent by the waves and tinted by the water
    vec2 ruv = clamp(uv + n.xz * 0.035 * Waves / (1.0 + dist * 0.04), 0.001, 0.999);
    vec3 refr = texture(Sampler0, ruv).rgb;
    refr = mix(refr, refr * Tint * 1.8 + Tint * 0.08, 0.45);

    // the reflection: march the reflected ray through the depth buffer, else the sky
    vec3 r = reflect(inc, n);
    vec3 sky = mix(SkyTint * 0.75, min(SkyTint * 1.25 + 0.12, vec3(1.0)), clamp(r.y * 1.5, 0.0, 1.0));
    vec3 refl = sky;
    vec3 origin = View + n * 0.05;
    float travelled = 0.6;
    for (int i = 0; i < 28; i++) {
        vec3 p = origin + r * travelled;
        vec4 clip = ViewProj * vec4(p, 1.0);
        if (clip.w <= 0.001) break;
        vec2 suv = (clip.xy / clip.w) * 0.5 + 0.5;
        if (suv.x < 0.0 || suv.x > 1.0 || suv.y < 0.0 || suv.y > 1.0) break;
        float d = texture(Sampler1, suv).r;
        if (d < 1.0) {
            float behind = length(p) - length(worldFromDepth(suv, d));
            if (behind > 0.0 && behind < 1.2 + travelled * 0.1) {
                vec2 edge = smoothstep(vec2(0.0), vec2(0.1), suv) * smoothstep(vec2(0.0), vec2(0.1), 1.0 - suv);
                refl = mix(sky, texture(Sampler0, suv).rgb, edge.x * edge.y);
                break;
            }
        }
        travelled *= 1.18;
    }

    float fresnel = 0.02 + 0.98 * pow(1.0 - clamp(dot(n, -inc), 0.0, 1.0), 5.0);
    vec3 col = mix(refr, refl, clamp(fresnel * Reflect + 0.06, 0.0, 1.0));
    vec3 halfway = normalize(SunDir - inc);
    // a tight glint that the waves break into sparkles, not a broad sheen
    float glint = pow(max(dot(n, halfway), 0.0), 2400.0) * 2.2 * smoothstep(0.0, 0.15, SunDir.y);
    col += glint * vec3(1.0, 0.95, 0.85);
    OutColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
