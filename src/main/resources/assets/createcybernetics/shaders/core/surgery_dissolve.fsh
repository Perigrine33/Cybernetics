#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform float Progress;
in vec2 texCoord0;
out vec4 fragColor;

const float bayer[16] = float[16](
     0.,  8.,  2., 10.,
    12.,  4., 14.,  6.,
     3., 11.,  1.,  9.,
    15.,  7., 13.,  5.
);

void main() {
    vec2 uv = vec2(texCoord0.x, 1.0 - texCoord0.y);
    vec2 pixel = floor(uv * vec2(170.0, 125.0));
    ivec2 cell = ivec2(mod(pixel, 4.0));
    float threshold = (bayer[cell.y * 4 + cell.x] + 0.5) / 16.0;
    float sweep = mix(-0.2, 1.2, Progress) - uv.y;
    float reveal = smoothstep(-0.19, 0.19, sweep);
    float mask = smoothstep(threshold - 0.03, threshold + 0.03, reveal);

    vec4 skin = texture(Sampler0, texCoord0);
    vec4 detail = texture(Sampler1, texCoord0);
    vec4 color = mix(skin, detail, mask);
    float band = 1.0 - smoothstep(0.0, 0.19, abs(sweep));
    float scan = mix(0.6, 1.0, mod(pixel.y, 2.0));
    float light = band * scan;
    vec3 cyan = vec3(0.16, 0.88, 1.0);
    color.rgb = mix(color.rgb, cyan, light * 0.68) + cyan * light * 0.25;
    color.a = max(color.a, max(skin.a, detail.a) * light * 0.25);
    if (color.a < 0.004) discard;
    fragColor = color;
}
