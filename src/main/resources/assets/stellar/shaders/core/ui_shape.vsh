#version 330
#extension GL_ARB_separate_shader_objects : require

// Stellar UI shapes (com.stellarclient.ui.render.UiPipelines). Same layout rules as vanilla's core/gui.vsh,
// so it compiles for both the OpenGL and the Vulkan backend.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec2 UV3;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 texCoord0;
layout(location = 2) out vec2 localPos;
layout(location = 3) out vec2 halfSize;
layout(location = 4) out vec2 params;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
    localPos = UV3;
    halfSize = vec2(UV2) / 16.0;
    params = vec2(UV1) / 16.0; // x = corner radius, y = outline width or shadow blur
}
