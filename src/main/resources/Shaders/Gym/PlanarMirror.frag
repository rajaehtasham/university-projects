#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform sampler2D m_ReflectionMap;
uniform vec4 m_MirrorTint;
uniform float m_Reflectivity;
uniform vec3 g_CameraPosition;

varying vec4 vMirrorClip;
varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;

void main() {
    vec2 projUv = (vMirrorClip.xy / max(0.0001, vMirrorClip.w)) * 0.5 + 0.5;
    projUv = clamp(projUv, vec2(0.002), vec2(0.998));

    // Clean 4-tap rotated sub-texel filter smooths reflected silhouette jaggies while staying sharp!
    vec2 duv = max(fwidth(projUv) * 0.35, vec2(0.00045));
    vec3 r0 = texture2D(m_ReflectionMap, clamp(projUv + vec2( duv.x,  duv.y * 0.4), vec2(0.002), vec2(0.998))).rgb;
    vec3 r1 = texture2D(m_ReflectionMap, clamp(projUv + vec2(-duv.x, -duv.y * 0.4), vec2(0.002), vec2(0.998))).rgb;
    vec3 r2 = texture2D(m_ReflectionMap, clamp(projUv + vec2(-duv.x * 0.4,  duv.y), vec2(0.002), vec2(0.998))).rgb;
    vec3 r3 = texture2D(m_ReflectionMap, clamp(projUv + vec2( duv.x * 0.4, -duv.y), vec2(0.002), vec2(0.998))).rgb;
    vec3 refl = (r0 + r1 + r2 + r3) * 0.25;

    // Physical Schlick Fresnel curve for silvered architectural plate glass
    vec3 viewDir = normalize(g_CameraPosition - vWorldPos);
    float ndotv = clamp(abs(dot(normalize(vWorldNormal), viewDir)), 0.0, 1.0);
    float fresnel = mix(0.97, m_Reflectivity, pow(ndotv, 0.55));

    // Clean polished chamfered glass edge bevel
    vec2 edgeDist = min(vUv, 1.0 - vUv);
    float border = smoothstep(0.0, 0.014, min(edgeDist.x, edgeDist.y));
    vec3 glassBase = vec3(0.06, 0.075, 0.09);

    vec3 finalRgb = mix(glassBase, refl * m_MirrorTint.rgb, fresnel);
    finalRgb *= mix(0.78, 1.0, border);

    // Subtle crisp glass surface glint across the plate glass
    float sheen = smoothstep(0.84, 0.99, sin((vUv.x * 2.0 + vUv.y * 1.2) * 3.14159)) * 0.022;
    finalRgb += vec3(0.86, 0.92, 0.98) * sheen;

    // Output linear HDR directly so the main FilterPostProcessor applies ONE unified ACES Tonemap!
    gl_FragColor = vec4(max(finalRgb, vec3(0.0)), 1.0);
}
