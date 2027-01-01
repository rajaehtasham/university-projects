#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;
uniform mat4 g_WorldMatrix;
uniform mat4 m_MirrorViewProj;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec2 inTexCoord;

varying vec4 vMirrorClip;
varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;

void main() {
    vec4 worldPos = g_WorldMatrix * vec4(inPosition, 1.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize((g_WorldMatrix * vec4(inNormal, 0.0)).xyz);
    vUv = inTexCoord;
    vMirrorClip = m_MirrorViewProj * worldPos;
    gl_Position = g_WorldViewProjectionMatrix * vec4(inPosition, 1.0);
}
