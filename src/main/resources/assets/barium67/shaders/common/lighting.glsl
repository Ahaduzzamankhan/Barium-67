#ifndef BARIUM_LIGHTING_GLSL
#define BARIUM_LIGHTING_GLSL

// Minecraft-like brightness approximation from packed sky/block light and face shade.
// A visible minimum keeps preview terrain readable in dark caves and at night.
float bariumLightFactor(vec2 light, float shade) {
	float combined = max(light.x, light.y);
	float brightness = mix(0.30, 1.0, combined);
	return brightness * mix(0.55, 1.0, shade);
}

#endif
