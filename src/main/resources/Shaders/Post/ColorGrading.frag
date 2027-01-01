#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"

uniform COLORTEXTURE m_Texture;
uniform float m_Exposure;
uniform float m_Contrast;
uniform float m_Saturation;
uniform float m_VignetteStrength;
uniform float m_SharpenStrength;
uniform vec2 m_TexelSize;

varying vec2 texCoord;

// Narkowicz ACES Filmic Tone Mapping curve — natural cinema-grade highlight rolloff & true skin tones
vec3 acesFilm(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

vec3 sampleGradeInput(vec2 uv) {
    vec3 c = getColor(m_Texture, uv).rgb;
    return acesFilm(max(c, vec3(0.0)) * m_Exposure);
}

void main() {
    vec4 rawCenter = getColor(m_Texture, texCoord);
    vec3 rgb = acesFilm(max(rawCenter.rgb, vec3(0.0)) * m_Exposure);

    // Subtle AMD FidelityFX-inspired Contrast-Adaptive Sharpening (CAS) for micro-detail crispness
    // without artificial halos or over-sharpening artifacts
    if (m_SharpenStrength > 0.001) {
        vec3 n = sampleGradeInput(texCoord + vec2(0.0, m_TexelSize.y));
        vec3 s = sampleGradeInput(texCoord - vec2(0.0, m_TexelSize.y));
        vec3 e = sampleGradeInput(texCoord + vec2(m_TexelSize.x, 0.0));
        vec3 w = sampleGradeInput(texCoord - vec2(m_TexelSize.x, 0.0));

        vec3 mn = min(rgb, min(min(n, s), min(e, w)));
        vec3 mx = max(rgb, max(max(n, s), max(e, w)));
        vec3 avg = (n + s + e + w) * 0.25;

        // Reduce sharpening automatically on high-contrast edges so jagged silhouettes never ring
        float localContrast = dot(mx - mn, vec3(0.299, 0.587, 0.114));
        float adaptiveWeight = m_SharpenStrength * (1.0 - smoothstep(0.18, 0.55, localContrast));
        rgb = clamp(rgb + (rgb - avg) * adaptiveWeight, mn * 0.96, mx * 1.04);
    }

    // Gentle shadow detail preservation (much deeper & richer than old washed-out lift)
    rgb = rgb + vec3(0.008) * (1.0 - clamp(rgb * 3.5, 0.0, 1.0));

    // Balanced mid-tone contrast
    rgb = (rgb - 0.5) * m_Contrast + 0.5;
    rgb = max(rgb, vec3(0.0));

    // Natural, authentic saturation
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    rgb = mix(vec3(luma), rgb, m_Saturation);

    // Subtle filmic split-tone: clean neutral-cool shadow depth, natural warm highlights
    float shadowMask = clamp(1.0 - luma * 1.75, 0.0, 1.0);
    float highMask = clamp((luma - 0.45) * 1.4, 0.0, 1.0);
    rgb *= mix(vec3(1.0), vec3(0.975, 0.992, 1.022), shadowMask * 0.35);
    rgb *= mix(vec3(1.0), vec3(1.022, 1.008, 0.975), highMask * 0.32);

    // Subtle optical vignette for atmospheric depth
    vec2 centered = texCoord - vec2(0.5);
    float dist = dot(centered, centered);
    float vignette = 1.0 - clamp(dist * m_VignetteStrength * 1.5, 0.0, 0.18);
    rgb *= vignette;

    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), rawCenter.a);
}
