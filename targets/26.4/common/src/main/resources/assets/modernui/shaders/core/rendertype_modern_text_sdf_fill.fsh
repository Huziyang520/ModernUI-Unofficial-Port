#version 330
#extension GL_ARB_separate_shader_objects : require
// This file is part of Modern UI.
// Copyright (C) 2024 BloCamLimb.
// Licensed under LGPL-3.0-or-later.

// MC 26.3: renderpearl compiles GLSL to SPIR-V via shaderc. The custom
// import directive is '#include' (was '#moj_import'), and the separate
// shader objects model requires explicit locations on every user
// input/output, matching the locations emitted by minecraft:core/text.vsh.

// MC 26.4 marks world text pipelines with AFFECTED_BY_FOG_AND_LIGHT;
// GUI and see-through variants do not define it and emit no fog varyings.
#ifdef AFFECTED_BY_FOG_AND_LIGHT
#include <minecraft:fog.glsl>
#endif
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

#ifdef AFFECTED_BY_FOG_AND_LIGHT
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

// Keep in sync with GlyphManager#SDF_SPREAD: the A8 font atlas stores a signed distance field,
// 0.5 on the outline, one texel of distance per 1/(2*SPREAD) of the stored range.
const float SDF_SPREAD = 2.0;
// half a texel of thinning, the bilinear reconstruction tends to fatten thin stems
const float SDF_BIAS = 0.04;

void main() {
    // must be BILINEAR sampling
    vec4 texColor = textureLod(Sampler0, texCoord0, 0.0);

    // signed distance to the outline, in texels, positive inside the glyph
    float dist = (texColor.a - 0.5) * (2.0 * SDF_SPREAD) + SDF_BIAS;

    /*vec2 grad = vec2(dFdx(dist), dFdy(dist));
    float afwidth = 0.7 * length(grad);*/ // L2 norm (exact)

    // the derivative is zero in the saturated interior and exterior, so guard the division
    // Minecraft uses non-premultiplied alpha blending
    texColor.a = clamp(dist / max(fwidth(dist), 1e-4) + 0.5, 0.0, 1.0);

    vec4 color = texColor * vertexColor * ColorModulator;
    if (color.a < 0.01) discard; // requires alpha test
#ifdef AFFECTED_BY_FOG_AND_LIGHT
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#else
    fragColor = color;
#endif
}
