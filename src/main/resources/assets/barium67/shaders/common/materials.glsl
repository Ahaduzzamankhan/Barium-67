#ifndef BARIUM_MATERIALS_GLSL
#define BARIUM_MATERIALS_GLSL

// Alpha test for cutout terrain. Texture alpha is not sampled yet; vertex alpha is used.
bool bariumIsCutoutVisible(float alpha) {
	return alpha >= 0.5;
}

float bariumTranslucentAlpha(float alpha, float layerOpacity) {
	return alpha * layerOpacity;
}

#endif
