#version 330 core

layout(location = 0) in int aPosition;
layout(location = 1) in int aUv;
layout(location = 2) in int aColor;
layout(location = 3) in int aLight;

uniform mat4 uViewProj;
uniform vec3 uSectionOffset;

out vec4 vColor;
out vec2 vLight;
out float vShade;
out float vDistance;

const vec3 NORMALS[6] = vec3[6](
	vec3(0.0, -1.0, 0.0),
	vec3(0.0, 1.0, 0.0),
	vec3(0.0, 0.0, -1.0),
	vec3(0.0, 0.0, 1.0),
	vec3(-1.0, 0.0, 0.0),
	vec3(1.0, 0.0, 0.0)
);

void main() {
	vec3 local = vec3(
		float(aPosition & 511),
		float((aPosition >> 9) & 511),
		float((aPosition >> 18) & 511)
	) / 16.0;

	int normalIndex = (aPosition >> 27) & 7;
	vec3 normal = NORMALS[normalIndex];
	// Normal is decoded for future use; tint color already includes face shading.
	float normalDotLight = max(dot(normal, vec3(0.0, 1.0, 0.0)), 0.0);

	vec2 uv = vec2(
		float((aUv >> 8) & 4095),
		float((aUv >> 20) & 4095)
	) / 16.0;

	vColor = vec4(
		float((aColor >> 16) & 255),
		float((aColor >> 8) & 255),
		float(aColor & 255),
		float((aColor >> 24) & 255)
	) / 255.0;
	vLight = vec2(
		float(aLight & 15),
		float((aLight >> 4) & 15)
	) / 15.0;
	vShade = float((aLight >> 8) & 255) / 255.0;
	vShade = clamp(vShade + normalDotLight * 0.0, 0.0, 1.0);

	vec3 relative = local + uSectionOffset;
	vDistance = length(relative);
	gl_Position = uViewProj * vec4(relative, 1.0);
}
