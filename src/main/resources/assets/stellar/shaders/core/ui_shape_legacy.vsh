#version 330

// Minecraft 26.2 and older: ui_shape.vsh with their DynamicTransforms layout (ColorModulator before TextureMat)
// and no explicit locations, like vanilla core/gui.vsh there. Picked by UiPipelines for those versions.

// Stellar UI shapes (com.stellarclient.ui.render.UiPipelines). Same layout rules as vanilla's core/gui.vsh,
// so it compiles for both the OpenGL and the Vulkan backend.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec2 UV3;

out vec4 vertexColor;
out vec2 texCoord0;
out vec2 localPos;
out vec2 halfSize;
out vec2 params;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
    localPos = UV3;
    halfSize = vec2(UV2) / 16.0;
    params = vec2(UV1) / 16.0; // x = corner radius, y = outline width or shadow blur
}
