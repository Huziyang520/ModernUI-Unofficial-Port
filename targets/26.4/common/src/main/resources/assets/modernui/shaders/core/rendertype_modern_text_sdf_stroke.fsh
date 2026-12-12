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

// Keep in sync with GlyphManager#SDF_SPREAD: the A8 font atlas stores a signed distance field.
const float SDF_SPREAD = 2.0;
// the outline band sits just outside the glyph edge, in texels
const float SDF_OUTLINE_OFFSET = 0.15;
const float SDF_OUTLINE_WIDTH = 0.2;

void main() {
    // must be BILINEAR sampling, the field is already smooth so it needs no blur
    float field = textureLod(Sampler0, texCoord0, 0.0).a;
    float dist = abs((field - 0.5) * (2.0 * SDF_SPREAD) + SDF_OUTLINE_OFFSET) - SDF_OUTLINE_WIDTH;
    vec4 color = vertexColor * ColorModulator;
    color.a *= 1.0 - clamp(dist / max(fwidth(dist), 1e-4) + 0.5, 0.0, 1.0);
    if (color.a < 0.01) discard;
#ifdef AFFECTED_BY_FOG_AND_LIGHT
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#else
    fragColor = color;
#endif
}
