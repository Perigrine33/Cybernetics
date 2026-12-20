#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 TextureMat;
uniform int FogShape;

out float vertexDistance;
out float vertexAlpha;
out vec2 implantUv;
out vec2 glintUv;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = fog_distance(Position, FogShape);
    vertexAlpha = Color.a;
    implantUv = UV0;
    glintUv = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
}
