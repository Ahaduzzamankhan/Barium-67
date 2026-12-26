#version 330 core

in vec4 vColor;
in vec2 vLight;
in float vShade;
in float vAo;
in float vDistance;

uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;
uniform float uLayerOpacity;

out vec4 fragColor;

#include "common/lighting.glsl"
#include "common/fog.glsl"
#include "common/materials.glsl"

void main() {
	float ao = mix(0.55, 1.0, clamp(vAo, 0.0, 1.0));
	vec3 lit = vColor.rgb * bariumLightFactor(vLight, vShade) * ao;
	vec3 fogged = bariumApplyFog(lit, vDistance, uFogColor, uFogStart, uFogEnd);
	fragColor = vec4(fogged, bariumTranslucentAlpha(vColor.a, uLayerOpacity));
}
