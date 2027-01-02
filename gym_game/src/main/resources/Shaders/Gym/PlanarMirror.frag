#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform sampler2D m_ReflectionMap;
uniform vec4 m_MirrorTint;
uniform float m_Reflectivity;
uniform vec2 m_TexelSize;
uniform vec3 g_CameraPosition;

varying vec4 vMirrorClip;
varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;

void main() {
    vec2 projUv = (vMirrorClip.xy / max(0.0001, vMirrorClip.w)) * 0.5 + 0.5;
    projUv = clamp(projUv, vec2(0.0005), vec2(0.9995));

    // Direct razor-sharp reflection sample (no multi-tap box blur!) + clamped 1-texel CAS micro-sharpening
    vec2 ts = max(m_TexelSize, vec2(0.00045));
    vec3 center = texture2D(m_ReflectionMap, projUv).rgb;
    vec3 n = texture2D(m_ReflectionMap, clamp(projUv + vec2(0.0,  ts.y), vec2(0.0005), vec2(0.9995))).rgb;
    vec3 s = texture2D(m_ReflectionMap, clamp(projUv + vec2(0.0, -ts.y), vec2(0.0005), vec2(0.9995))).rgb;
    vec3 e = texture2D(m_ReflectionMap, clamp(projUv + vec2( ts.x, 0.0), vec2(0.0005), vec2(0.9995))).rgb;
    vec3 w = texture2D(m_ReflectionMap, clamp(projUv + vec2(-ts.x, 0.0), vec2(0.0005), vec2(0.9995))).rgb;

    vec3 mn = min(center, min(min(n, s), min(e, w)));
    vec3 mx = max(center, max(max(n, s), max(e, w)));
    vec3 avg = (n + s + e + w) * 0.25;

    // Adaptive contrast-safe micro-sharpening restores resampling crispness without halos or silhouette ringing
    float localContrast = dot(mx - mn, vec3(0.299, 0.587, 0.114));
    float sharpenAmt = 0.26 * (1.0 - smoothstep(0.22, 0.65, localContrast));
    vec3 refl = clamp(center + (center - avg) * sharpenAmt, mn, mx);

    // Physical Schlick Fresnel curve for high-clarity silvered commercial gym plate glass
    vec3 viewDir = normalize(g_CameraPosition - vWorldPos);
    float ndotv = clamp(abs(dot(normalize(vWorldNormal), viewDir)), 0.0, 1.0);
    float fresnel = mix(0.985, m_Reflectivity, pow(ndotv, 0.65));

    // Clean subtle chamfered glass edge bevel (no hazy diagonal veil)
    vec2 edgeDist = min(vUv, 1.0 - vUv);
    float border = smoothstep(0.0, 0.007, min(edgeDist.x, edgeDist.y));
    vec3 glassBase = vec3(0.04, 0.05, 0.06);

    vec3 finalRgb = mix(glassBase, refl * m_MirrorTint.rgb, fresnel);
    finalRgb *= mix(0.86, 1.0, border);

    // Output linear HDR directly so the main FilterPostProcessor applies ONE unified ACES Tonemap!
    gl_FragColor = vec4(max(finalRgb, vec3(0.0)), 1.0);
}
