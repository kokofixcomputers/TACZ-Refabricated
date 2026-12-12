#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(std140) uniform ScopeData {
    vec2 EyeCenter;
    float EyeRadius;
};

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    if (texelFetch(Sampler1, pixel, 0).a < 0.1 || distance(gl_FragCoord.xy, EyeCenter) > EyeRadius) discard;
    fragColor = texelFetch(Sampler0, pixel, 0);
}
