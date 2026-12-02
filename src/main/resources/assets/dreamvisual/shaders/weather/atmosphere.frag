#version 150

// A shader-pack sky over the finished frame: a scattering-style gradient (deep blue up top, pale at the horizon, warm
// bands at sunrise and sunset), a sun with a soft halo, a layer of drifting clouds lit from the sun's side, and a haze
// that melts far terrain into the sky. By night it gives way to the game's own sky, stars and moon.

in vec2 TexCoord;

uniform sampler2D Sampler0; // the frame
uniform sampler2D Sampler1; // its depth

uniform mat4 InvViewProj;
uniform vec3 SunDir;      // toward the sun, world space
uniform vec3 CamPos;      // the camera, world space
uniform float Strength;   // 0..1, how much of the sky is ours
uniform float Clouds;     // 0 = none, 1 = overcast
uniform float Haze;       // 0..1
uniform float FarDist;    // the render distance, in blocks
uniform float Rain;       // 0..1
uniform float Time;       // seconds

out vec4 OutColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i), b = hash(i + vec2(1.0, 0.0)), c = hash(i + vec2(0.0, 1.0)), d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        s += a * noise(p);
        p = p * 2.03 + vec2(17.1, 9.7);
        a *= 0.5;
    }
    return s;
}

vec3 sunColour(float sunH) {
    return mix(vec3(1.0, 0.48, 0.18), vec3(1.0, 0.94, 0.84), smoothstep(0.0, 0.45, sunH));
}

/** The sky in direction dir; withSun = 0 leaves the sun disk and halo out (for the haze over terrain). */
vec3 sky(vec3 dir, vec3 sun, float withSun) {
    float sunH = sun.y;
    float day = smoothstep(-0.15, 0.25, sunH);
    float sunset = smoothstep(0.6, 0.0, abs(sunH)) * smoothstep(-0.3, 0.0, sunH);
    float up = max(dir.y, 0.0);
    float horizon = pow(1.0 - up, 5.0);

    vec3 zenith = mix(vec3(0.010, 0.016, 0.045), vec3(0.16, 0.36, 0.82), day);
    vec3 low = mix(vec3(0.030, 0.050, 0.110), vec3(0.62, 0.78, 0.96), day);
    vec3 col = mix(zenith, low, horizon);

    // the warm band on the sun's side at sunrise and sunset, and a violet tint above it
    vec2 flatDir = normalize(dir.xz + 1e-4), flatSun = normalize(sun.xz + 1e-4);
    float toward = max(dot(flatDir, flatSun), 0.0);
    vec3 warm = mix(vec3(0.95, 0.35, 0.12), vec3(1.0, 0.62, 0.30), toward);
    float band = pow(1.0 - up, 3.0);
    col = mix(col, warm, sunset * band * (0.2 + 0.8 * toward));
    col += vec3(0.16, 0.05, 0.20) * sunset * (1.0 - horizon) * 0.45;

    // below the horizon the sky darkens toward the ground
    if (dir.y < 0.0) col *= mix(1.0, 0.45, smoothstep(0.0, -0.35, dir.y));

    // rain: grey and flat
    vec3 grey = vec3(dot(col, vec3(0.3, 0.55, 0.15))) * 0.8;
    col = mix(col, grey, Rain * 0.75);

    if (withSun > 0.0) {
        float mu = dot(dir, sun);
        vec3 sc = sunColour(sunH);
        float halo = pow(max(mu, 0.0), 8.0) * 0.06 + pow(max(mu, 0.0), 90.0) * 0.22 + pow(max(mu, 0.0), 1500.0) * 0.9;
        col += sc * halo * smoothstep(-0.2, 0.05, sunH) * (1.0 - Rain * 0.8);
        float disk = smoothstep(0.99955, 0.99975, mu);
        col += sc * disk * 2.5 * smoothstep(-0.04, 0.02, sunH) * (1.0 - Rain);
    }
    return col;
}

/** A layer of clouds 160 blocks over the camera, drifting with time; returns the cloud colour in rgb, cover in a. */
vec4 clouds(vec3 dir, vec3 sun) {
    if (Clouds <= 0.0 || dir.y <= 0.02) return vec4(0.0);
    float height = max(40.0, 190.0 - CamPos.y);
    float t = height / dir.y;
    vec2 p = (CamPos.xz + dir.xz * t) / 700.0 + vec2(Time * 0.0045, Time * 0.0012);
    float cover = clamp(Clouds + Rain * 0.5, 0.0, 1.0);
    float n = fbm(p);
    float shape = smoothstep(1.0 - cover * 0.75 - 0.05, 1.0 - cover * 0.75 + 0.30, n);
    if (shape <= 0.001) return vec4(0.0);
    // light: thinner toward the sun means brighter edges
    float n2 = fbm(p + normalize(sun.xz + 1e-4) * 0.035);
    float lit = clamp(0.65 + (n - n2) * 4.0, 0.35, 1.25);
    float sunH = sun.y;
    float day = smoothstep(-0.15, 0.25, sunH);
    float sunset = smoothstep(0.5, 0.0, abs(sunH)) * smoothstep(-0.3, 0.0, sunH);
    vec3 base = mix(vec3(0.06, 0.07, 0.10), vec3(0.96, 0.97, 1.0), day);
    base = mix(base, vec3(1.0, 0.62, 0.42), sunset * 0.6);
    base = mix(base, vec3(0.45, 0.47, 0.52), Rain * 0.7);
    vec3 col = base * lit;
    // silver lining near the sun
    col += sunColour(sunH) * pow(max(dot(dir, sun), 0.0), 12.0) * 0.6 * day;
    float fade = smoothstep(0.02, 0.18, dir.y);
    return vec4(col, shape * fade * 0.92);
}

void main() {
    vec4 src = texture(Sampler0, TexCoord);
    float depth = texture(Sampler1, TexCoord).r;
    vec4 far = InvViewProj * vec4(TexCoord * 2.0 - 1.0, 1.0, 1.0);
    vec3 dir = normalize(far.xyz / far.w);
    vec3 sun = normalize(SunDir);
    float day = smoothstep(-0.15, 0.25, sun.y);

    if (depth >= 1.0) {
        vec3 s = sky(dir, sun, 1.0);
        vec4 c = clouds(dir, sun);
        s = mix(s, c.rgb, c.a);
        // by night the game's own stars and moon come through
        float amount = Strength * mix(0.18, 1.0, day);
        OutColor = vec4(mix(src.rgb, s, amount), src.a);
        return;
    }
    // far terrain fades into the sky's colour in that direction
    vec4 clip = vec4(TexCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 pos = InvViewProj * clip;
    float dist = length(pos.xyz / pos.w);
    float haze = smoothstep(FarDist * 0.45, FarDist * 0.98, dist) * Haze * mix(0.35, 1.0, day);
    if (haze <= 0.001) { OutColor = src; return; }
    vec3 s = sky(normalize(vec3(dir.x, max(dir.y, 0.0), dir.z)), sun, 0.0);
    OutColor = vec4(mix(src.rgb, s, haze), src.a);
}
