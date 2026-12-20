#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform float GlintAlpha;

in float vertexDistance;
in float vertexAlpha;
in vec2 implantUv;
in vec2 glintUv;

out vec4 fragColor;

void main() {
    float mask = texture(Sampler0, implantUv).a * vertexAlpha;
    vec4 glint = texture(Sampler1, glintUv) * ColorModulator;
    if (mask < 0.1 || glint.a < 0.1) {
        discard;
    }
    float fade = linear_fog_fade(vertexDistance, FogStart, FogEnd) * GlintAlpha;
    fragColor = vec4(glint.rgb * fade * mask, glint.a);
}
