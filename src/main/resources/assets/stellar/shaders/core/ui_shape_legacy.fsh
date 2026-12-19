#version 330

// Minecraft 26.2 and older: ui_shape.fsh with their DynamicTransforms layout (ColorModulator before TextureMat)
// and no explicit locations, like vanilla core/gui.fsh there. Picked by UiPipelines for those versions.

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

#ifdef UI_TEXTURED
uniform sampler2D Sampler0;
#endif

in vec4 vertexColor;
in vec2 texCoord0;
in vec2 localPos;
in vec2 halfSize;
in vec2 params;

out vec4 fragColor;

// Signed distance to a rounded box centred on the origin: negative inside, positive outside.
float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float r = min(params.x, min(halfSize.x, halfSize.y));
    float d = sdRoundBox(localPos, halfSize, r);
    // About one physical pixel of anti-aliasing at any GUI scale.
    float aa = max(fwidth(d), 0.0001) * 0.7;
#if defined(UI_SHADOW)
    float blur = max(params.y, 0.0001);
    float a = 1.0 - smoothstep(-blur, blur, d);
    a = a * a * (3.0 - 2.0 * a);
#elif defined(UI_OUTLINE)
    float outer = 1.0 - smoothstep(-aa, aa, d);
    float inner = 1.0 - smoothstep(-aa, aa, d + params.y);
    float a = outer - inner;
#else
    float a = 1.0 - smoothstep(-aa, aa, d);
#endif
    vec4 color = vertexColor;
#ifdef UI_TEXTURED
    color *= texture(Sampler0, texCoord0);
#endif
    color.a *= a;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
