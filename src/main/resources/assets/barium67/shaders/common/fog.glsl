#ifndef BARIUM_FOG_GLSL
#define BARIUM_FOG_GLSL

vec3 bariumApplyFog(vec3 color, float distanceFromCamera, vec3 fogColor, float fogStart, float fogEnd) {
	float range = max(fogEnd - fogStart, 0.0001);
	float factor = clamp((distanceFromCamera - fogStart) / range, 0.0, 1.0);
	return mix(color, fogColor, factor);
}

#endif
