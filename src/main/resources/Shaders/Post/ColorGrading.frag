#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Exposure;
uniform float m_Contrast;
uniform float m_Saturation;
uniform float m_VignetteStrength;

varying vec2 texCoord;

void main() {
    vec4 color = texture2D(m_Texture, texCoord);
    vec3 rgb = color.rgb * m_Exposure;

    // Soft shadow lift so dark rubber/corners stay detailed rather than crushed black
    rgb = rgb + vec3(0.025) * (1.0 - clamp(rgb * 2.5, 0.0, 1.0));

    // Gentle contrast around mid-gray
    rgb = (rgb - 0.5) * m_Contrast + 0.5;
    rgb = max(rgb, vec3(0.0));

    // Clean, natural saturation
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    rgb = mix(vec3(luma), rgb, m_Saturation);

    // Subtle split-tone: clean neutral-cool shadows, warm highlights
    float shadowMask = clamp(1.0 - luma * 1.6, 0.0, 1.0);
    float highMask = clamp((luma - 0.40) * 1.4, 0.0, 1.0);
    vec3 coolShadows = vec3(0.97, 0.99, 1.03);
    vec3 warmHighlights = vec3(1.03, 1.01, 0.96);
    rgb *= mix(vec3(1.0), coolShadows, shadowMask * 0.45);
    rgb *= mix(vec3(1.0), warmHighlights, highMask * 0.45);

    // Very subtle vignette for depth without darkening corners
    vec2 centered = texCoord - vec2(0.5);
    float dist = dot(centered, centered);
    float vignette = 1.0 - clamp(dist * m_VignetteStrength * 1.6, 0.0, 0.22);
    rgb *= vignette;

    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), color.a);
}
