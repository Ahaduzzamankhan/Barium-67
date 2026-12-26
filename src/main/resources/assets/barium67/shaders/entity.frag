#version 330 core

in vec4 vColor;
in float vDistance;

uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;

out vec4 fragColor;

#include "common/fog.glsl"

void main() {
	vec3 fogged = bariumApplyFog(vColor.rgb, vDistance, uFogColor, uFogStart, uFogEnd);
	fragColor = vec4(fogged, vColor.a);
}
