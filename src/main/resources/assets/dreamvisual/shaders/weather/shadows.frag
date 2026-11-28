#version 150

// Shader-style sun shadows over the finished frame: from every visible point a ray is marched toward the sun through
// the depth buffer; if something on screen stands in the way the point is in shadow. Plus a little ambient occlusion in
// corners, cool shadows and a warm touch where the sun hits.

in vec2 TexCoord;

uniform sampler2D Sampler0; // the frame
uniform sampler2D Sampler1; // its depth

uniform mat4 ViewProj;
uniform mat4 InvViewProj;
uniform vec3 LightDir;     // toward the sun (or the moon at night)
uniform float Strength;    // 0..1
uniform float Length;      // how far a shadow can reach, in blocks
uniform float Steps;
uniform float Occlusion;   // 0..1
uniform float Daylight;    // 1 by day, lower at night

out vec4 OutColor;

const float MAX_DIST = 72.0;

vec3 worldFromDepth(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 pos = InvViewProj * clip;
    return pos.xyz / pos.w;
}

vec3 faceNormal(vec2 uv, float depth, vec3 view) {
    vec2 texel = 1.0 / vec2(textureSize(Sampler1, 0));
    vec2 uvL = uv - vec2(texel.x, 0.0), uvR = uv + vec2(texel.x, 0.0);
    vec2 uvD = uv - vec2(0.0, texel.y), uvU = uv + vec2(0.0, texel.y);
    float dL = texture(Sampler1, uvL).r, dR = texture(Sampler1, uvR).r;
    float dD = texture(Sampler1, uvD).r, dU = texture(Sampler1, uvU).r;
    vec3 ddx = abs(dL - depth) < abs(dR - depth) ? view - worldFromDepth(uvL, dL) : worldFromDepth(uvR, dR) - view;
    vec3 ddy = abs(dD - depth) < abs(dU - depth) ? view - worldFromDepth(uvD, dD) : worldFromDepth(uvU, dU) - view;
    vec3 n = cross(ddx, ddy);
    float len = length(n);
    if (len < 1e-8) return normalize(-view);
    n /= len;
    return dot(n, -view) < 0.0 ? -n : n;
}

float noise(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

vec2 project(vec3 p, out bool ok) {
    vec4 clip = ViewProj * vec4(p, 1.0);
    ok = clip.w > 0.001;
    return (clip.xy / max(clip.w, 1e-4)) * 0.5 + 0.5;
}

void main() {
    vec4 src = texture(Sampler0, TexCoord);
    float depth = texture(Sampler1, TexCoord).r;
    if (depth >= 1.0) { OutColor = src; return; }

    vec3 view = worldFromDepth(TexCoord, depth);
    float dist = length(view);
    if (dist > MAX_DIST) { OutColor = src; return; }
    vec3 normal = faceNormal(TexCoord, depth, view);
    float jitter = noise(gl_FragCoord.xy);

    // the sun's side or the shade: faces turned away are in their own shadow
    float ndl = dot(normal, LightDir);
    float shadow = 1.0 - smoothstep(-0.02, 0.12, ndl);

    if (shadow < 0.99) {
        vec3 origin = view + normal * (0.04 + dist * 0.004);
        int steps = int(clamp(Steps, 8.0, 48.0));
        float stepLen = Length / float(steps);
        for (int i = 0; i < 48; i++) {
            if (i >= steps) break;
            float t = stepLen * (float(i) + 0.5 + jitter);
            vec3 p = origin + LightDir * t;
            bool ok;
            vec2 uv = project(p, ok);
            if (!ok || uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
            float d = texture(Sampler1, uv).r;
            if (d >= 1.0) continue;
            float behind = length(p) - length(worldFromDepth(uv, d));
            if (behind > 0.03 && behind < 0.8 + t * 0.12) {
                shadow = max(shadow, 1.0 - t / Length * 0.35);
                break;
            }
        }
    }
    shadow *= 1.0 - smoothstep(MAX_DIST * 0.6, MAX_DIST, dist);

    // ambient occlusion: how many nearby points around the surface are buried
    float occlusion = 0.0;
    if (Occlusion > 0.001) {
        vec3 t1 = normalize(abs(normal.y) < 0.9 ? cross(normal, vec3(0.0, 1.0, 0.0)) : cross(normal, vec3(1.0, 0.0, 0.0)));
        vec3 t2 = cross(normal, t1);
        float radius = 0.6;
        for (int i = 0; i < 8; i++) {
            float a = (float(i) + jitter) * 0.785398;
            float r = radius * (0.35 + 0.65 * fract(float(i) * 0.618 + jitter));
            vec3 p = view + normal * (0.15 + 0.25 * fract(float(i) * 0.37)) + (t1 * cos(a) + t2 * sin(a)) * r;
            bool ok;
            vec2 uv = project(p, ok);
            if (!ok) continue;
            float d = texture(Sampler1, uv).r;
            float behind = length(p) - length(worldFromDepth(uv, d));
            if (behind > 0.02 && behind < 1.0) occlusion += 1.0;
        }
        occlusion = occlusion / 8.0 * (1.0 - smoothstep(24.0, 40.0, dist));
    }

    vec3 col = src.rgb;
    float k = Strength * Daylight;
    // shadows go darker and a little cooler; sunlit faces get a warm touch
    vec3 shaded = col * mix(vec3(1.0), vec3(0.42, 0.47, 0.6), k);
    vec3 sunny = col * (1.0 + vec3(0.1, 0.06, 0.0) * k * max(ndl, 0.0));
    col = mix(sunny, shaded, shadow);
    col *= 1.0 - Occlusion * occlusion * 0.45;
    OutColor = vec4(clamp(col, 0.0, 1.0), src.a);
}
