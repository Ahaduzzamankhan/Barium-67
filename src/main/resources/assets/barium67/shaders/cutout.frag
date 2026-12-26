#version 330 core

in vec4 vColor;
in vec2 vLight;
in float vShade;
in float vDistance;

uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;

out vec4 fragColor;

#include "common/lighting.glsl"
#include "common/fog.glsl"
#include "common/materials.glsl"

void main() {
	if (!bariumIsCutoutVisible(vColor.a)) {
		discard;
	}
	vec3 lit = vColor.rgb * bariumLightFactor(vLight, vShade);
	vec3 fogged = bariumApplyFog(lit, vDistance, uFogColor, uFogStart, uFogEnd);
	fragColor = vec4(fogged, 1.0);
}
