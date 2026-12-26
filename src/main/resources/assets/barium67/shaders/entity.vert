#version 330 core

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec4 aColor;

uniform mat4 uViewProj;

out vec4 vColor;
out float vDistance;

void main() {
	vColor = aColor;
	vDistance = length(aPosition);
	gl_Position = uViewProj * vec4(aPosition, 1.0);
}
