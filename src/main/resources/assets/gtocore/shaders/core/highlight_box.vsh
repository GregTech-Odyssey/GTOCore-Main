#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 ScreenSize;
uniform float LineWidth;
uniform int FogShape;

out vec4 vertexColor;
out float vertexDistance;
flat out int isEdge;

vec4 projectLine(vec3 pos) {
    const float s = 255.0 / 256.0;
    // 保留原版线着色器的矩阵相乘顺序，避免透视投影下端点偏移。
    const mat4 scale = mat4(s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0, 0, 0, 0, 1);
    return ProjMat * scale * ModelViewMat * vec4(pos, 1.0);
}

void main() {
    vertexColor = Color;
    isEdge = Normal == vec3(0.0) ? 0 : 1;
    if (isEdge == 0) {
        vertexDistance = 0.0;
        gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
        return;
    }

    vec4 a = projectLine(Position);
    vec4 b = projectLine(Position + Normal);
    vec2 direction = normalize((b.xy / b.w - a.xy / a.w) * ScreenSize);
    vec2 offset = vec2(-direction.y, direction.x) * LineWidth / ScreenSize;
    if (offset.x < 0.0) offset = -offset;
    // QUADS 索引为 012 230，两个端点分别按负正、正负的顺序展开。
    int corner = gl_VertexID % 4;
    vec2 side = corner == 0 || corner == 3 ? -offset : offset;
    gl_Position = vec4((a.xy / a.w + side) * a.w, a.zw);
    vertexDistance = fog_distance(ModelViewMat, Position, FogShape);
}
