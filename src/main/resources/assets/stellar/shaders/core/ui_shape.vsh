#version 330
#extension GL_ARB_separate_shader_objects : require

// Stellar UI shapes (com.stellarclient.ui.render.UiPipelines). Same layout rules as vanilla's core/gui.vsh,
// so it compiles for both the OpenGL and the Vulkan backend.
// STELLAR_OLD_TRANSFORMS: Minecraft before 26.3 orders this block differently (UiPipelines sets it there).
#ifdef STELLAR_OLD_TRANSFORMS
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
#else
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
#endif
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
#ifndef STELLAR_SIGNED_UV2
layout(location = 5) in vec2 UV3;
#endif

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 texCoord0;
layout(location = 2) out vec2 localPos;
layout(location = 3) out vec2 halfSize;
layout(location = 4) out vec2 params;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
    params = vec2(UV1) / 16.0; // x = corner radius, y = outline width or shadow blur
#ifdef STELLAR_SIGNED_UV2
    // No UV3 before Minecraft 26.3: UV2 holds (half size * 16 + 1) signed by the corner, and the position relative
    // to the centre follows from it (only shadows spread past the shape, by their blur).
    halfSize = (abs(vec2(UV2)) - 1.0) / 16.0;
#ifdef UI_SHADOW
    float spread = params.y;
#else
    float spread = 0.0;
#endif
    localPos = sign(vec2(UV2)) * (halfSize + spread);
#else
    localPos = UV3;
    halfSize = vec2(UV2) / 16.0;
#endif
}
