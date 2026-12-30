#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Contrast;
uniform float m_Saturation;
uniform float m_VignetteStrength;

varying vec2 texCoord;

void main() {
    vec4 color = texture2D(m_Texture, texCoord);
    vec3 rgb = color.rgb;

    // 1. Contrast around mid-gray
    rgb = (rgb - 0.5) * m_Contrast + 0.5;

    // 2. Saturation boost
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    rgb = mix(vec3(luma), rgb, m_Saturation);

    // 3. Split-tone color grading: cool shadows, warm highlights
    float shadowMask = clamp(1.0 - luma * 1.6, 0.0, 1.0);
    float highMask = clamp((luma - 0.35) * 1.5, 0.0, 1.0);
    vec3 coolShadows = vec3(0.94, 0.98, 1.06);
    vec3 warmHighlights = vec3(1.06, 1.01, 0.93);
    rgb *= mix(vec3(1.0), coolShadows, shadowMask * 0.65);
    rgb *= mix(vec3(1.0), warmHighlights, highMask * 0.65);

    // 4. Subtle vignette for depth
    vec2 centered = texCoord - vec2(0.5);
    float dist = dot(centered, centered);
    float vignette = 1.0 - clamp(dist * m_VignetteStrength * 2.2, 0.0, 0.45);
    rgb *= vignette;

    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), color.a);
}
